package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ai.AiMentorMode
import com.example.ai.AiStudyLink
import com.example.ai.EnglishPracticeLevel
import com.example.ui.components.EmeraldTextField
import com.example.ui.components.GoldButton
import com.example.ui.theme.NoorStudyThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

data class AiChatMessage(
    val id: String,
    val text: String,
    val isFromUser: Boolean,
    val actionBadge: String? = null,
    val exactCountdownText: String? = null,
    val hasTimerAction: Boolean = false,
    val imagePath: String? = null,
    val studyLinks: List<AiStudyLink> = emptyList()
)

data class AiChatSession(
    val id: String,
    val title: String,
    val messages: List<AiChatMessage>,
    val updatedAtMillis: Long
)

@Composable
fun AiChatDialog(
    activeSessionId: String,
    sessions: List<AiChatSession>,
    messages: List<AiChatMessage>,
    mentorMode: AiMentorMode,
    englishLevel: EnglishPracticeLevel,
    isLoading: Boolean,
    isGeneratingImage: Boolean,
    streamingReplyText: String?,
    errorMessage: String?,
    onSelectMentorMode: (AiMentorMode) -> Unit,
    onSelectEnglishLevel: (EnglishPracticeLevel) -> Unit,
    onSendMessage: (String) -> Unit,
    onGenerateImage: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDeleteAllChats: () -> Unit,
    onDeleteMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val context = LocalContext.current
    var inputText by rememberSaveable { mutableStateOf("") }
    var isImageMode by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var autoSpeakEnabled by rememberSaveable { mutableStateOf(true) }
    var showDeleteCurrentConfirm by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var voiceNotice by remember { mutableStateOf<String?>(null) }
    var lastSpokenMessageId by remember { mutableStateOf<String?>(null) }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var pendingSpeakRequest by remember { mutableStateOf<Pair<String, String>?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsInitFailed by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val listState = rememberLazyListState()

    val isEnglishMode = mentorMode == AiMentorMode.SPOKEN_ENGLISH
    val ttsUnavailableText = stringResource(R.string.ai_tts_unavailable)

    fun sanitizeForSpeech(rawText: String): String = rawText
        .replace(Regex("""https?://\S+"""), "")
        .replace(Regex("""[*_`#•]+"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .take(800)

    fun stopSpeaking() {
        runCatching { ttsEngine?.stop() }
        speakingMessageId = null
        pendingSpeakRequest = null
    }

    fun speakOutLoud(messageId: String, rawText: String, userTriggered: Boolean = false) {
        if (speakingMessageId == messageId) {
            stopSpeaking()
            return
        }
        val clean = sanitizeForSpeech(rawText)
        if (clean.isBlank()) return
        if (ttsInitFailed) {
            if (userTriggered) {
                voiceNotice = ttsUnavailableText
            }
            return
        }
        val engine = ttsEngine
        if (engine == null || !ttsReady) {
            pendingSpeakRequest = messageId to clean
            return
        }
        speakingMessageId = messageId
        val result = runCatching {
            engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, messageId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.ERROR) {
            speakingMessageId = null
            if (userTriggered) {
                voiceNotice = ttsUnavailableText
            }
        }
    }

    // Zero-permission Text-to-Speech engine for Spoken English & AI voice replies
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = runCatching {
            TextToSpeech(context.applicationContext) { status ->
                mainHandler.post {
                    if (status == TextToSpeech.SUCCESS) {
                        val activeEngine = engine
                        if (activeEngine != null) {
                            runCatching {
                                activeEngine.setAudioAttributes(
                                    AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_MEDIA)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                        .build()
                                )
                                val preferredLocales = listOf(
                                    Locale("en", "IN"),
                                    Locale.US,
                                    Locale.UK,
                                    Locale.ENGLISH,
                                    Locale.getDefault()
                                )
                                for (loc in preferredLocales) {
                                    val availability = activeEngine.isLanguageAvailable(loc)
                                    if (availability >= TextToSpeech.LANG_AVAILABLE) {
                                        activeEngine.language = loc
                                        break
                                    }
                                }
                                activeEngine.setSpeechRate(0.95f)
                                activeEngine.setPitch(1.0f)
                                activeEngine.setOnUtteranceProgressListener(
                                    object : UtteranceProgressListener() {
                                        override fun onStart(utteranceId: String?) {
                                            mainHandler.post {
                                                speakingMessageId = utteranceId
                                            }
                                        }

                                        override fun onDone(utteranceId: String?) {
                                            mainHandler.post {
                                                if (speakingMessageId == utteranceId) {
                                                    speakingMessageId = null
                                                }
                                            }
                                        }

                                        @Deprecated("Deprecated in Java")
                                        override fun onError(utteranceId: String?) {
                                            mainHandler.post {
                                                if (speakingMessageId == utteranceId) {
                                                    speakingMessageId = null
                                                }
                                            }
                                        }

                                        override fun onError(utteranceId: String?, errorCode: Int) {
                                            mainHandler.post {
                                                if (speakingMessageId == utteranceId) {
                                                    speakingMessageId = null
                                                }
                                            }
                                        }
                                    }
                                )
                                ttsReady = true
                                ttsInitFailed = false
                                val queued = pendingSpeakRequest
                                if (queued != null) {
                                    pendingSpeakRequest = null
                                    speakingMessageId = queued.first
                                    activeEngine.speak(
                                        queued.second,
                                        TextToSpeech.QUEUE_FLUSH,
                                        null,
                                        queued.first
                                    )
                                }
                            }.onFailure {
                                ttsInitFailed = true
                            }
                        }
                    } else {
                        ttsReady = false
                        ttsInitFailed = true
                    }
                }
            }
        }.onFailure {
            ttsInitFailed = true
        }.getOrNull()
        ttsEngine = engine
        onDispose {
            runCatching {
                engine?.stop()
                engine?.shutdown()
            }
            ttsEngine = null
            ttsReady = false
            speakingMessageId = null
            pendingSpeakRequest = null
        }
    }

    // Auto-speak newest AI reply when Voice On is enabled
    LaunchedEffect(messages.lastOrNull()?.id, isLoading, autoSpeakEnabled, ttsReady) {
        val latest = messages.lastOrNull()
        if (!isLoading &&
            autoSpeakEnabled &&
            latest != null &&
            !latest.isFromUser &&
            latest.id != lastSpokenMessageId
        ) {
            lastSpokenMessageId = latest.id
            speakOutLoud(latest.id, latest.text, userTriggered = false)
        }
    }

    // Auto-clear voice notice after 3.5 seconds
    LaunchedEffect(voiceNotice) {
        if (!voiceNotice.isNullOrBlank()) {
            delay(3500L)
            voiceNotice = null
        }
    }

    // Zero-permission Android Speech Recognition Intent
    val voiceUnavailableText = stringResource(R.string.ai_voice_unavailable)
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                if (isEnglishMode && !isImageMode && !isLoading) {
                    onSendMessage(spoken)
                } else {
                    inputText = if (inputText.isBlank()) spoken else "${inputText.trim()} $spoken"
                }
            }
        }
    }

    val voicePromptText = stringResource(
        if (isEnglishMode) R.string.ai_voice_prompt_english else R.string.ai_voice_prompt_general
    )

    val quickChips = if (isEnglishMode) {
        listOf(
            stringResource(R.string.ai_english_chip_daily),
            stringResource(R.string.ai_english_chip_interview),
            stringResource(R.string.ai_english_chip_grammar),
            stringResource(R.string.ai_english_chip_roleplay)
        )
    } else {
        listOf(
            stringResource(R.string.ai_chip_explain_simply),
            stringResource(R.string.ai_chip_study_links),
            stringResource(R.string.ai_chip_create_diagram),
            stringResource(R.string.ai_chip_quick_quiz)
        )
    }

    LaunchedEffect(messages.size, streamingReplyText, isLoading, isGeneratingImage, showHistory) {
        if (!showHistory && (messages.isNotEmpty() || !streamingReplyText.isNullOrBlank())) {
            val targetIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            listState.animateScrollToItem(targetIndex)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_chat_dialog"),
        color = colors.canvasTop
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
        ) {
            // Full-Screen Header with edge-to-edge status bar fill, Back Button, History, New Chat, Delete Chat
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.barSurface)
                    .statusBarsPadding()
                    .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = {
                            stopSpeaking()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("close_ai_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_home),
                            tint = colors.textPrimary
                        )
                    }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.goldBadgeFill)
                                .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = colors.gold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (showHistory) {
                                    stringResource(R.string.ai_chat_history_title)
                                } else {
                                    stringResource(R.string.ai_chat_title)
                                },
                                color = colors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.ai_chat_subtitle),
                                color = colors.textSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showHistory = !showHistory },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("ai_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = stringResource(R.string.cd_ai_history),
                                tint = if (showHistory) colors.gold else colors.textSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                showHistory = false
                                onNewChat()
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("ai_new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddComment,
                                contentDescription = stringResource(R.string.cd_ai_new_chat),
                                tint = colors.gold,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (!showHistory && messages.isNotEmpty()) {
                            IconButton(
                                onClick = { showDeleteCurrentConfirm = true },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("ai_delete_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_ai_delete_chat),
                                    tint = colors.danger,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

                // Mode Switcher: General Study vs Spoken English + Level Chips & Voice Controls
                if (!showHistory) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.barSurface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.buttonSurface)
                                .border(1.dp, colors.buttonBorder, RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AiModeSegmentPill(
                                label = stringResource(R.string.ai_mode_general),
                                selected = !isEnglishMode,
                                onClick = {
                                    onSelectMentorMode(AiMentorMode.GENERAL)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_mode_general")
                            )
                            AiModeSegmentPill(
                                label = stringResource(R.string.ai_mode_spoken_english),
                                selected = isEnglishMode,
                                onClick = {
                                    isImageMode = false
                                    onSelectMentorMode(AiMentorMode.SPOKEN_ENGLISH)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_mode_english")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            if (isEnglishMode) {
                                EnglishPracticeLevel.entries.forEach { level ->
                                    val selected = englishLevel == level
                                    val label = when (level) {
                                        EnglishPracticeLevel.BEGINNER -> stringResource(R.string.ai_english_level_beginner)
                                        EnglishPracticeLevel.INTERMEDIATE -> stringResource(R.string.ai_english_level_intermediate)
                                        EnglishPracticeLevel.ADVANCED -> stringResource(R.string.ai_english_level_advanced)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (selected) colors.emerald else colors.deepInset)
                                            .border(
                                                width = 1.dp,
                                                color = if (selected) colors.emerald else colors.insetBorder,
                                                shape = RoundedCornerShape(50)
                                            )
                                            .clickable { onSelectEnglishLevel(level) }
                                            .padding(horizontal = 11.dp, vertical = 6.dp)
                                            .testTag("english_level_${level.name.lowercase(Locale.US)}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) colors.textOnGold else colors.textBody,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Auto-Voice Playback Toggle Pill (available in both General Study & Spoken English)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (autoSpeakEnabled) colors.goldBadgeFill else colors.deepInset)
                                    .border(
                                        width = 1.dp,
                                        color = if (autoSpeakEnabled) colors.goldBadgeBorder else colors.insetBorder,
                                        shape = RoundedCornerShape(50)
                                    )
                                    .clickable {
                                        autoSpeakEnabled = !autoSpeakEnabled
                                        if (!autoSpeakEnabled) {
                                            stopSpeaking()
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("ai_auto_voice_toggle"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (autoSpeakEnabled) {
                                        Icons.AutoMirrored.Outlined.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Outlined.VolumeOff
                                    },
                                    contentDescription = stringResource(R.string.cd_ai_auto_voice),
                                    tint = if (autoSpeakEnabled) colors.gold else colors.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (speakingMessageId != null) {
                                        stringResource(R.string.ai_speaking_now)
                                    } else if (autoSpeakEnabled) {
                                        stringResource(R.string.ai_voice_on)
                                    } else {
                                        stringResource(R.string.ai_voice_off)
                                    },
                                    color = if (autoSpeakEnabled) colors.goldBright else colors.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = colors.barDivider)
                }

                    if (showHistory) {
                        // Saved Chat Sessions Panel
                        AiChatHistoryPanel(
                            activeSessionId = activeSessionId,
                            sessions = sessions,
                            onNewChat = {
                                showHistory = false
                                onNewChat()
                            },
                            onSelectSession = { sessionId ->
                                onSelectSession(sessionId)
                                showHistory = false
                            },
                            onDeleteSession = onDeleteSession,
                            onClearAll = onDeleteAllChats,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        )
                    } else {
                        // Messages List
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (messages.isEmpty()) {
                                item {
                                    val welcomeText = if (isEnglishMode) {
                                        stringResource(
                                            R.string.ai_english_welcome_message,
                                            englishLevel.label
                                        )
                                    } else {
                                        stringResource(R.string.ai_welcome_message)
                                    }
                                    AiMessageBubble(
                                        message = AiChatMessage(
                                            id = "welcome",
                                            text = welcomeText,
                                            isFromUser = false
                                        ),
                                        allowActions = false,
                                        allowSpeak = true,
                                        isSpeaking = speakingMessageId == "welcome",
                                        onSpeakMessage = {
                                            speakOutLoud("welcome", welcomeText, userTriggered = true)
                                        },
                                        onViewTimer = onDismiss,
                                        onPreviewImage = {},
                                        onDeleteMessage = {}
                                    )
                                }
                            } else {
                                items(messages, key = { it.id }) { msg ->
                                    AiMessageBubble(
                                        message = msg,
                                        allowActions = !isLoading,
                                        allowSpeak = !msg.isFromUser,
                                        isSpeaking = speakingMessageId == msg.id,
                                        onSpeakMessage = {
                                            speakOutLoud(msg.id, msg.text, userTriggered = true)
                                        },
                                        onViewTimer = onDismiss,
                                        onPreviewImage = { path -> previewImagePath = path },
                                        onDeleteMessage = { onDeleteMessage(msg.id) }
                                    )
                                }
                            }

                            if (isLoading && !isGeneratingImage && !streamingReplyText.isNullOrBlank()) {
                                item(key = "streaming_reply_bubble") {
                                    AiMessageBubble(
                                        message = AiChatMessage(
                                            id = "streaming",
                                            text = streamingReplyText,
                                            isFromUser = false
                                        ),
                                        allowActions = false,
                                        allowSpeak = false,
                                        isSpeaking = false,
                                        isStreaming = true,
                                        onSpeakMessage = {},
                                        onViewTimer = onDismiss,
                                        onPreviewImage = {},
                                        onDeleteMessage = {}
                                    )
                                }
                            } else if (isLoading) {
                                item(key = "loading_indicator") {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(colors.cardSurface)
                                            .border(
                                                width = 1.dp,
                                                color = if (isGeneratingImage) colors.gold.copy(alpha = 0.6f) else colors.cardBorder,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = colors.gold,
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = if (isGeneratingImage) {
                                                stringResource(R.string.ai_generating_image)
                                            } else {
                                                stringResource(R.string.ai_thinking)
                                            },
                                            color = if (isGeneratingImage) colors.goldBright else colors.textSecondary,
                                            fontSize = 13.sp,
                                            fontWeight = if (isGeneratingImage) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }

                        if (!voiceNotice.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.amberSurface)
                                    .border(1.dp, colors.amberBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("ai_voice_notice_banner")
                            ) {
                                Text(
                                    text = voiceNotice.orEmpty(),
                                    color = colors.amber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.danger.copy(alpha = 0.14f))
                                    .border(1.dp, colors.danger.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("ai_error_banner")
                            ) {
                                Text(
                                    text = errorMessage,
                                    color = colors.danger,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }

                        if (isImageMode && !isEnglishMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.goldBadgeFill)
                                    .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("ai_image_mode_banner"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Image,
                                    contentDescription = null,
                                    tint = colors.gold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ai_image_mode_banner),
                                    color = colors.goldBright,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Quick Study / Spoken English Prompt Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickChips.forEachIndexed { idx, chipLabel ->
                                val isHighlightedChip = (!isEnglishMode && idx == 2) || (isEnglishMode && idx == 0)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isHighlightedChip) colors.goldBadgeFill else colors.buttonSurface)
                                        .border(
                                            width = 1.dp,
                                            color = if (isHighlightedChip) colors.goldBadgeBorder else colors.buttonBorder,
                                            shape = RoundedCornerShape(50)
                                        )
                                        .clickable(enabled = !isLoading) {
                                            val topic = inputText.trim()
                                            inputText = ""
                                            if (isEnglishMode) {
                                                val query = when (idx) {
                                                    0 -> if (topic.isNotEmpty()) {
                                                        "Let's practice a ${englishLevel.label} English conversation about: $topic"
                                                    } else {
                                                        "Start a friendly ${englishLevel.label} daily English conversation with me and ask me an easy opening question."
                                                    }
                                                    1 -> "Practice a ${englishLevel.label} spoken English job or college interview with me. Ask one question at a time."
                                                    2 -> if (topic.isNotEmpty()) {
                                                        "Fix my English sentence and suggest a more natural way to say it: $topic"
                                                    } else {
                                                        "Give me 3 common spoken English grammar mistakes students make and ask me to fix a sample sentence."
                                                    }
                                                    else -> "Let's do a ${englishLevel.label} spoken English roleplay at a coffee shop or library. You start!"
                                                }
                                                onSendMessage(query)
                                            } else {
                                                when (idx) {
                                                    0 -> {
                                                        val query = if (topic.isNotEmpty()) {
                                                            "Explain simply with clear bullet points and real-life examples: $topic"
                                                        } else {
                                                            "Explain photosynthesis simply with easy bullet points, a quick memory tip, and study links"
                                                        }
                                                        onSendMessage(query)
                                                    }
                                                    1 -> {
                                                        val query = if (topic.isNotEmpty()) {
                                                            "Give me structured study notes and clickable NCERT, Khan Academy, YouTube, and Wikipedia links for: $topic"
                                                        } else {
                                                            "Share the best clickable study links and resources (NCERT, Khan Academy, YouTube, Wikipedia) for Science & Maths revision"
                                                        }
                                                        onSendMessage(query)
                                                    }
                                                    2 -> {
                                                        val prompt = if (topic.isNotEmpty()) {
                                                            "Clean labeled educational study diagram of $topic, crisp modern textbook illustration"
                                                        } else {
                                                            "Clean labeled educational diagram of a plant cell showing nucleus, chloroplast, mitochondria, and vacuole"
                                                        }
                                                        onGenerateImage(prompt)
                                                    }
                                                    else -> {
                                                        val query = if (topic.isNotEmpty()) {
                                                            "Give me an energetic 3-question Quick Quiz with clear answers on: $topic"
                                                        } else {
                                                            "Give me a fun 3-question Quick Quiz on Physics & Biology concepts with short explanations!"
                                                        }
                                                        onSendMessage(query)
                                                    }
                                                }
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                        .testTag("ai_quick_prompt_$idx")
                                ) {
                                    Text(
                                        text = chipLabel,
                                        color = if (isHighlightedChip) colors.goldBright else colors.textBody,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

                        // Input Bar with Image Mode (General), Voice Mic, Text Field, and Send
                        // Padded cleanly above the Android navigation bar AND keyboard IME
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.barSurface)
                                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!isEnglishMode) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (isImageMode) colors.gold else colors.buttonSurface)
                                        .border(
                                            width = 1.dp,
                                            color = if (isImageMode) colors.goldBright else colors.buttonBorder,
                                            shape = CircleShape
                                        )
                                        .clickable(enabled = !isLoading) {
                                            isImageMode = !isImageMode
                                        }
                                        .testTag("ai_image_mode_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Image,
                                        contentDescription = stringResource(R.string.cd_ai_image_mode),
                                        tint = if (isImageMode) colors.textOnGold else colors.gold,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }

                            // Zero-permission Voice Input Mic Button
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (isEnglishMode) colors.checkFill else colors.buttonSurface)
                                    .border(
                                        width = 1.dp,
                                        color = if (isEnglishMode) colors.emerald else colors.buttonBorder,
                                        shape = CircleShape
                                    )
                                    .clickable(enabled = !isLoading) {
                                        runCatching { ttsEngine?.stop() }
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                            )
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, voicePromptText)
                                        }
                                        runCatching {
                                            voiceLauncher.launch(intent)
                                        }.onFailure {
                                            voiceNotice = voiceUnavailableText
                                        }
                                    }
                                    .testTag("ai_voice_mic_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = stringResource(R.string.cd_ai_voice_input),
                                    tint = if (isEnglishMode) colors.emerald else colors.textBody,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            EmeraldTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = when {
                                    isEnglishMode -> stringResource(R.string.ai_english_placeholder)
                                    isImageMode -> stringResource(R.string.ai_image_placeholder)
                                    else -> stringResource(R.string.ai_chat_placeholder)
                                },
                                singleLine = false,
                                maxLines = 3,
                                minHeight = 48.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_chat_input")
                            )

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (inputText.isNotBlank() && !isLoading) {
                                            colors.gold
                                        } else {
                                            colors.buttonSurface
                                        }
                                    )
                                    .clickable(enabled = inputText.isNotBlank() && !isLoading) {
                                        val msg = inputText.trim()
                                        inputText = ""
                                        if (isImageMode && !isEnglishMode) {
                                            onGenerateImage(msg)
                                        } else {
                                            onSendMessage(msg)
                                        }
                                    }
                                    .testTag("ai_chat_send_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.cd_send_message),
                                    tint = if (inputText.isNotBlank() && !isLoading) {
                                        colors.textOnGold
                                    } else {
                                        colors.textMuted
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
            }
    }

    val activePreview = previewImagePath
    if (activePreview != null) {
        FullScreenImagePreviewDialog(
            imagePath = activePreview,
            onDismiss = { previewImagePath = null }
        )
    }

    if (showDeleteCurrentConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteCurrentConfirm = false },
            containerColor = colors.cardSurface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(
                    text = stringResource(R.string.ai_delete_chat_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.ai_delete_chat_confirm),
                    fontSize = 14.sp,
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteCurrentConfirm = false
                        onDeleteSession(activeSessionId)
                    },
                    modifier = Modifier.testTag("confirm_delete_ai_chat_button")
                ) {
                    Text(
                        text = stringResource(R.string.ai_action_delete),
                        color = colors.danger,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteCurrentConfirm = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.textSecondary
                    )
                }
            }
        )
    }
}

@Composable
private fun AiChatHistoryPanel(
    activeSessionId: String,
    sessions: List<AiChatSession>,
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GoldButton(
                onClick = onNewChat,
                cornerRadius = 14.dp,
                minHeight = 46.dp,
                modifier = Modifier
                    .weight(1f)
                    .testTag("history_new_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.ai_new_chat),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (sessions.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.danger.copy(alpha = 0.14f))
                        .border(1.dp, colors.danger.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onClearAll)
                        .defaultMinSize(minHeight = 46.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("ai_clear_all_chats_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.ai_clear_all_chats),
                        color = colors.danger,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.ai_chat_history_empty),
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    val isSelected = session.id == activeSessionId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) colors.buttonSurface else colors.cardSurface)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) colors.gold else colors.cardBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectSession(session.id) }
                            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp)
                            .testTag("ai_session_row_${session.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = if (isSelected) colors.gold else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.title,
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${session.messages.size} messages",
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(
                            onClick = { onDeleteSession(session.id) },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("delete_ai_session_${session.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_ai_delete_chat),
                                tint = colors.danger,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiModeSegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.cardSurface else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) colors.cardBorder else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 36.dp)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) colors.gold else colors.textSecondary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    allowActions: Boolean,
    allowSpeak: Boolean = !message.isFromUser,
    isSpeaking: Boolean = false,
    isStreaming: Boolean = false,
    onSpeakMessage: () -> Unit,
    onViewTimer: () -> Unit,
    onPreviewImage: (String) -> Unit,
    onDeleteMessage: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copied by remember(message.id) { mutableStateOf(false) }

    val resolvedStudyLinks = remember(message.studyLinks, message.text, message.isFromUser) {
        if (message.isFromUser) {
            emptyList()
        } else {
            val combined = LinkedHashMap<String, AiStudyLink>()
            message.studyLinks.forEach { link ->
                if (link.url.startsWith("https://", ignoreCase = true) ||
                    link.url.startsWith("http://", ignoreCase = true)
                ) {
                    combined.putIfAbsent(link.url, link)
                }
            }
            val urlRegex = Regex("""https?://[^\s)\]>,"']+""")
            urlRegex.findAll(message.text).forEach { match ->
                val rawUrl = match.value.trimEnd('.', ',', ';', '!', '?')
                if (rawUrl.isNotBlank() && !combined.containsKey(rawUrl)) {
                    val hostLabel = runCatching { Uri.parse(rawUrl).host?.removePrefix("www.") }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: rawUrl
                    combined[rawUrl] = AiStudyLink(label = hostLabel, url = rawUrl)
                }
            }
            combined.values.take(5)
        }
    }

    val loadedBitmap by produceState<Bitmap?>(initialValue = null, key1 = message.imagePath) {
        val path = message.imagePath
        value = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
            }
        }
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500L)
            copied = false
        }
    }

    val alignment = if (message.isFromUser) Alignment.End else Alignment.Start
    val bubbleShape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (message.isFromUser) 16.dp else 4.dp,
        bottomEnd = if (message.isFromUser) 4.dp else 16.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(bubbleShape)
                .background(if (message.isFromUser) colors.gold else colors.cardSurface)
                .border(
                    width = 1.dp,
                    color = if (message.isFromUser) colors.gold else colors.cardBorder,
                    shape = bubbleShape
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = message.text,
                color = if (message.isFromUser) colors.textOnGold else colors.textPrimary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = if (message.isFromUser) FontWeight.Medium else FontWeight.Normal
            )

            val bitmap = loadedBitmap
            val imagePath = message.imagePath
            if (bitmap != null && !imagePath.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(14.dp))
                        .clickable { onPreviewImage(imagePath) }
                        .testTag("ai_generated_image_${message.id}")
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_ai_generated_image),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 260.dp)
                    )
                    Text(
                        text = stringResource(R.string.ai_tap_preview_image),
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (resolvedStudyLinks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ai_study_resources_label),
                        color = colors.goldBright,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    resolvedStudyLinks.forEachIndexed { index, link ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.deepInset)
                                .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link.url)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }
                                }
                                .defaultMinSize(minHeight = 44.dp)
                                .padding(horizontal = 11.dp, vertical = 8.dp)
                                .testTag("ai_study_link_${message.id}_$index"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = link.label,
                                    color = colors.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = link.url.removePrefix("https://").removePrefix("http://"),
                                    color = colors.emerald,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = stringResource(R.string.cd_open_study_link),
                                tint = colors.gold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (isStreaming) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        color = colors.gold,
                        strokeWidth = 1.8.dp
                    )
                    Text(
                        text = stringResource(R.string.ai_streaming_live),
                        color = colors.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (!message.actionBadge.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.emerald.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .then(
                            if (message.hasTimerAction) {
                                Modifier.clickable(onClick = onViewTimer)
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = colors.emerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = message.actionBadge,
                            color = colors.emerald,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!message.exactCountdownText.isNullOrBlank()) {
                        Text(
                            text = message.exactCountdownText,
                            color = colors.goldBright,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (message.hasTimerAction) {
                        Text(
                            text = stringResource(R.string.ai_tap_view_live_timer),
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if ((allowActions || allowSpeak) && !message.isFromUser) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (allowSpeak) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isSpeaking) colors.goldBadgeFill else Color.Transparent
                                )
                                .clickable(onClick = onSpeakMessage)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("ai_listen_${message.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) {
                                    Icons.AutoMirrored.Outlined.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Outlined.VolumeUp
                                },
                                contentDescription = stringResource(R.string.cd_listen_message),
                                tint = if (isSpeaking) colors.danger else colors.gold,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isSpeaking) {
                                    stringResource(R.string.ai_action_stop_voice)
                                } else {
                                    stringResource(R.string.ai_action_listen)
                                },
                                color = if (isSpeaking) colors.danger else colors.goldBright,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (allowActions) {
                        Spacer(modifier = Modifier.width(6.dp))

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    clipboard.setText(AnnotatedString(message.text))
                                    copied = true
                                }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_message),
                                tint = if (copied) colors.emerald else colors.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            if (copied) {
                                Text(
                                    text = stringResource(R.string.ai_copied),
                                    color = colors.emerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onDeleteMessage)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_message),
                                tint = colors.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenImagePreviewDialog(
    imagePath: String,
    onDismiss: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = imagePath) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(imagePath) }.getOrNull()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvasBottom.copy(alpha = 0.94f))
                .clickable(onClick = onDismiss)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_ai_generated_image),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, colors.heroBorder, RoundedCornerShape(18.dp))
                )
            } else {
                CircularProgressIndicator(color = colors.gold)
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.cardSurface)
                    .testTag("close_image_preview_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = colors.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
