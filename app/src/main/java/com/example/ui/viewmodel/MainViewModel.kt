package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.ChatMessage
import com.example.data.database.ChatSession
import com.example.data.repository.ChatRepository
import com.example.data.repository.GeminiResult
import com.example.ui.util.ImageSaver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    application: Application,
    private val repository: ChatRepository
) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("loop_ai_prefs", Context.MODE_PRIVATE)

    // Themes and Settings
    val isDarkTheme = MutableStateFlow(sharedPrefs.getBoolean("dark_theme", true))
    val selectedModel = MutableStateFlow(sharedPrefs.getString("selected_model", "gemini-3.5-flash") ?: "gemini-3.5-flash")
    val customInstruction = MutableStateFlow(sharedPrefs.getString("custom_instruction", "") ?: "")
    val temperature = MutableStateFlow(sharedPrefs.getFloat("temperature", 0.7f))

    // UI States
    val currentMode = MutableStateFlow("CHAT") // "CHAT", "CODE", "IMAGE"
    val inputText = MutableStateFlow("")
    val isGenerating = MutableStateFlow(false)
    val currentSessionId = MutableStateFlow<Long?>(null)

    // Events and feedbacks
    private val _toastEvent = MutableSharedFlow<String>()
    val toastEvent = _toastEvent.asSharedFlow()

    // Observable Sessions
    val sessions: StateFlow<List<ChatSession>> = repository.allSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Observable Messages automatically switching based on current active session
    val messages: StateFlow<List<ChatMessage>> = currentSessionId
        .flatMapLatest { sessionId ->
            if (sessionId != null) {
                repository.getMessagesForSession(sessionId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Automatically select the latest session if available
        viewModelScope.launch {
            sessions.collectFirst { sessionsList ->
                if (sessionsList.isNotEmpty() && currentSessionId.value == null) {
                    currentSessionId.value = sessionsList.first().id
                }
            }
        }
    }

    private suspend fun <T> Flow<T>.collectFirst(action: suspend (T) -> Unit) {
        this.take(1).collect(action)
    }

    // Settings actions
    fun setDarkTheme(enabled: Boolean) {
        isDarkTheme.value = enabled
        sharedPrefs.edit().putBoolean("dark_theme", enabled).apply()
    }

    fun setSelectedModel(model: String) {
        selectedModel.value = model
        sharedPrefs.edit().putString("selected_model", model).apply()
    }

    fun setCustomInstruction(instruction: String) {
        customInstruction.value = instruction
        sharedPrefs.edit().putString("custom_instruction", instruction).apply()
    }

    fun setTemperature(valTemp: Float) {
        temperature.value = valTemp
        sharedPrefs.edit().putFloat("temperature", valTemp).apply()
    }

    // Chat operations
    fun selectSession(sessionId: Long) {
        currentSessionId.value = sessionId
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            if (currentSessionId.value == sessionId) {
                currentSessionId.value = sessions.value.firstOrNull { it.id != sessionId }?.id
            }
        }
    }

    fun createNewSession(type: String = "CHAT") {
        viewModelScope.launch {
            val title = when (type) {
                "CODE" -> "جلسة برمجية جديدة"
                "IMAGE" -> "لوحة فنية جديدة"
                else -> "محادثة جديدة"
            }
            val newSession = ChatSession(title = title, modelType = type)
            val id = repository.insertSession(newSession)
            currentSessionId.value = id
            currentMode.value = type
        }
    }

    fun sendMessage() {
        val text = inputText.value.trim()
        if (text.isEmpty()) return

        inputText.value = ""
        isGenerating.value = true

        viewModelScope.launch {
            // Determine active session or create it automatically
            var sessionId = currentSessionId.value
            if (sessionId == null) {
                val shortTitle = if (text.length > 25) text.substring(0, 25) + "..." else text
                val newSession = ChatSession(
                    title = shortTitle,
                    modelType = currentMode.value
                )
                sessionId = repository.insertSession(newSession)
                currentSessionId.value = sessionId
            } else {
                // If the session has a default placeholder title, update it with the first user message
                val currentSession = sessions.value.find { it.id == sessionId }
                if (currentSession != null && (
                    currentSession.title == "محادثة جديدة" ||
                    currentSession.title == "جلسة برمجية جديدة" ||
                    currentSession.title == "لوحة فنية جديدة"
                )) {
                    val shortTitle = if (text.length > 25) text.substring(0, 25) + "..." else text
                    repository.updateSessionTitle(sessionId, shortTitle)
                }
            }

            // Insert user message in DB
            val userMsg = ChatMessage(
                sessionId = sessionId,
                content = text,
                isUser = true,
                type = currentMode.value
            )
            repository.insertMessage(userMsg)

            // Submit prompt to Gemini API
            val result = repository.generateAiResponse(
                prompt = text,
                mode = currentMode.value,
                modelName = selectedModel.value,
                temperature = temperature.value,
                customInstruction = customInstruction.value
            )

            when (result) {
                is GeminiResult.TextSuccess -> {
                    val aiMsg = ChatMessage(
                        sessionId = sessionId,
                        content = result.text,
                        isUser = false,
                        type = currentMode.value
                    )
                    repository.insertMessage(aiMsg)
                }
                is GeminiResult.ImageSuccess -> {
                    val aiMsg = ChatMessage(
                        sessionId = sessionId,
                        content = "تم توليد الصورة بنجاح! اضغط للتحميل بحفظ دائم.",
                        isUser = false,
                        type = "IMAGE",
                        base64Image = result.base64Data
                    )
                    repository.insertMessage(aiMsg)
                }
                is GeminiResult.Error -> {
                    val errMsg = when (result.message) {
                        "API_KEY_MISSING" -> "مفتاح Gemini API غير متاح في الإعدادات. يرجى تكوينه بأمان عبر لوحة الأسرار (Secrets Panel) في AI Studio."
                        else -> "خطأ: ${result.message}"
                    }
                    val errorMsgObj = ChatMessage(
                        sessionId = sessionId,
                        content = errMsg,
                        isUser = false,
                        type = "TEXT"
                    )
                    repository.insertMessage(errorMsgObj)
                }
            }
            isGenerating.value = false
        }
    }

    fun saveImageToDevice(context: Context, base64Image: String) {
        viewModelScope.launch {
            val success = ImageSaver.saveBase64ImageToGallery(context, base64Image)
            if (success) {
                _toastEvent.emit("تم حفظ الصورة بنجاح في ألبوم الصور!")
            } else {
                _toastEvent.emit("فشل حفظ الصورة، يرجى التحقق من توافر مساحة في جهازك.")
            }
        }
    }
}

class MainViewModelFactory(
    private val application: Application,
    private val repository: ChatRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
