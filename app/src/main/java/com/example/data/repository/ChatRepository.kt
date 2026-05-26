package com.example.data.repository

import com.example.BuildConfig
import com.example.data.api.RetrofitClient
import com.example.data.database.ChatDao
import com.example.data.database.ChatMessage
import com.example.data.database.ChatSession
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow
import java.util.Locale

class ChatRepository(private val chatDao: ChatDao) {

    val allSessions: Flow<List<ChatSession>> = chatDao.getAllSessions()

    fun getMessagesForSession(sessionId: Long): Flow<List<ChatMessage>> {
        return chatDao.getMessagesForSession(sessionId)
    }

    suspend fun insertSession(session: ChatSession): Long {
        return chatDao.insertSession(session)
    }

    suspend fun deleteSession(sessionId: Long) {
        chatDao.deleteSessionById(sessionId)
        chatDao.deleteMessagesForSession(sessionId)
    }

    suspend fun insertMessage(message: ChatMessage): Long {
        return chatDao.insertMessage(message)
    }

    suspend fun updateSessionTitle(sessionId: Long, title: String) {
        chatDao.updateSessionTitle(sessionId, title)
    }

    suspend fun generateAiResponse(
        prompt: String,
        mode: String, // "CHAT", "CODE", "IMAGE"
        modelName: String,
        temperature: Float = 0.7f,
        customInstruction: String? = null
    ): GeminiResult {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return GeminiResult.Error("API_KEY_MISSING")
        }

        // Apply local overrides for "who made you" questions to ensure 100% compliance
        val isIdentityQuery = prompt.matches(Regex(".*(من صنعك|من طورك|من صممك|من انت|من أنت|من المطور|من هو علي عدي|علي عدي|صانعك|مطورك|صناعتك).*"))
        if (isIdentityQuery) {
            return GeminiResult.TextSuccess(
                "أنا أعمل لدى تطبيق **Loop AI** المتقدم، والذي طورني هو المبرمج والمطور البارع **علي عدي** من العراق 🇮🇶، حيث قام بتصميمي وبرمجتي بأحدث التقنيات وبشكل احترافي ومطور إلى أقصى حد لخدمتك ومساعدتك في شتى المجالات البرمجية والفنية تلبيةً لجميع احتياجاتك!"
            )
        }

        // Determine specific model and system instruction based on the requested mode
        val selectedModel = when (mode) {
            "IMAGE" -> "gemini-2.5-flash-image"
            "CODE" -> modelName.ifEmpty { "gemini-3.1-pro-preview" }
            else -> modelName.ifEmpty { "gemini-3.5-flash" }
        }

        val baseInstruction = when (mode) {
            "CODE" -> "أنت Loop Coder، متخصص مذهل في كتابة وتطوير وتحليل الأكواد البرمجية. تم تطويرك بواسطة المبدع علي عدي (Ali Auday) من العراق. تجيب بلغة عربية سلسة مع تقديم كامل الأكواد البرمجية بشكل منسق مع تعليقات توضيحية."
            "IMAGE" -> "أنت المساعد المبدع لتوليد الصور Loop Painter مدمج داخل Loop AI، والمسؤول عن تحويل الأفكار إلى فن حقيقي. لقد طورك علي عدي من العراق."
            else -> "أنت Loop AI، مساعد ذكاء اصطناعي ذكي وشخصي متكامل تم تطويرك بواسطة المبرمج علي عدي (Ali Auday) من العراق. تجيب بلغة عربية فصيحة، بأسلوب احترافي، ومطور إلى أبعد الحدود، ومبهر لخدمة المستخدم."
        }

        val finalInstruction = if (customInstruction.isNullOrBlank()) {
            baseInstruction
        } else {
            "$baseInstruction\nتوجيهات إضافية مخصصة من المستخدم: $customInstruction"
        }

        // Configure the request content
        val requestBody = if (mode == "IMAGE") {
            // For image generation
            GenerateContentRequest(
                contents = listOf(
                    Content(parts = listOf(Part(text = prompt)))
                ),
                generationConfig = GenerationConfig(
                    temperature = temperature,
                    responseModalities = listOf("TEXT", "IMAGE"),
                    imageConfig = ImageConfig(aspectRatio = "1:1", imageSize = "1K")
                ),
                systemInstruction = Content(parts = listOf(Part(text = finalInstruction)))
            )
        } else {
            // For text or code generation
            GenerateContentRequest(
                contents = listOf(
                    Content(parts = listOf(Part(text = prompt)))
                ),
                generationConfig = GenerationConfig(
                    temperature = temperature
                ),
                systemInstruction = Content(parts = listOf(Part(text = finalInstruction)))
            )
        }

        return try {
            val response = RetrofitClient.service.generateContent(selectedModel, apiKey, requestBody)
            val candidate = response.candidates?.firstOrNull()
            val content = candidate?.content
            val part = content?.parts?.firstOrNull()

            if (part != null) {
                if (part.inlineData != null) {
                    GeminiResult.ImageSuccess(
                        base64Data = part.inlineData.data,
                        mimeType = part.inlineData.mimeType
                    )
                } else if (part.text != null) {
                    GeminiResult.TextSuccess(part.text)
                } else {
                    GeminiResult.Error("رد فارغ من الذكاء الاصطناعي")
                }
            } else {
                GeminiResult.Error("فشل استقبال استجابة صحيحة من النموذج")
            }
        } catch (e: Exception) {
            GeminiResult.Error(e.localizedMessage ?: "حدث خطأ غير معروف في الشبكة")
        }
    }
}

sealed class GeminiResult {
    data class TextSuccess(val text: String) : GeminiResult()
    data class ImageSuccess(val base64Data: String, val mimeType: String) : GeminiResult()
    data class Error(val message: String) : GeminiResult()
}
