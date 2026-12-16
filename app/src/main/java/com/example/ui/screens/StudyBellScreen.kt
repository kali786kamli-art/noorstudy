package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DailyStudyGoalDoc
import com.example.ui.components.EmeraldCard
import com.example.ui.components.EmeraldTextField
import com.example.ui.components.GoldButton
import com.example.ui.theme.NoorStudyThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class DayConsistencyItem(
    val dateKey: String,
    val dayShortName: String,
    val dayOfMonth: String,
    val isToday: Boolean,
    val isCompleted: Boolean
)

private data class LocalMotivationVideo(
    val id: String,
    val title: String,
    val localPath: String,
    val addedAtMillis: Long
)

@Composable
fun StudyBellScreen(
    currentUserId: String,
    todayDateKey: String,
    dailyGoals: List<DailyStudyGoalDoc>,
    currentStreak: Int,
    bestStreak: Int,
    totalDays: Int,
    isTappedToday: Boolean,
    soundEnabled: Boolean,
    last7Days: List<DayConsistencyItem>,
    onAddDailyGoal: (String) -> Unit,
    onToggleDailyGoal: (DailyStudyGoalDoc) -> Unit,
    onDeleteDailyGoal: (String) -> Unit,
    onToggleCheckInDate: (String) -> Unit,
    onRingStudyBell: () -> Unit,
    onToggleSound: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showAddGoalDialog by remember { mutableStateOf(false) }
    var motivationVideos by remember(currentUserId) {
        mutableStateOf(loadMotivationVideos(context, currentUserId))
    }
    var playingVideo by remember { mutableStateOf<LocalMotivationVideo?>(null) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    copyMotivationVideoToStorage(context, uri)
                }
                if (saved != null) {
                    val updated = listOf(saved) + motivationVideos
                    motivationVideos = updated
                    saveMotivationVideos(context, currentUserId, updated)
                }
            }
        }
    }

    val ringAccent by animateColorAsState(
        targetValue = if (isTappedToday) colors.bellGreen else colors.amberBright,
        animationSpec = tween(300),
        label = "ringAccent"
    )
    val bellButtonCd = stringResource(R.string.cd_study_bell_button)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =================================================================
        // DARK SLATE-NAVY STREAK HERO WITH CIRCULAR STUDY BELL BUTTON
        // =================================================================
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(colors.darkHeroStart, colors.darkHeroEnd)
                    )
                )
                .padding(18.dp)
                .testTag("streak_hero_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.streak_hero_overline),
                            color = colors.amberBright.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = currentStreak.toString(),
                                color = colors.amberBright,
                                fontSize = 40.sp,
                                fontWeight = FontWeight.Black,
                                lineHeight = 42.sp,
                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                            )
                            Text(
                                text = "\uD83D\uDD25 Days",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.streak_hero_meta, bestStreak, totalDays),
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Interactive Circular Study Bell Button
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isTappedToday) {
                                        colors.bellGreen.copy(alpha = 0.2f)
                                    } else {
                                        Color.White.copy(alpha = 0.08f)
                                    }
                                )
                                .border(3.dp, ringAccent, CircleShape)
                                .semantics { contentDescription = bellButtonCd }
                                .clickable(
                                    enabled = !isTappedToday,
                                    role = Role.Button,
                                    onClick = onRingStudyBell
                                )
                                .testTag("bell_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isTappedToday) {
                                        Icons.Rounded.Check
                                    } else {
                                        Icons.Outlined.Notifications
                                    },
                                    contentDescription = null,
                                    tint = ringAccent,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (isTappedToday) "DONE" else "CHECK IN",
                                    color = ringAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp
                                )
                            }
                        }
                    }
                }

                // Bottom Hero Row: Status pill + Sound Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.1f))
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("bell_status"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isTappedToday) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.bellGreen,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = if (isTappedToday) {
                                stringResource(R.string.bell_status_done)
                            } else {
                                stringResource(R.string.bell_status_pending)
                            },
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onToggleSound)
                            .testTag("toggle_sound_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) {
                                Icons.AutoMirrored.Outlined.VolumeUp
                            } else {
                                Icons.AutoMirrored.Outlined.VolumeOff
                            },
                            contentDescription = stringResource(R.string.cd_toggle_sound),
                            tint = if (soundEnabled) colors.bellGreen else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // 3-Column Stats Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatSummaryCard(
                label = stringResource(R.string.stat_current_streak),
                value = currentStreak.toString(),
                emoji = "\uD83D\uDD25",
                valueColor = colors.amber,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("stat_current_streak")
            )
            StatSummaryCard(
                label = stringResource(R.string.stat_best_streak),
                value = bestStreak.toString(),
                emoji = "\uD83C\uDFC6",
                valueColor = colors.textPrimary,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("stat_best_streak")
            )
            StatSummaryCard(
                label = stringResource(R.string.stat_total_days),
                value = totalDays.toString(),
                emoji = "\uD83D\uDCDA",
                valueColor = colors.emerald,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("stat_total_days")
            )
        }

        // Today's Study Goals Card
        TodayStudyGoalsCard(
            todayDateKey = todayDateKey,
            goals = dailyGoals,
            onOpenAddGoal = { showAddGoalDialog = true },
            onToggleGoal = onToggleDailyGoal,
            onDeleteGoal = onDeleteDailyGoal
        )

        // Last 7 Days Card (Interactive Tappable Consistency Boxes)
        EmeraldCard(contentPadding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.last_7_days_title),
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.daily_consistency_tap_hint),
                    color = colors.gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                last7Days.forEach { day ->
                    DayConsistencyColumn(
                        day = day,
                        onToggle = { onToggleCheckInDate(day.dateKey) }
                    )
                }
            }
        }

        // =================================================================
        // MOTIVATION VIDEOS CARD (Local Device Clips via Photo Picker)
        // =================================================================
        EmeraldCard(
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.testTag("motivation_videos_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.dangerSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VideoLibrary,
                            contentDescription = null,
                            tint = colors.danger,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.motivation_videos_title),
                            color = colors.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = stringResource(R.string.motivation_videos_subtitle),
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 2
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.dangerSoft)
                        .border(1.dp, colors.danger.copy(alpha = 0.25f), RoundedCornerShape(11.dp))
                        .clickable {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                        .defaultMinSize(minHeight = 38.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("motivation_add_video_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.motivation_add_video),
                        color = colors.danger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (motivationVideos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.insetBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = stringResource(R.string.motivation_empty_title),
                            color = colors.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.motivation_empty_subtitle),
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    motivationVideos.forEach { clip ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.deepInset)
                                .border(1.dp, colors.insetBorder, RoundedCornerShape(12.dp))
                                .clickable { playingVideo = clip }
                                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
                                .testTag("motivation_video_row_${clip.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colors.dangerSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = stringResource(R.string.motivation_play_video),
                                    tint = colors.danger,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = clip.title,
                                    color = colors.textPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.motivation_play_video),
                                    color = colors.danger,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            IconButton(
                                onClick = {
                                    runCatching { File(clip.localPath).delete() }
                                    val updated = motivationVideos.filterNot { it.id == clip.id }
                                    motivationVideos = updated
                                    saveMotivationVideos(context, currentUserId, updated)
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.motivation_delete_video),
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddGoalDialog) {
        AddDailyGoalDialog(
            onDismiss = { showAddGoalDialog = false },
            onConfirm = { title ->
                onAddDailyGoal(title)
                showAddGoalDialog = false
            }
        )
    }

    val activeVideo = playingVideo
    if (activeVideo != null) {
        MotivationVideoPlayerDialog(
            video = activeVideo,
            onDismiss = { playingVideo = null }
        )
    }
}

@Composable
private fun MotivationVideoPlayerDialog(
    video: LocalMotivationVideo,
    onDismiss: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    var playbackError by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = video.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = Color.White
                        )
                    }
                }

                if (playbackError) {
                    Text(
                        text = stringResource(R.string.motivation_video_error),
                        color = colors.amberBright,
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.Center
                    )
                } else {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoPath(video.localPath)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    start()
                                }
                                setOnErrorListener { _, _, _ ->
                                    playbackError = true
                                    true
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }
        }
    }
}

private const val PREFS_MOTIVATION_VIDEOS = "noorstudy_motivation_videos"

private fun loadMotivationVideos(context: Context, userId: String): List<LocalMotivationVideo> {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_MOTIVATION_VIDEOS, Context.MODE_PRIVATE)
    val raw = prefs.getString("videos_$userId", null) ?: return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val path = obj.optString("localPath", "")
            if (path.isBlank() || !File(path).exists()) return@mapNotNull null
            LocalMotivationVideo(
                id = obj.optString("id", UUID.randomUUID().toString()),
                title = obj.optString("title", "Study Clip"),
                localPath = path,
                addedAtMillis = obj.optLong("addedAtMillis", 0L)
            )
        }
    }.getOrDefault(emptyList())
}

private fun saveMotivationVideos(
    context: Context,
    userId: String,
    videos: List<LocalMotivationVideo>
) {
    val arr = JSONArray()
    videos.forEach { v ->
        arr.put(
            JSONObject().apply {
                put("id", v.id)
                put("title", v.title)
                put("localPath", v.localPath)
                put("addedAtMillis", v.addedAtMillis)
            }
        )
    }
    context.applicationContext
        .getSharedPreferences(PREFS_MOTIVATION_VIDEOS, Context.MODE_PRIVATE)
        .edit()
        .putString("videos_$userId", arr.toString())
        .apply()
}

private fun copyMotivationVideoToStorage(context: Context, uri: Uri): LocalMotivationVideo? {
    return runCatching {
        val dir = File(context.filesDir, "motivation_videos").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val displayName = context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }?.trim()?.takeIf { it.isNotEmpty() } ?: "Study Motivation Clip"
        val target = File(dir, "clip_${System.currentTimeMillis()}.mp4")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        LocalMotivationVideo(
            id = id,
            title = displayName,
            localPath = target.absolutePath,
            addedAtMillis = System.currentTimeMillis()
        )
    }.getOrNull()
}

@Composable
private fun TodayStudyGoalsCard(
    todayDateKey: String,
    goals: List<DailyStudyGoalDoc>,
    onOpenAddGoal: () -> Unit,
    onToggleGoal: (DailyStudyGoalDoc) -> Unit,
    onDeleteGoal: (String) -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val totalGoals = goals.size
    val completedGoals = remember(goals, todayDateKey) {
        goals.count { it.completedDateKey == todayDateKey }
    }
    val allDone = totalGoals > 0 && completedGoals == totalGoals
    val progress by animateFloatAsState(
        targetValue = if (totalGoals > 0) completedGoals.toFloat() / totalGoals.toFloat() else 0f,
        animationSpec = tween(300),
        label = "goals_progress"
    )

    EmeraldCard(
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("today_study_goals_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.goldBadgeFill)
                        .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Flag,
                        contentDescription = null,
                        tint = colors.gold,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.goals_card_title),
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            GoldButton(
                onClick = onOpenAddGoal,
                cornerRadius = 11.dp,
                minHeight = 38.dp,
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                modifier = Modifier.testTag("add_daily_goal_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.goals_add_button),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (goals.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.deepInset)
                    .border(1.dp, colors.insetBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .testTag("goals_empty_state")
            ) {
                Text(
                    text = stringResource(R.string.goals_empty_hint),
                    color = colors.textSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.deepInset)
                    .border(
                        width = 1.dp,
                        color = if (allDone) colors.emerald.copy(alpha = 0.55f) else colors.insetBorder,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = if (allDone) {
                        stringResource(R.string.goals_progress_completed, completedGoals, totalGoals)
                    } else {
                        stringResource(R.string.goals_progress_pending, completedGoals, totalGoals)
                    },
                    color = if (allDone) colors.emerald else colors.goldBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 16.sp,
                    modifier = Modifier.testTag("goals_progress_text")
                )
                Spacer(modifier = Modifier.height(7.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = if (allDone) colors.emerald else colors.gold,
                    trackColor = colors.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .testTag("goals_progress_bar")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                goals.forEach { goal ->
                    val isTickedToday = goal.completedDateKey == todayDateKey
                    DailyGoalRow(
                        goal = goal,
                        isTickedToday = isTickedToday,
                        onToggle = { onToggleGoal(goal) },
                        onDelete = { onDeleteGoal(goal.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyGoalRow(
    goal: DailyStudyGoalDoc,
    isTickedToday: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val checkBg by animateColorAsState(
        targetValue = if (isTickedToday) colors.emerald else colors.deepInset,
        animationSpec = tween(220),
        label = "goal_check_bg"
    )
    val checkBorder by animateColorAsState(
        targetValue = if (isTickedToday) colors.emerald else colors.gold,
        animationSpec = tween(220),
        label = "goal_check_border"
    )
    val scale by animateFloatAsState(
        targetValue = if (isTickedToday) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "goal_check_scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isTickedToday) colors.checkFill.copy(alpha = 0.55f) else colors.deepInset)
            .border(
                width = 1.dp,
                color = if (isTickedToday) colors.emerald.copy(alpha = 0.55f) else colors.insetBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onToggle)
            .padding(start = 6.dp, top = 4.dp, bottom = 4.dp, end = 4.dp)
            .testTag("daily_goal_row_${goal.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggle)
                .testTag("daily_goal_checkbox_${goal.id}"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .scale(scale)
                    .clip(RoundedCornerShape(7.dp))
                    .background(checkBg)
                    .border(1.8.dp, checkBorder, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (isTickedToday) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.cd_toggle_goal),
                        tint = colors.textOnGold,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Text(
            text = goal.title,
            color = if (isTickedToday) colors.textMuted else colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textDecoration = if (isTickedToday) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        )

        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .size(40.dp)
                .testTag("daily_goal_delete_${goal.id}")
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.cd_delete_goal),
                tint = colors.danger,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AddDailyGoalDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    var goalInput by remember { mutableStateOf("") }
    val suggestions = listOf("2 hrs Physics", "Revise Notes", "Solve 20 MCQs", "Chemistry Formulas")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.dialog_add_goal_title),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmeraldTextField(
                    value = goalInput,
                    onValueChange = { goalInput = it },
                    placeholder = stringResource(R.string.placeholder_goal_title),
                    modifier = Modifier.testTag("dialog_goal_title_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.goals_quick_suggestions),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggestions.forEach { idea ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.buttonSurface)
                                    .border(1.dp, colors.buttonBorder, RoundedCornerShape(50))
                                    .clickable { goalInput = idea }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = idea,
                                    color = colors.textBody,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (goalInput.isNotBlank()) {
                        onConfirm(goalInput)
                    }
                },
                enabled = goalInput.isNotBlank(),
                modifier = Modifier.testTag("dialog_goal_save_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save),
                    color = if (goalInput.isNotBlank()) colors.gold else colors.textMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = colors.textSecondary
                )
            }
        }
    )
}

@Composable
private fun StatSummaryCard(
    label: String,
    value: String,
    emoji: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    EmeraldCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                color = valueColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = emoji,
                fontSize = 19.sp
            )
        }
    }
}

@Composable
private fun DayConsistencyColumn(
    day: DayConsistencyItem,
    onToggle: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val boxShape = RoundedCornerShape(12.dp)
    val boxBg by animateColorAsState(
        targetValue = if (day.isCompleted) colors.checkFill else colors.deepInset,
        animationSpec = tween(220),
        label = "day_box_bg"
    )
    val boxBorder by animateColorAsState(
        targetValue = when {
            day.isCompleted -> colors.emerald
            day.isToday -> colors.gold
            else -> colors.insetBorder
        },
        animationSpec = tween(220),
        label = "day_box_border"
    )
    val toggleCd = stringResource(R.string.cd_toggle_day_checkin, day.dayShortName, day.dayOfMonth)

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { contentDescription = toggleCd }
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .testTag("consistency_day_${day.dateKey}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = day.dayShortName,
            color = if (day.isToday) colors.gold else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium
        )
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(boxShape)
                .background(boxBg)
                .border(if (day.isCompleted || day.isToday) 1.5.dp else 1.dp, boxBorder, boxShape),
            contentAlignment = Alignment.Center
        ) {
            if (day.isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.cd_checked_in),
                    tint = colors.emerald,
                    modifier = Modifier.size(19.dp)
                )
            } else {
                Text(
                    text = day.dayOfMonth,
                    color = if (day.isToday) colors.goldBright else colors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
