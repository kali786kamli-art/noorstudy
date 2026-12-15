package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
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
import com.example.ai.AiStudyLink
import com.example.ui.components.EmeraldTextField
import com.example.ui.components.GoldButton
import com.example.ui.theme.NoorStudyThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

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
    isLoading: Boolean,
    isGeneratingImage: Boolean,
    streamingReplyText: String?,
    errorMessage: String?,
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
    var inputText by rememberSaveable { mutableStateOf("") }
    var isImageMode by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showDeleteCurrentConfirm by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val quickChips = listOf(
        stringResource(R.string.ai_chip_explain_simply),
        stringResource(R.string.ai_chip_study_links),
        stringResource(R.string.ai_chip_create_diagram),
        stringResource(R.string.ai_chip_quick_quiz)
    )

    LaunchedEffect(messages.size, streamingReplyText, isLoading, isGeneratingImage, showHistory) {
        if (!showHistory && (messages.isNotEmpty() || !streamingReplyText.isNullOrBlank())) {
            val targetIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            listState.animateScrollToItem(targetIndex)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvasBottom.copy(alpha = 0.72f))
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .fillMaxHeight(0.88f)
                    .testTag("ai_chat_dialog"),
                shape = RoundedCornerShape(24.dp),
                color = colors.canvasTop,
                border = BorderStroke(1.dp, colors.heroBorder)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header with History, New Chat, Delete Chat, Close
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(colors.heroTop, colors.barSurface)
                                )
                            )
                            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.goldBadgeFill)
                                    .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.gold,
                                    modifier = Modifier.size(19.dp)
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
                                    fontSize = 15.5.sp,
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

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("close_ai_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_close),
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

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
                                    AiMessageBubble(
                                        message = AiChatMessage(
                                            id = "welcome",
                                            text = stringResource(R.string.ai_welcome_message),
                                            isFromUser = false
                                        ),
                                        allowActions = false,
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
                                        isStreaming = true,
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

                        if (isImageMode) {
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

                        // Quick Study Prompt Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickChips.forEachIndexed { idx, chipLabel ->
                                val isDiagramChip = idx == 2
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isDiagramChip) colors.goldBadgeFill else colors.buttonSurface)
                                        .border(
                                            width = 1.dp,
                                            color = if (isDiagramChip) colors.goldBadgeBorder else colors.buttonBorder,
                                            shape = RoundedCornerShape(50)
                                        )
                                        .clickable(enabled = !isLoading) {
                                            val topic = inputText.trim()
                                            inputText = ""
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
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                        .testTag("ai_quick_prompt_$idx")
                                ) {
                                    Text(
                                        text = chipLabel,
                                        color = if (isDiagramChip) colors.goldBright else colors.textBody,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

                        // Input Bar with Image Mode toggle + Send
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.barSurface)
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            EmeraldTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = if (isImageMode) {
                                    stringResource(R.string.ai_image_placeholder)
                                } else {
                                    stringResource(R.string.ai_chat_placeholder)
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
                                        if (isImageMode) {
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
private fun AiMessageBubble(
    message: AiChatMessage,
    allowActions: Boolean,
    isStreaming: Boolean = false,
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

            if (allowActions && !message.isFromUser) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
