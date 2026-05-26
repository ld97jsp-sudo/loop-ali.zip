package com.example.ui.screens

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.ChatMessage
import com.example.data.database.ChatSession
import com.example.ui.theme.BubbleAi
import com.example.ui.theme.BubbleUser
import com.example.ui.theme.BorderColor
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import android.util.Base64

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoopAiMainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    // Collect Reactive StateFlows
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val currentSessionId by viewModel.currentSessionId.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val currentMode by viewModel.currentMode.collectAsStateWithLifecycle()
    val inputText by viewModel.inputText.collectAsStateWithLifecycle()

    // Settings States
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val customInstruction by viewModel.customInstruction.collectAsStateWithLifecycle()
    val temperature by viewModel.temperature.collectAsStateWithLifecycle()

    // Screen Layout settings
    var showSettingsSheet by remember { mutableStateOf(false) }

    // Listen to toasts from ViewModel
    LaunchedEffect(key1 = true) {
        viewModel.toastEvent.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    // Force Right-To-Left (RTL) Layout direction to support professional Arabic translation
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(300.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        HistoryDrawerContent(
                            sessions = sessions,
                            currentSessionId = currentSessionId,
                            onSessionSelected = { id ->
                                viewModel.selectSession(id)
                                scope.launch { drawerState.close() }
                            },
                            onNewSession = { type ->
                                viewModel.createNewSession(type)
                                scope.launch { drawerState.close() }
                            },
                            onDeleteSession = { id ->
                                viewModel.deleteSession(id)
                            }
                        )
                    }
                }
            }
        ) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.primary,
                                                    MaterialTheme.colorScheme.tertiary
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Loop,
                                        contentDescription = "شعار Loop AI",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Loop AI",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "تشغيل السجل ومحادثات سابقة",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showSettingsSheet = true },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "الإعدادات التشغيلية المتقدمة",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                modifier = Modifier.fillMaxSize()
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Main Messages stream
                        if (messages.isEmpty() && !isGenerating) {
                            EmptyWelcomeState(
                                onSuggestionClick = { type, prompt ->
                                    viewModel.currentMode.value = type
                                    viewModel.inputText.value = prompt
                                }
                            )
                        } else {
                            val listState = rememberLazyListState()
                            LaunchedEffect(messages.size, isGenerating) {
                                if (messages.isNotEmpty()) {
                                    listState.animateScrollToItem(messages.size - 1)
                                }
                            }

                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)
                            ) {
                                items(messages) { message ->
                                    ChatMessageBubble(
                                        message = message,
                                        onSaveImage = { base64 ->
                                            viewModel.saveImageToDevice(context, base64)
                                        }
                                    )
                                }

                                if (isGenerating) {
                                    item {
                                        AiGeneratingThinkingIndicator()
                                    }
                                }
                            }
                        }

                        // Bottom Quick Mode Panel & Text Input Entry
                        BottomInteractionPanel(
                            inputText = inputText,
                            onTextChange = { viewModel.inputText.value = it },
                            currentMode = currentMode,
                            onModeChange = { viewModel.currentMode.value = it },
                            isGenerating = isGenerating,
                            onSend = { viewModel.sendMessage() }
                        )
                    }

                    // Sliding Overlay Settings Dashboard
                    if (showSettingsSheet) {
                        SettingsOverlayDialog(
                            isDarkMode = isDarkTheme,
                            onDarkModeChange = { viewModel.setDarkTheme(it) },
                            selectedModel = selectedModel,
                            onModelChange = { viewModel.setSelectedModel(it) },
                            customInstruction = customInstruction,
                            onInstructionChange = { viewModel.setCustomInstruction(it) },
                            temperature = temperature,
                            onTemperatureChange = { viewModel.setTemperature(it) },
                            onClearHistory = {
                                viewModel.createNewSession("CHAT")
                                scope.launch {
                                    sessions.forEach { s ->
                                        viewModel.deleteSession(s.id)
                                    }
                                }
                                Toast.makeText(context, "تم مسح كافة سجلات الدردشة بنجاح!", Toast.LENGTH_SHORT).show()
                            },
                            onDismiss = { showSettingsSheet = false }
                        )
                    }
                }
            }
        }
    }
}

// Collapsible sliding sidebar history content
@Composable
fun HistoryDrawerContent(
    sessions: List<ChatSession>,
    currentSessionId: Long?,
    onSessionSelected: (Long) -> Unit,
    onNewSession: (String) -> Unit,
    onDeleteSession: (Long) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "سجلات ودردشات عشوائية",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        Button(
            onClick = { onNewSession("CHAT") },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("new_chat_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "بدء جلسة جديدة")
            Spacer(modifier = Modifier.width(8.dp))
            Text("بدء جلسة جديدة عامة", fontWeight = FontWeight.Bold)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onNewSession("CODE") },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary
                ),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(imageVector = Icons.Default.Code, contentDescription = "جلسة برمجة")
                Spacer(modifier = Modifier.width(4.dp))
                Text("كود", fontSize = 12.sp)
            }
            Button(
                onClick = { onNewSession("IMAGE") },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary
                ),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(imageVector = Icons.Default.Palette, contentDescription = "جلسة صور")
                Spacer(modifier = Modifier.width(4.dp))
                Text("رسم فني", fontSize = 12.sp)
            }
        }

        Divider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp, modifier = Modifier.padding(bottom = 12.dp))

        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "سجل المحادثات فارغ حاليا.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sessions) { session ->
                    val isSelected = session.id == currentSessionId
                    val itemBg = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                    } else {
                        Color.Transparent
                    }
                    val itemBorder = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(itemBg)
                            .border(1.dp, itemBorder, RoundedCornerShape(10.dp))
                            .clickable { onSessionSelected(session.id) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            val sessionIcon = when (session.modelType) {
                                "CODE" -> Icons.Default.Code
                                "IMAGE" -> Icons.Default.Palette
                                else -> Icons.Default.ChatBubbleOutline
                            }
                            val iconColor = when (session.modelType) {
                                "CODE" -> MaterialTheme.colorScheme.secondary
                                "IMAGE" -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Icon(
                                imageVector = sessionIcon,
                                contentDescription = null,
                                tint = iconColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = session.title,
                                fontSize = 14.sp,
                                maxLines = 1,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(
                            onClick = { onDeleteSession(session.id) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "مسح المحادثة",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// Gorgeous Welcoming page suggestions
@Composable
fun EmptyWelcomeState(
    onSuggestionClick: (String, String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(70.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f),
                            Color.Transparent
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "مرحباً بك في Loop AI",
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "تطبيق ذكاء اصطناعي فائق التطور والاحترافية تم تصنيعه بلمسة المطور علي عدي لدعم أحدث النماذج الذكية التوليدية في شاشة موحدة وسلسة.",
            textAlign = TextAlign.Center,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(30.dp))

        Text(
            text = "جرب النماذج عبر النقر المباشر:",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.Start)
                .padding(bottom = 12.dp)
        )

        // Suggestion Cards structured elegantly
        val suggestions = listOf(
            Triple("CHAT", "💬 اسألني سؤالا عامّا", "مثال: من صنعك؟ ومن هو علي عدي؟ أخبرني بالمزيد عن المطور العراقي عدي."),
            Triple("CODE", "💻 موثّق ومبرمج الأكواد", "مثال: اكتب لي دالة سورتنغ بالـ Kotlin مع تعليقات وشرح وافر."),
            Triple("IMAGE", "🎨 مولّد الصور الفنية الراقي", "مثال: مدينة نيون متوهجة تحت سماء ليلية مرصعة بالنجوم وطائر فينيكس يحلق.")
        )

        suggestions.forEach { (type, label, hint) ->
            val accentColor = when (type) {
                "CODE" -> MaterialTheme.colorScheme.secondary
                "IMAGE" -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.primary
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clickable { onSuggestionClick(type, hint.substringAfter("مثال: ")) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = label,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = hint,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

// Quick Mode Selection Chip Row & Text Field Input Area
@Composable
fun BottomInteractionPanel(
    inputText: String,
    onTextChange: (String) -> Unit,
    currentMode: String,
    onModeChange: (String) -> Unit,
    isGenerating: Boolean,
    onSend: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp)
    ) {
        // Horizontal Swiping selector chips above textfield
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val modes = listOf(
                Pair("CHAT", "💬 دردشة عامة"),
                Pair("CODE", "💻 مبرمج كود"),
                Pair("IMAGE", "🎨 توليد صورة")
            )

            modes.forEach { (modeCode, label) ->
                val isSelected = currentMode == modeCode
                val activeBg = when (modeCode) {
                    "CODE" -> MaterialTheme.colorScheme.secondary
                    "IMAGE" -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) activeBg else MaterialTheme.colorScheme.background)
                        .border(
                            1.dp,
                            if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outline.copy(
                                alpha = 0.4f
                            ),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onModeChange(modeCode) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 12.sp,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Expanded text entry row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val placeholderHint = when (currentMode) {
                "CODE" -> "مثال: اكتب كود دالة ترتب مصفوفة..."
                "IMAGE" -> "اكتب ما تود رسمه بالتفصيل الفني..."
                else -> "تكلّم معي بأي موضوع، أو اسألني من طورني..."
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = onTextChange,
                placeholder = {
                    Text(
                        text = placeholderHint,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("prompt_input_field"),
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            )

            Spacer(modifier = Modifier.width(8.dp))

            val sendButtonBg = when (currentMode) {
                "CODE" -> MaterialTheme.colorScheme.secondary
                "IMAGE" -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.primary
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (inputText.isBlank() || isGenerating) sendButtonBg.copy(alpha = 0.3f) else sendButtonBg)
                    .clickable(enabled = inputText.isNotBlank() && !isGenerating) { onSend() }
                    .testTag("send_prompt_button"),
                contentAlignment = Alignment.Center
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "إرسال التوجيه والطلب",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

// Animated AI generated thinking block
@Composable
fun AiGeneratingThinkingIndicator() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "يرجى الانتظار، Loop AI يقوم بالمعالجة وتوليد رد خارق...",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

// Comprehensive Chat Bubble displaying text, image downloads, and beautiful code blocks
@Composable
fun ChatMessageBubble(
    message: ChatMessage,
    onSaveImage: (String) -> Unit
) {
    val isUser = message.isUser
    val alignment = if (isUser) Alignment.End else Alignment.Start

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalAlignment = alignment
    ) {
        // Avatar Indicator row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp)
        ) {
            if (!isUser) {
                Icon(
                    imageVector = Icons.Default.SmartToy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                val modeLabel = when (message.type) {
                    "CODE" -> "مسؤول الأكواد (Loop Coder)"
                    "IMAGE" -> "رسام الفنون (Loop Painter)"
                    else -> "مساعدك الشخصي (Loop Assistant)"
                }
                Text(
                    text = modeLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(
                    text = "أنت (صاحب الطلب)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }

        // Elegant Card bubble
        val bubbleColor = if (isUser) BubbleUser else BubbleAi
        val bubbleShape = if (isUser) {
            RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 2.dp)
        } else {
            RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp)
        }

        Box(
            modifier = Modifier
                .clip(bubbleShape)
                .background(bubbleColor)
                .border(
                    1.dp,
                    if (isUser) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    bubbleShape
                )
                .padding(14.dp)
                .widthIn(max = 300.dp)
        ) {
            Column {
                if (message.base64Image != null) {
                    // This is a generated image! Load base64 locally.
                    val bitmap = remember(message.base64Image) {
                        try {
                            val decodedString = Base64.decode(message.base64Image, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                        } catch (e: Exception) {
                            null
                        }
                    }

                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "الصورة الفنية من Loop AI",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = { onSaveImage(message.base64Image) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_image_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Download, contentDescription = "تحميل الصورة وحفظها")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حفظ الصورة في الاستوديو", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            text = "فشل تحميل الصورة في الذاكرة المحلية.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    // Check if message has code markdown block so we parse and frame elegantly
                    val segments = remember(message.content) { parseMessageSegments(message.content) }

                    segments.forEach { segment ->
                        when (segment) {
                            is MessageSegment.Text -> {
                                Text(
                                    text = segment.content,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 19.sp,
                                    textAlign = TextAlign.Start
                                )
                            }
                            is MessageSegment.Code -> {
                                CodeSnippetCard(code = segment.code, language = segment.language)
                            }
                        }
                    }
                }
            }
        }
    }
}

// Monospace Code card block with copy to clipboard utilities
@Composable
fun CodeSnippetCard(code: String, language: String) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF0F111E)
        ),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
    ) {
        Column {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161A2B))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = language.ifEmpty { "CODE" },
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.clickable {
                        clipboardManager.setText(AnnotatedString(code))
                        Toast.makeText(context, "تم نسخ الكود البرمجي لحافظتك!", Toast.LENGTH_SHORT).show()
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "نسخ الكود",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "نسخ الأكواد",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Code
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                Text(
                    text = code.trim(),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = Color(0xFF8FF0A4), // Hacker mint color
                    lineHeight = 17.sp,
                    modifier = Modifier.testTag("code_block_text")
                )
            }
        }
    }
}

// Parse markdown styled messages into structured text vs code segments blocks
sealed class MessageSegment {
    data class Text(val content: String) : MessageSegment()
    data class Code(val code: String, val language: String) : MessageSegment()
}

fun parseMessageSegments(content: String): List<MessageSegment> {
    val segments = mutableListOf<MessageSegment>()
    val parts = content.split("```")
    for (i in parts.indices) {
        val part = parts[i]
        if (i % 2 == 1) {
            val lines = part.split("\n")
            val language = lines.firstOrNull()?.trim() ?: ""
            val code = if (lines.size > 1) {
                part.substringAfter("\n")
            } else {
                part
            }
            segments.add(MessageSegment.Code(code, language))
        } else {
            if (part.isNotBlank()) {
                segments.add(MessageSegment.Text(part))
            }
        }
    }
    return segments
}

// Sliding Settings Dashboard Overlay Dialog
@Composable
fun SettingsOverlayDialog(
    isDarkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    selectedModel: String,
    onModelChange: (String) -> Unit,
    customInstruction: String,
    onInstructionChange: (String) -> Unit,
    temperature: Float,
    onTemperatureChange: (Float) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("إغلاق الإعدادات", fontWeight = FontWeight.Bold)
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "إعدادات Loop AI الذكية والاحترافية",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Topic: Theme Selector
                Column {
                    Text("الوضع والعرض البصري:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDarkModeChange(!isDarkMode) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("الوضع الليلي (تلقائي مريح للعين)", fontSize = 13.sp)
                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = onDarkModeChange,
                            modifier = Modifier.testTag("dark_mode_switch")
                        )
                    }
                }

                // Topic: Model selection list
                Column {
                    Text("النموذج النشط للدردشة:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isFlash = selectedModel == "gemini-3.5-flash"
                        val isPro = selectedModel == "gemini-3.1-pro-preview"

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isFlash) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent)
                                .border(1.dp, if (isFlash) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                .clickable { onModelChange("gemini-3.5-flash") }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Flash 3.5\n(السرعة العالية)", fontSize = 11.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isPro) MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f) else Color.Transparent)
                                .border(1.dp, if (isPro) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                .clickable { onModelChange("gemini-3.1-pro-preview") }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Pro 3.1\n(العقل البرمجي)", fontSize = 11.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Topic: Temperature creativity factor
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("خيال النموذج ودرجة الابتكار (الحرارة):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        Text(text = "%.2f".format(temperature), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Slider(
                        value = temperature,
                        onValueChange = onTemperatureChange,
                        valueRange = 0.0f..1.0f,
                        modifier = Modifier.testTag("temperature_slider")
                    )
                }

                // Topic: Custom system prompt injection
                Column {
                    Text("أمر التخصيص الدائم (تعليمات مخصصة):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = customInstruction,
                        onValueChange = onInstructionChange,
                        placeholder = { Text("مثال: اجعل إجاباتك موجزة للغاية وبصيغة نقاط برمجية...", fontSize = 11.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(70.dp),
                        shape = RoundedCornerShape(8.dp),
                        maxLines = 2
                    )
                }

                Divider(color = MaterialTheme.colorScheme.outline, thickness = 0.5.dp)

                // Topic: Ali Auday from Iraq branding section (credits)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "صناعة وإعتمادات التطبيق:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "تم التطوير وبناء التطبيق والبرمجة بواسطة المطور علي عدي (Ali Auday) من العراق 🇮🇶 كمنظومة احترافية ذكية حرة بالكامل.",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Delete histories
                Button(
                    onClick = onClearHistory,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clear_history_button"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تهيئة ومسح الكل بالكامل محلياً", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}
