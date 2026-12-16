package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.ConnectPeerDoc
import com.example.data.DoubtRequestDoc
import com.example.data.DoubtSolutionDoc
import com.example.data.StudyDoubtDoc
import com.example.ui.components.EmeraldTextField
import com.example.ui.components.GoldButton
import com.example.ui.theme.NoorStudyThemeTokens
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ConnectMode {
    ASK,
    SOLVE
}

private enum class DoubtStatusFilter {
    OPEN,
    ALL,
    SOLVED
}

private data class SenderProfilePopupData(
    val name: String,
    val streak: Int,
    val studentClass: String
)

@Composable
fun ConnectScreen(
    currentUserId: String,
    isGuest: Boolean,
    doubts: List<StudyDoubtDoc>,
    solutions: List<DoubtSolutionDoc>,
    connectPeers: List<ConnectPeerDoc>,
    incomingRequests: List<DoubtRequestDoc>,
    sentRequests: List<DoubtRequestDoc>,
    lastPostedDoubtId: String?,
    onClearLastPostedDoubt: () -> Unit,
    onPostDoubt: (
        subject: String,
        topic: String,
        description: String,
        photoPreset: String,
        photoLocalPath: String,
        videoLabel: String
    ) -> Unit,
    onToggleDoubtUpvote: (StudyDoubtDoc) -> Unit,
    onToggleDoubtSolved: (doubtId: String, solved: Boolean) -> Unit,
    onDeleteDoubt: (String) -> Unit,
    onAddSolution: (doubtId: String, text: String, photoLocalPath: String, videoLabel: String) -> Unit,
    onDeleteSolution: (String) -> Unit,
    onSendDoubtRequest: (doubt: StudyDoubtDoc, recipient: ConnectPeerDoc, note: String) -> Unit,
    onRespondToDoubtRequest: (requestId: String, status: String) -> Unit,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val context = LocalContext.current

    var mode by rememberSaveable { mutableStateOf(ConnectMode.ASK) }

    // Ask Doubt composer state
    var selectedSubject by rememberSaveable { mutableStateOf(StudyDoubtDoc.SUBJECT_PHYSICS) }
    var topicInput by rememberSaveable { mutableStateOf("") }
    var descriptionInput by rememberSaveable { mutableStateOf("") }
    var selectedPhotoPreset by rememberSaveable { mutableStateOf("") }
    var selectedPhotoLocalPath by rememberSaveable { mutableStateOf("") }
    var selectedVideoLabel by rememberSaveable { mutableStateOf("") }
    var pendingRecordedVideoName by remember { mutableStateOf("") }

    // Browse & Solve Doubt filter state
    var subjectFilter by rememberSaveable { mutableStateOf("All") }
    var statusFilter by rememberSaveable { mutableStateOf(DoubtStatusFilter.OPEN) }
    var autoExpandReplyDoubtId by rememberSaveable { mutableStateOf<String?>(null) }

    // Peer solve request picker target doubt
    var requestTargetDoubt by remember { mutableStateOf<StudyDoubtDoc?>(null) }

    // Clean 3-field sender profile popup (Name, Streak, Class ONLY)
    var activeSenderPopup by remember { mutableStateOf<SenderProfilePopupData?>(null) }

    // Zero-permission Android Photo Picker for image and video attachments
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = copyPickedPhotoToCache(context, uri)
            if (savedPath != null) {
                selectedPhotoLocalPath = savedPath
            }
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedVideoLabel = resolveDisplayName(context, uri) ?: "Short video clip"
        }
    }

    val videoRecorderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { saved ->
        if (saved && pendingRecordedVideoName.isNotBlank()) {
            selectedVideoLabel = pendingRecordedVideoName
        }
    }

    val solutionsByDoubt = remember(solutions) {
        solutions.groupBy { it.doubtId }
    }
    val sentRequestsByDoubt = remember(sentRequests) {
        sentRequests.groupBy { it.doubtId }
    }
    val activeIncomingRequests = remember(incomingRequests) {
        incomingRequests.filter {
            it.status == DoubtRequestDoc.STATUS_PENDING || it.status == DoubtRequestDoc.STATUS_ACCEPTED
        }
    }
    val recentlyPostedDoubt = remember(doubts, lastPostedDoubtId) {
        lastPostedDoubtId?.let { id -> doubts.firstOrNull { it.id == id } }
    }
    val openDoubtCount = remember(doubts) { doubts.count { !it.solved } }
    val myDoubts = remember(doubts, currentUserId) {
        doubts.filter { it.authorId == currentUserId }
    }
    val filteredSolveDoubts = remember(doubts, subjectFilter, statusFilter) {
        doubts.filter { doubt ->
            val subjectOk = subjectFilter == "All" || doubt.subject.equals(subjectFilter, ignoreCase = true)
            val statusOk = when (statusFilter) {
                DoubtStatusFilter.OPEN -> !doubt.solved
                DoubtStatusFilter.SOLVED -> doubt.solved
                DoubtStatusFilter.ALL -> true
            }
            subjectOk && statusOk
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =================================================================
        // INCOMING PEER SOLVE REQUESTS FOR CURRENT USER
        // =================================================================
        if (activeIncomingRequests.isNotEmpty()) {
            IncomingSolveRequestsSection(
                requests = activeIncomingRequests,
                onAcceptAndSolve = { req ->
                    if (req.status == DoubtRequestDoc.STATUS_PENDING) {
                        onRespondToDoubtRequest(req.id, DoubtRequestDoc.STATUS_ACCEPTED)
                    }
                    mode = ConnectMode.SOLVE
                    subjectFilter = "All"
                    statusFilter = DoubtStatusFilter.ALL
                    autoExpandReplyDoubtId = req.doubtId
                },
                onMarkSolved = { req ->
                    onRespondToDoubtRequest(req.id, DoubtRequestDoc.STATUS_SOLVED)
                },
                onDecline = { req ->
                    onRespondToDoubtRequest(req.id, DoubtRequestDoc.STATUS_DECLINED)
                }
            )
        }

        // =================================================================
        // TWO PROMINENT TOP MODE OPTIONS: Ask Doubt vs Browse & Solve Doubts
        // =================================================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ConnectModeButton(
                title = stringResource(R.string.connect_ask_doubt),
                subtitle = stringResource(R.string.connect_ask_subtitle),
                symbol = "+",
                active = mode == ConnectMode.ASK,
                onClick = { mode = ConnectMode.ASK },
                modifier = Modifier
                    .weight(1f)
                    .testTag("connect_mode_ask")
            )
            ConnectModeButton(
                title = stringResource(R.string.connect_solve_doubt),
                subtitle = stringResource(R.string.connect_open_doubts_count, openDoubtCount),
                symbol = "✓",
                active = mode == ConnectMode.SOLVE,
                onClick = { mode = ConnectMode.SOLVE },
                modifier = Modifier
                    .weight(1f)
                    .testTag("connect_mode_solve")
            )
        }

        if (mode == ConnectMode.ASK) {
            // =============================================================
            // ASK DOUBT COMPOSER CARD
            // =============================================================
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.connect_ask_card_title),
                                color = colors.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.connect_ask_card_subtitle),
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.goldBadgeFill)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.connect_ask_mode_badge),
                                color = colors.brandDeep,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

                    // Subject Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.connect_label_subject),
                            color = colors.textBody,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudyDoubtDoc.SUBJECTS.forEach { subject ->
                                val isSelected = selectedSubject == subject
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isSelected) colors.gold else colors.deepInset)
                                        .border(
                                            1.dp,
                                            if (isSelected) colors.gold else colors.insetBorder,
                                            RoundedCornerShape(50)
                                        )
                                        .clickable { selectedSubject = subject }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                        .testTag("connect_subject_$subject")
                                ) {
                                    Text(
                                        text = subject,
                                        color = if (isSelected) colors.textOnGold else colors.textBody,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // Topic / Chapter Input
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.connect_label_topic),
                            color = colors.textBody,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        EmeraldTextField(
                            value = topicInput,
                            onValueChange = { topicInput = it },
                            placeholder = stringResource(R.string.connect_topic_placeholder),
                            cornerRadius = 16.dp,
                            modifier = Modifier.testTag("connect_topic_input")
                        )
                    }

                    // Doubt Description Input
                    EmeraldTextField(
                        value = descriptionInput,
                        onValueChange = { descriptionInput = it },
                        placeholder = stringResource(R.string.connect_desc_placeholder),
                        singleLine = false,
                        minLines = 3,
                        maxLines = 6,
                        cornerRadius = 16.dp,
                        minHeight = 96.dp,
                        modifier = Modifier.testTag("connect_desc_input")
                    )

                    // Photo / Diagram Attachment Box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.deepInset)
                            .border(1.dp, colors.insetBorder, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = null,
                                    tint = colors.textBody,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.connect_photo_label),
                                    color = colors.textBody,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SmallAttachmentButton(
                                    label = stringResource(R.string.connect_choose_photo),
                                    isPrimary = false,
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("connect_choose_photo_button")
                                )
                                SmallAttachmentButton(
                                    label = stringResource(R.string.connect_diagram_preset),
                                    isPrimary = true,
                                    onClick = {
                                        val presets = StudyDoubtDoc.DIAGRAM_PRESETS
                                        val nextIdx = (presets.indexOf(selectedPhotoPreset) + 1) % presets.size
                                        selectedPhotoPreset = presets[nextIdx]
                                    },
                                    modifier = Modifier.testTag("connect_diagram_preset_button")
                                )
                            }
                        }

                        if (selectedPhotoLocalPath.isNotBlank()) {
                            LocalPhotoPreview(
                                path = selectedPhotoLocalPath,
                                onRemove = { selectedPhotoLocalPath = "" }
                            )
                        }
                        if (selectedPhotoPreset.isNotBlank()) {
                            AttachmentPill(
                                icon = Icons.Outlined.Image,
                                label = "Diagram: $selectedPhotoPreset",
                                onRemove = { selectedPhotoPreset = "" }
                            )
                        }
                    }

                    // Short Video Upload / Record Attachment Box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.deepInset)
                            .border(1.dp, colors.insetBorder, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Videocam,
                                    contentDescription = null,
                                    tint = colors.textBody,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.connect_video_label),
                                    color = colors.textBody,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SmallAttachmentButton(
                                    label = stringResource(R.string.connect_upload_video),
                                    isPrimary = false,
                                    onClick = {
                                        videoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("connect_upload_video_button")
                                )
                                SmallAttachmentButton(
                                    label = stringResource(R.string.connect_record_video),
                                    isPrimary = true,
                                    onClick = {
                                        val captureTarget = createVideoCaptureUri(context)
                                        if (captureTarget != null) {
                                            pendingRecordedVideoName = captureTarget.second
                                            runCatching {
                                                videoRecorderLauncher.launch(captureTarget.first)
                                            }.onFailure {
                                                selectedVideoLabel = "Recorded doubt clip"
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("connect_record_video_button")
                                )
                            }
                        }

                        if (selectedVideoLabel.isNotBlank()) {
                            AttachmentPill(
                                icon = Icons.Outlined.Videocam,
                                label = selectedVideoLabel,
                                onRemove = { selectedVideoLabel = "" }
                            )
                        }
                    }

                    // Submit Doubt Button
                    GoldButton(
                        onClick = {
                            if (descriptionInput.isNotBlank()) {
                                onPostDoubt(
                                    selectedSubject,
                                    topicInput.trim(),
                                    descriptionInput.trim(),
                                    selectedPhotoPreset,
                                    selectedPhotoLocalPath,
                                    selectedVideoLabel
                                )
                                topicInput = ""
                                descriptionInput = ""
                                selectedPhotoPreset = ""
                                selectedPhotoLocalPath = ""
                                selectedVideoLabel = ""
                            }
                        },
                        cornerRadius = 16.dp,
                        minHeight = 48.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("connect_post_doubt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.connect_post_doubt),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Post-Doubt Prompt: Send direct solve request to a peer right after posting
            if (recentlyPostedDoubt != null) {
                PostDoubtSolveRequestBanner(
                    doubt = recentlyPostedDoubt,
                    onSendRequestClick = { requestTargetDoubt = recentlyPostedDoubt },
                    onDismiss = onClearLastPostedDoubt
                )
            }

            // Recent Doubts Posted by User
            if (myDoubts.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.connect_your_doubts_header),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                myDoubts.forEach { doubt ->
                    DoubtFeedCard(
                        doubt = doubt,
                        solutions = solutionsByDoubt[doubt.id].orEmpty(),
                        sentRequests = sentRequestsByDoubt[doubt.id].orEmpty(),
                        currentUserId = currentUserId,
                        autoExpandReply = autoExpandReplyDoubtId == doubt.id,
                        onOpenSenderProfile = {
                            activeSenderPopup = SenderProfilePopupData(
                                name = doubt.authorName,
                                streak = doubt.authorStreak,
                                studentClass = doubt.authorClass
                            )
                        },
                        onToggleUpvote = { onToggleDoubtUpvote(doubt) },
                        onToggleSolved = { onToggleDoubtSolved(doubt.id, !doubt.solved) },
                        onDeleteDoubt = { onDeleteDoubt(doubt.id) },
                        onAddSolution = { text, photoPath, videoLabel ->
                            onAddSolution(doubt.id, text, photoPath, videoLabel)
                        },
                        onDeleteSolution = onDeleteSolution,
                        onRequestPeer = { requestTargetDoubt = doubt }
                    )
                }
            }
        } else {
            // =============================================================
            // BROWSE & SOLVE DOUBTS FEED
            // =============================================================
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val subjects = listOf("All") + StudyDoubtDoc.SUBJECTS
                    subjects.forEach { subj ->
                        val active = subjectFilter == subj
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) colors.gold else colors.cardSurface)
                                .border(
                                    1.dp,
                                    if (active) colors.gold else colors.cardBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable { subjectFilter = subj }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = subj,
                                color = if (active) colors.textOnGold else colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        DoubtStatusFilter.OPEN to stringResource(R.string.connect_filter_open),
                        DoubtStatusFilter.ALL to stringResource(R.string.connect_filter_all),
                        DoubtStatusFilter.SOLVED to stringResource(R.string.connect_filter_solved)
                    ).forEach { (filter, label) ->
                        val active = statusFilter == filter
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) colors.goldBadgeFill else colors.buttonSurface)
                                .border(
                                    1.dp,
                                    if (active) colors.goldBadgeBorder else colors.buttonBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable { statusFilter = filter }
                                .padding(horizontal = 13.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) colors.brandDeep else colors.textSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (filteredSolveDoubts.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.goldBadgeFill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Forum,
                                contentDescription = null,
                                tint = colors.gold,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.connect_empty_solve_title),
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.connect_empty_solve_subtitle),
                            color = colors.textSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }
            } else {
                filteredSolveDoubts.forEach { doubt ->
                    DoubtFeedCard(
                        doubt = doubt,
                        solutions = solutionsByDoubt[doubt.id].orEmpty(),
                        sentRequests = sentRequestsByDoubt[doubt.id].orEmpty(),
                        currentUserId = currentUserId,
                        autoExpandReply = autoExpandReplyDoubtId == doubt.id,
                        onOpenSenderProfile = {
                            activeSenderPopup = SenderProfilePopupData(
                                name = doubt.authorName,
                                streak = doubt.authorStreak,
                                studentClass = doubt.authorClass
                            )
                        },
                        onToggleUpvote = { onToggleDoubtUpvote(doubt) },
                        onToggleSolved = { onToggleDoubtSolved(doubt.id, !doubt.solved) },
                        onDeleteDoubt = { onDeleteDoubt(doubt.id) },
                        onAddSolution = { text, photoPath, videoLabel ->
                            onAddSolution(doubt.id, text, photoPath, videoLabel)
                            val matchingAccepted = activeIncomingRequests.firstOrNull {
                                it.doubtId == doubt.id && it.status == DoubtRequestDoc.STATUS_ACCEPTED
                            }
                            if (matchingAccepted != null) {
                                onRespondToDoubtRequest(matchingAccepted.id, DoubtRequestDoc.STATUS_SOLVED)
                            }
                            if (autoExpandReplyDoubtId == doubt.id) {
                                autoExpandReplyDoubtId = null
                            }
                        },
                        onDeleteSolution = onDeleteSolution,
                        onRequestPeer = { requestTargetDoubt = doubt }
                    )
                }
            }
        }
    }

    // Peer Solve Request Picker Modal
    requestTargetDoubt?.let { targetDoubt ->
        RequestPeerSolveDialog(
            doubt = targetDoubt,
            isGuest = isGuest,
            currentUserId = currentUserId,
            peers = connectPeers,
            sentRequestsForDoubt = sentRequestsByDoubt[targetDoubt.id].orEmpty(),
            onSendRequest = { peer, note ->
                onSendDoubtRequest(targetDoubt, peer, note)
            },
            onSignInClick = {
                requestTargetDoubt = null
                onSignInClick()
            },
            onDismiss = { requestTargetDoubt = null }
        )
    }

    // Clean Sender Profile Popup showing ONLY 3 basic details: Name, Streak, and Class
    activeSenderPopup?.let { sender ->
        SenderBasicProfileDialog(
            sender = sender,
            onDismiss = { activeSenderPopup = null }
        )
    }
}

@Composable
private fun SenderBasicProfileDialog(
    sender: SenderProfilePopupData,
    onDismiss: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val initial = sender.name.trim().firstOrNull()?.uppercase(Locale.US) ?: "S"
    val streakDisplay = if (sender.streak < 0) {
        stringResource(R.string.connect_profile_private)
    } else {
        stringResource(R.string.connect_profile_streak_days, sender.streak)
    }
    val classDisplay = sender.studentClass.ifBlank { stringResource(R.string.connect_profile_not_set) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.testTag("sender_profile_popup")
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(colors.gold, colors.amberBright)
                            )
                        )
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(colors.goldBadgeFill),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        color = colors.goldBright,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = stringResource(R.string.connect_sender_popup_title),
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SenderDetailRow(
                    label = stringResource(R.string.connect_sender_label_name),
                    value = sender.name,
                    modifier = Modifier.testTag("sender_popup_name")
                )
                SenderDetailRow(
                    label = stringResource(R.string.connect_sender_label_streak),
                    value = streakDisplay,
                    isHighlight = sender.streak >= 0,
                    modifier = Modifier.testTag("sender_popup_streak")
                )
                SenderDetailRow(
                    label = stringResource(R.string.connect_sender_label_class),
                    value = classDisplay,
                    modifier = Modifier.testTag("sender_popup_class")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("sender_popup_close")
            ) {
                Text(
                    text = stringResource(R.string.cd_close),
                    color = colors.gold,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
private fun SenderDetailRow(
    label: String,
    value: String,
    isHighlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isHighlight) colors.amberSurface else colors.deepInset)
            .border(
                1.dp,
                if (isHighlight) colors.amberBorder else colors.insetBorder,
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            color = if (isHighlight) colors.amber else colors.textPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ConnectModeButton(
    title: String,
    subtitle: String,
    symbol: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (active) colors.gold else colors.cardSurface,
        border = BorderStroke(1.dp, if (active) colors.gold else colors.cardBorder),
        shadowElevation = if (active) 3.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (active) colors.textOnGold else colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (active) colors.textOnGold.copy(alpha = 0.88f) else colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = symbol,
                color = if (active) colors.textOnGold else colors.gold,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun SmallAttachmentButton(
    label: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (isPrimary) colors.goldBadgeFill else colors.cardSurface)
            .border(
                1.dp,
                if (isPrimary) colors.goldBadgeBorder else colors.cardBorder,
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (isPrimary) colors.brandDeep else colors.textBody,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun AttachmentPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onRemove: (() -> Unit)? = null
) {
    val colors = NoorStudyThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardSurface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.gold,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onRemove != null) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = colors.textMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun LocalPhotoPreview(
    path: String,
    onRemove: (() -> Unit)? = null
) {
    val colors = NoorStudyThemeTokens.colors
    val bitmap = remember(path) {
        runCatching {
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }.getOrNull()
    }
    if (bitmap != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.connect_photo_label),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth()
            )
            if (onRemove != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.textPrimary.copy(alpha = 0.72f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = colors.textOnGold,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DoubtFeedCard(
    doubt: StudyDoubtDoc,
    solutions: List<DoubtSolutionDoc>,
    sentRequests: List<DoubtRequestDoc>,
    currentUserId: String,
    autoExpandReply: Boolean,
    onOpenSenderProfile: () -> Unit,
    onToggleUpvote: () -> Unit,
    onToggleSolved: () -> Unit,
    onDeleteDoubt: () -> Unit,
    onAddSolution: (text: String, photoLocalPath: String, videoLabel: String) -> Unit,
    onDeleteSolution: (String) -> Unit,
    onRequestPeer: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val context = LocalContext.current
    val isOwner = doubt.authorId == currentUserId
    val isUpvoted = currentUserId in doubt.upvoterIds
    val upvoteCount = doubt.upvoterIds.size

    var replyText by remember(doubt.id) { mutableStateOf("") }
    var replyPhotoPath by remember(doubt.id) { mutableStateOf("") }
    var replyVideoLabel by remember(doubt.id) { mutableStateOf("") }
    var showReplyComposer by remember(doubt.id) { mutableStateOf(autoExpandReply) }

    LaunchedEffect(autoExpandReply) {
        if (autoExpandReply) {
            showReplyComposer = true
        }
    }

    val replyPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val saved = copyPickedPhotoToCache(context, uri)
            if (saved != null) replyPhotoPath = saved
        }
    }

    val replyVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            replyVideoLabel = resolveDisplayName(context, uri) ?: "Reply video clip"
        }
    }

    val timeLabel = remember(doubt.createdAt) {
        val date = doubt.createdAt?.toDate() ?: Date()
        SimpleDateFormat("d MMM, h:mm a", Locale.US).format(date)
    }
    val senderInitial = remember(doubt.authorName) {
        doubt.authorName.trim().firstOrNull()?.uppercase(Locale.US) ?: "S"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("doubt_card_${doubt.id}"),
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Instagram-inspired Clickable Sender Profile Row + Owner Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenSenderProfile)
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                        .testTag("doubt_sender_row_${doubt.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(colors.gold, colors.amberBright)
                                )
                            )
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(colors.goldBadgeFill),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = senderInitial,
                            color = colors.goldBright,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doubt.authorName,
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = timeLabel,
                            color = colors.textMuted,
                            fontSize = 11.5.sp,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.goldBadgeFill)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = doubt.subject,
                            color = colors.brandDeep,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (doubt.solved) colors.checkFill else colors.amberSurface)
                            .border(
                                1.dp,
                                if (doubt.solved) colors.emerald.copy(alpha = 0.35f) else colors.amberBorder,
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (doubt.solved) {
                                stringResource(R.string.connect_badge_solved)
                            } else {
                                stringResource(R.string.connect_badge_open)
                            },
                            color = if (doubt.solved) colors.emerald else colors.amber,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (isOwner) {
                        IconButton(
                            onClick = onDeleteDoubt,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_note),
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (doubt.topic.isNotBlank()) {
                Text(
                    text = doubt.topic,
                    color = colors.textPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = doubt.description,
                color = colors.textBody,
                fontSize = 13.5.sp,
                lineHeight = 20.sp
            )

            if (doubt.photoLocalPath.isNotBlank()) {
                LocalPhotoPreview(path = doubt.photoLocalPath)
            }
            if (doubt.photoPreset.isNotBlank()) {
                AttachmentPill(
                    icon = Icons.Outlined.Image,
                    label = "Diagram: ${doubt.photoPreset}"
                )
            }
            if (doubt.videoLabel.isNotBlank()) {
                AttachmentPill(
                    icon = Icons.Outlined.Videocam,
                    label = doubt.videoLabel
                )
            }

            HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

            // Social Action Bar: Upvote • Reply • Request Peer (Owner) • Mark Solved (Owner)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Upvote button
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isUpvoted) colors.goldBadgeFill else colors.buttonSurface)
                        .border(
                            1.dp,
                            if (isUpvoted) colors.goldBadgeBorder else colors.buttonBorder,
                            RoundedCornerShape(50)
                        )
                        .clickable(onClick = onToggleUpvote)
                        .defaultMinSize(minHeight = 36.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("doubt_upvote_${doubt.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isUpvoted) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = stringResource(R.string.connect_upvote),
                        tint = if (isUpvoted) colors.gold else colors.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (upvoteCount > 0) "$upvoteCount" else stringResource(R.string.connect_upvote),
                        color = if (isUpvoted) colors.brandDeep else colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Reply / Solutions toggle
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.goldBadgeFill)
                        .clickable { showReplyComposer = !showReplyComposer }
                        .defaultMinSize(minHeight = 36.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("doubt_reply_toggle_${doubt.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Forum,
                        contentDescription = null,
                        tint = colors.gold,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (solutions.isEmpty()) {
                            stringResource(R.string.connect_write_solution)
                        } else {
                            stringResource(R.string.connect_solutions_count, solutions.size)
                        },
                        color = colors.brandDeep,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isOwner && !doubt.solved) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.amberSurface)
                            .border(1.dp, colors.amberBorder, RoundedCornerShape(50))
                            .clickable(onClick = onRequestPeer)
                            .defaultMinSize(minHeight = 36.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("doubt_request_peer_${doubt.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonAdd,
                            contentDescription = null,
                            tint = colors.amber,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stringResource(R.string.connect_request_peer_button),
                            color = colors.amber,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isOwner) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (doubt.solved) colors.buttonSurface else colors.checkFill)
                            .border(
                                1.dp,
                                if (doubt.solved) colors.buttonBorder else colors.emerald.copy(alpha = 0.35f),
                                RoundedCornerShape(50)
                            )
                            .clickable(onClick = onToggleSolved)
                            .defaultMinSize(minHeight = 36.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("doubt_solved_toggle_${doubt.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (doubt.solved) {
                                stringResource(R.string.connect_reopen)
                            } else {
                                stringResource(R.string.connect_mark_solved)
                            },
                            color = if (doubt.solved) colors.textSecondary else colors.emerald,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (isOwner && sentRequests.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.connect_requested_peers_label),
                        color = colors.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sentRequests.forEach { req ->
                            RequestStatusChip(
                                peerName = req.recipientName,
                                status = req.status
                            )
                        }
                    }
                }
            }

            // Solutions Thread
            if (solutions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    solutions.forEach { sol ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.deepInset)
                                .border(1.dp, colors.insetBorder, RoundedCornerShape(16.dp))
                                .padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.emerald,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = sol.authorName,
                                        color = colors.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (sol.authorId == currentUserId) {
                                    IconButton(
                                        onClick = { onDeleteSolution(sol.id) },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_delete_note),
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = sol.text,
                                color = colors.textBody,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                            if (sol.photoLocalPath.isNotBlank()) {
                                LocalPhotoPreview(path = sol.photoLocalPath)
                            }
                            if (sol.videoLabel.isNotBlank()) {
                                AttachmentPill(
                                    icon = Icons.Outlined.Videocam,
                                    label = sol.videoLabel
                                )
                            }
                        }
                    }
                }
            }

            // Inline Solution Composer with Text + Photo + Video attachments
            if (showReplyComposer) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.insetBorder, RoundedCornerShape(16.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmeraldTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = stringResource(R.string.connect_solution_placeholder),
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4,
                        cornerRadius = 14.dp,
                        modifier = Modifier.testTag("reply_input_${doubt.id}")
                    )

                    if (replyPhotoPath.isNotBlank()) {
                        LocalPhotoPreview(
                            path = replyPhotoPath,
                            onRemove = { replyPhotoPath = "" }
                        )
                    }
                    if (replyVideoLabel.isNotBlank()) {
                        AttachmentPill(
                            icon = Icons.Outlined.Videocam,
                            label = replyVideoLabel,
                            onRemove = { replyVideoLabel = "" }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallAttachmentButton(
                                label = stringResource(R.string.connect_reply_add_photo),
                                isPrimary = false,
                                onClick = {
                                    replyPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            SmallAttachmentButton(
                                label = stringResource(R.string.connect_reply_add_video),
                                isPrimary = false,
                                onClick = {
                                    replyVideoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.gold)
                                .clickable {
                                    if (replyText.isNotBlank()) {
                                        onAddSolution(replyText.trim(), replyPhotoPath, replyVideoLabel)
                                        replyText = ""
                                        replyPhotoPath = ""
                                        replyVideoLabel = ""
                                        showReplyComposer = false
                                    }
                                }
                                .defaultMinSize(minHeight = 36.dp)
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                .testTag("reply_submit_${doubt.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.connect_post_solution),
                                    color = colors.textOnGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = null,
                                    tint = colors.textOnGold,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PostDoubtSolveRequestBanner(
    doubt: StudyDoubtDoc,
    onSendRequestClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("post_doubt_request_banner"),
        shape = RoundedCornerShape(20.dp),
        color = colors.amberSurface,
        border = BorderStroke(1.dp, colors.amberBorder),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.goldBadgeFill)
                            .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonAdd,
                            contentDescription = null,
                            tint = colors.goldBright,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.connect_posted_prompt_title),
                            color = colors.textPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = stringResource(R.string.connect_posted_prompt_subtitle),
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("dismiss_post_doubt_banner")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (doubt.topic.isNotBlank() || doubt.description.isNotBlank()) {
                Text(
                    text = "${doubt.subject}: ${doubt.topic.ifBlank { doubt.description }}",
                    color = colors.textBody,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            GoldButton(
                onClick = onSendRequestClick,
                cornerRadius = 14.dp,
                minHeight = 46.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_doubt_send_request_cta")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.connect_request_peer_cta),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun IncomingSolveRequestsSection(
    requests: List<DoubtRequestDoc>,
    onAcceptAndSolve: (DoubtRequestDoc) -> Unit,
    onMarkSolved: (DoubtRequestDoc) -> Unit,
    onDecline: (DoubtRequestDoc) -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val pendingCount = remember(requests) {
        requests.count { it.status == DoubtRequestDoc.STATUS_PENDING }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incoming_solve_requests_section"),
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.goldBadgeBorder),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = null,
                        tint = colors.goldBright,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = stringResource(R.string.connect_incoming_requests_title),
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                if (pendingCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.purpleSoft)
                            .border(1.dp, colors.purple.copy(alpha = 0.28f), RoundedCornerShape(50))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.connect_incoming_requests_pending, pendingCount),
                            color = colors.purple,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            requests.forEach { req ->
                val isPending = req.status == DoubtRequestDoc.STATUS_PENDING
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.insetBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp)
                        .testTag("incoming_request_card_${req.id}"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.connect_request_from_label,
                                req.senderName,
                                req.doubtSubject
                            ),
                            color = colors.goldBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        RequestStatusChip(peerName = null, status = req.status)
                    }

                    if (req.doubtTopic.isNotBlank()) {
                        Text(
                            text = req.doubtTopic,
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (req.doubtDescription.isNotBlank()) {
                        Text(
                            text = req.doubtDescription,
                            color = colors.textBody,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (req.note.isNotBlank()) {
                        Text(
                            text = "\"${req.note}\"",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(colors.gold)
                                .clickable { onAcceptAndSolve(req) }
                                .defaultMinSize(minHeight = 38.dp)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("accept_solve_request_${req.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.connect_request_accept_solve),
                                color = colors.textOnGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        if (isPending) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.buttonSurface)
                                    .border(1.dp, colors.buttonBorder, RoundedCornerShape(50))
                                    .clickable { onDecline(req) }
                                    .defaultMinSize(minHeight = 38.dp)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("decline_request_${req.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.connect_request_decline),
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.checkFill)
                                    .border(1.dp, colors.emerald.copy(alpha = 0.35f), RoundedCornerShape(50))
                                    .clickable { onMarkSolved(req) }
                                    .defaultMinSize(minHeight = 38.dp)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("mark_solved_request_${req.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.connect_request_mark_solved),
                                    color = colors.emerald,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestPeerSolveDialog(
    doubt: StudyDoubtDoc,
    isGuest: Boolean,
    currentUserId: String,
    peers: List<ConnectPeerDoc>,
    sentRequestsForDoubt: List<DoubtRequestDoc>,
    onSendRequest: (peer: ConnectPeerDoc, note: String) -> Unit,
    onSignInClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    var searchQuery by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    val availablePeers = remember(peers, currentUserId, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        peers.filter { peer ->
            peer.userId.isNotBlank() && peer.userId != currentUserId
        }.filter { peer ->
            q.isEmpty() ||
                peer.displayName.lowercase(Locale.US).contains(q) ||
                peer.studentClass.lowercase(Locale.US).contains(q) ||
                peer.targetExam.lowercase(Locale.US).contains(q)
        }
    }
    val sentByRecipient = remember(sentRequestsForDoubt) {
        sentRequestsForDoubt.associateBy { it.recipientId }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.connect_request_modal_title),
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.testTag("request_peer_dialog_title")
                )
                Text(
                    text = "${doubt.subject}: ${doubt.topic.ifBlank { doubt.description }}",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            if (isGuest) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.connect_request_guest_note),
                        color = colors.textBody,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    GoldButton(
                        onClick = onSignInClick,
                        cornerRadius = 14.dp,
                        minHeight = 46.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("request_peer_signin_button")
                    ) {
                        Text(
                            text = stringResource(R.string.btn_sign_in_google),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EmeraldTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = stringResource(R.string.connect_request_search_placeholder),
                        cornerRadius = 14.dp,
                        modifier = Modifier.testTag("request_peer_search_input")
                    )

                    EmeraldTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        placeholder = stringResource(R.string.connect_request_note_placeholder),
                        cornerRadius = 14.dp,
                        modifier = Modifier.testTag("request_peer_note_input")
                    )

                    if (availablePeers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.deepInset)
                                .border(1.dp, colors.insetBorder, RoundedCornerShape(14.dp))
                                .padding(14.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.connect_request_empty_peers),
                                color = colors.textSecondary,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availablePeers.forEach { peer ->
                                val existingReq = sentByRecipient[peer.userId]
                                val initial = peer.displayName.trim().firstOrNull()?.uppercase(Locale.US) ?: "S"
                                val subline = listOf(peer.studentClass, peer.targetExam)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.deepInset)
                                        .border(1.dp, colors.insetBorder, RoundedCornerShape(14.dp))
                                        .padding(horizontal = 10.dp, vertical = 9.dp)
                                        .testTag("request_peer_row_${peer.userId}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(colors.goldBadgeFill)
                                                .border(1.dp, colors.goldBadgeBorder, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = initial,
                                                color = colors.goldBright,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = peer.displayName,
                                                color = colors.textPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val meta = buildString {
                                                if (subline.isNotBlank()) append(subline)
                                                if (peer.streak > 0) {
                                                    if (isNotEmpty()) append(" • ")
                                                    append("🔥 ${peer.streak}d")
                                                }
                                            }
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    color = colors.textSecondary,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    if (existingReq != null) {
                                        RequestStatusChip(peerName = null, status = existingReq.status)
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(colors.gold)
                                                .clickable {
                                                    onSendRequest(peer, noteInput.trim())
                                                }
                                                .defaultMinSize(minHeight = 36.dp)
                                                .padding(horizontal = 13.dp, vertical = 7.dp)
                                                .testTag("send_peer_request_${peer.userId}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(R.string.connect_request_send_button),
                                                color = colors.textOnGold,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("request_peer_dialog_close")
            ) {
                Text(
                    text = stringResource(R.string.cd_close),
                    color = colors.gold,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
private fun RequestStatusChip(
    peerName: String?,
    status: String
) {
    val colors = NoorStudyThemeTokens.colors
    val statusLabel = when (status) {
        DoubtRequestDoc.STATUS_ACCEPTED -> stringResource(R.string.connect_status_accepted)
        DoubtRequestDoc.STATUS_DECLINED -> stringResource(R.string.connect_status_declined)
        DoubtRequestDoc.STATUS_SOLVED -> stringResource(R.string.connect_status_solved)
        else -> stringResource(R.string.connect_status_pending)
    }
    val bgColor: Color
    val borderColor: Color
    val textColor: Color
    when (status) {
        DoubtRequestDoc.STATUS_ACCEPTED, DoubtRequestDoc.STATUS_SOLVED -> {
            bgColor = colors.checkFill
            borderColor = colors.emerald.copy(alpha = 0.35f)
            textColor = colors.emerald
        }
        DoubtRequestDoc.STATUS_DECLINED -> {
            bgColor = colors.danger.copy(alpha = 0.10f)
            borderColor = colors.danger.copy(alpha = 0.35f)
            textColor = colors.danger
        }
        else -> {
            bgColor = colors.purpleSoft
            borderColor = colors.purple.copy(alpha = 0.28f)
            textColor = colors.purple
        }
    }
    val text = if (!peerName.isNullOrBlank()) "$peerName • $statusLabel" else statusLabel

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun createVideoCaptureUri(context: Context): Pair<Uri, String>? {
    return runCatching {
        val dir = File(context.cacheDir, "connect_videos").apply { mkdirs() }
        val fileName = "doubt_clip_${System.currentTimeMillis()}.mp4"
        val file = File(dir, fileName)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        uri to fileName
    }.getOrNull()
}

private fun copyPickedPhotoToCache(context: Context, uri: Uri): String? {
    return runCatching {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        val bitmap = input.use { BitmapFactory.decodeStream(it) } ?: return null
        val dir = File(context.cacheDir, "connect_photos").apply { mkdirs() }
        val outFile = File(dir, "doubt_${UUID.randomUUID()}.jpg")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        outFile.absolutePath
    }.getOrNull()
}

private fun resolveDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)
                } else {
                    null
                }
            }
    }.getOrNull()
}
