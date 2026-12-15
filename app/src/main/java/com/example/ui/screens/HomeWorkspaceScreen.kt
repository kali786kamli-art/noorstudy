package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.CountdownEventDialog
import com.example.ui.components.formatTargetDateDisplay
import com.example.ui.theme.NoorStudyThemeTokens
import com.example.util.HijriCalendar

private val TodoVioletBg = Color(0xFFEDE9FE)
private val TodoVioletTint = Color(0xFF6D28D9)
private val FolderRoseBg = Color(0xFFFCE7F3)
private val FolderRoseTint = Color(0xFFBE185D)

@Composable
fun HomeWorkspaceScreen(
    todayDateText: String,
    todayDateKey: String,
    hijriDayOffset: Int,
    todoTasksCount: Int,
    notesCount: Int,
    studyFilesCount: Int,
    completedGoalsCount: Int,
    totalGoalsCount: Int,
    currentStreak: Int,
    isCheckedInToday: Boolean,
    eventName: String,
    eventDateIso: String,
    countdown: CountdownParts,
    otherEvents: List<CountdownEventUiItem>,
    onOpenAiHelper: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenGoalStreak: () -> Unit,
    onOpenStudyFolders: () -> Unit,
    onQuickCheckIn: () -> Unit,
    onUpdateMainCountdown: (name: String, dateIsoLocal: String) -> Unit,
    onAddEvent: (name: String, dateIsoLocal: String) -> Unit,
    onDeleteEvent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    var showEditPrimaryDialog by remember { mutableStateOf(false) }
    var showAddEventDialog by remember { mutableStateOf(false) }

    val hijriToday = remember(todayDateKey, hijriDayOffset) {
        HijriCalendar.fromDateKey(todayDateKey, hijriDayOffset)
    }
    val hijriPillText = remember(hijriToday) {
        hijriToday?.let { "${it.day} ${it.monthName} ${it.year} AH" }.orEmpty()
    }

    val goalRatioText = if (totalGoalsCount > 0) {
        "$completedGoalsCount/$totalGoalsCount"
    } else {
        if (isCheckedInToday) "1/1" else "0/1"
    }
    val goalProgress = when {
        totalGoalsCount > 0 -> (completedGoalsCount.toFloat() / totalGoalsCount.toFloat()).coerceIn(0f, 1f)
        isCheckedInToday -> 1f
        else -> 0f
    }

    val pulseTransition = rememberInfiniteTransition(label = "live_countdown_dot")
    val liveDotAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // =================================================================
        // TOP HALF: 5-Block Study Hub Grid (2x2 + Full-Width Study Folders)
        // =================================================================
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.home_study_blocks_label),
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = todayDateText,
                        color = colors.textBody,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    if (hijriPillText.isNotEmpty()) {
                        Text(
                            text = hijriPillText,
                            color = colors.emerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            // Row 1: AI Mentor + To-Do List (Horizontal Gregorian & Hijri Strip)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StudyTileBlock(
                    icon = Icons.Outlined.AutoAwesome,
                    iconBg = colors.goldBadgeFill,
                    iconTint = colors.gold,
                    badgeText = stringResource(R.string.block_ai_badge),
                    badgeBg = colors.goldBadgeFill,
                    badgeTint = colors.goldBright,
                    title = stringResource(R.string.block_ai_title),
                    subtitle = stringResource(R.string.block_ai_subtitle),
                    onClick = onOpenAiHelper,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("home_block_ai")
                )
                StudyTileBlock(
                    icon = Icons.Outlined.CheckBox,
                    iconBg = TodoVioletBg,
                    iconTint = TodoVioletTint,
                    badgeText = stringResource(R.string.block_todo_badge, todoTasksCount),
                    badgeBg = TodoVioletBg,
                    badgeTint = TodoVioletTint,
                    title = stringResource(R.string.block_todo_title),
                    subtitle = stringResource(R.string.block_todo_subtitle),
                    onClick = onOpenCalendar,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("home_block_calendar")
                )
            }

            // Row 2: Notes & PYQs + Goal & Streak Combined Tile
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StudyTileBlock(
                    icon = Icons.Outlined.Description,
                    iconBg = colors.checkFill,
                    iconTint = colors.emerald,
                    badgeText = stringResource(R.string.block_notes_badge, notesCount),
                    badgeBg = colors.checkFill,
                    badgeTint = colors.emerald,
                    title = stringResource(R.string.block_notes_title),
                    subtitle = stringResource(R.string.block_notes_subtitle),
                    onClick = onOpenNotes,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("home_block_notes")
                )

                GoalStreakTileBlock(
                    ratioText = goalRatioText,
                    streakDays = currentStreak,
                    progress = goalProgress,
                    isCheckedInToday = isCheckedInToday,
                    onOpenGoalStreak = onOpenGoalStreak,
                    onQuickCheckIn = onQuickCheckIn,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("home_block_goal_streak")
                )
            }

            // Row 3: Full-Width 5th Block — Study Folders (PDFs, Images, Docs & Links)
            StudyFoldersWideBlock(
                filesCount = studyFilesCount,
                onClick = onOpenStudyFolders,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_block_study_folders")
            )
        }

        // Hairline Divider separating Top Study Blocks from Open Unboxed Countdown Canvas
        HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

        // =================================================================
        // BOTTOM HALF: Strictly Unboxed / Borderless Open Page Canvas
        // =================================================================
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Primary Live Countdown Directly on Open Canvas
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .alpha(liveDotAlpha)
                                    .clip(CircleShape)
                                    .background(colors.emerald)
                            )
                            Text(
                                text = stringResource(R.string.home_live_countdown_label),
                                color = colors.emerald,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = eventName,
                            color = colors.textPrimary,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("home_primary_countdown_title")
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (countdown.isEnded) {
                                stringResource(R.string.countdown_ended)
                            } else {
                                formatTargetDateDisplay(eventDateIso)
                            },
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }

                    Text(
                        text = stringResource(R.string.home_edit_timer),
                        color = colors.gold,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showEditPrimaryDialog = true }
                            .defaultMinSize(minHeight = 40.dp)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("home_edit_timer_button")
                    )
                }

                // Bare High-Contrast DAYS / HOURS / MINS / SECS Units with Clean Bottom Border
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OpenCountdownUnit(
                        value = countdown.days,
                        label = stringResource(R.string.label_days),
                        valueColor = colors.textPrimary,
                        underlineColor = colors.barDivider,
                        modifier = Modifier.weight(1f)
                    )
                    OpenCountdownUnit(
                        value = countdown.hours,
                        label = stringResource(R.string.label_hours),
                        valueColor = colors.textPrimary,
                        underlineColor = colors.barDivider,
                        modifier = Modifier.weight(1f)
                    )
                    OpenCountdownUnit(
                        value = countdown.mins,
                        label = stringResource(R.string.label_mins),
                        valueColor = colors.textPrimary,
                        underlineColor = colors.barDivider,
                        modifier = Modifier.weight(1f)
                    )
                    OpenCountdownUnit(
                        value = countdown.secs,
                        label = stringResource(R.string.label_secs),
                        valueColor = colors.gold,
                        underlineColor = colors.gold.copy(alpha = 0.5f),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

            // Other Countdowns Directly on Open Canvas + Inline "+ Add Event"
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_other_countdowns_label),
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp
                    )
                    Text(
                        text = stringResource(R.string.home_add_event_inline),
                        color = colors.gold,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showAddEventDialog = true }
                            .defaultMinSize(minHeight = 40.dp)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("home_add_event_button")
                    )
                }

                if (otherEvents.isEmpty()) {
                    Text(
                        text = stringResource(R.string.empty_other_countdowns),
                        color = colors.textMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    otherEvents.forEachIndexed { index, item ->
                        OpenCountdownRow(
                            item = item,
                            onDelete = { onDeleteEvent(item.id) }
                        )
                        if (index < otherEvents.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = colors.barDivider)
                        }
                    }
                }
            }
        }
    }

    if (showEditPrimaryDialog) {
        CountdownEventDialog(
            title = stringResource(R.string.dialog_edit_timer_title),
            initialName = eventName,
            initialDateIso = eventDateIso,
            onDismiss = { showEditPrimaryDialog = false },
            onConfirm = { name, iso ->
                onUpdateMainCountdown(name, iso)
                showEditPrimaryDialog = false
            }
        )
    }

    if (showAddEventDialog) {
        CountdownEventDialog(
            title = stringResource(R.string.dialog_add_event_title),
            initialName = "",
            initialDateIso = "",
            onDismiss = { showAddEventDialog = false },
            onConfirm = { name, iso ->
                onAddEvent(name, iso)
                showAddEventDialog = false
            }
        )
    }
}

@Composable
private fun StudyTileBlock(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    badgeText: String,
    badgeBg: Color,
    badgeTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = badgeTint,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 15.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StudyFoldersWideBlock(
    filesCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(FolderRoseBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = stringResource(R.string.block_folders_title),
                    tint = FolderRoseTint,
                    modifier = Modifier.size(23.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.block_folders_title),
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.block_folders_subtitle),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(FolderRoseBg)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.block_folders_badge, filesCount),
                    color = FolderRoseTint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun GoalStreakTileBlock(
    ratioText: String,
    streakDays: Int,
    progress: Float,
    isCheckedInToday: Boolean,
    onOpenGoalStreak: () -> Unit,
    onQuickCheckIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Surface(
        onClick = onOpenGoalStreak,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(colors.amberSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TrackChanges,
                        contentDescription = stringResource(R.string.block_goal_streak_title),
                        tint = colors.amber,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.amberSurface)
                        .border(1.dp, colors.amberBorder, RoundedCornerShape(50))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(text = "\uD83D\uDD25", fontSize = 10.sp)
                    Text(
                        text = "${streakDays}d",
                        color = colors.amber,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.block_goal_streak_title),
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = ratioText,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                LinearProgressIndicator(
                    progress = { progress },
                    color = colors.emerald,
                    trackColor = colors.buttonSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isCheckedInToday) colors.checkFill else colors.goldBadgeFill)
                        .clickable(onClick = onQuickCheckIn)
                        .padding(vertical = 6.dp)
                        .testTag("home_quick_checkin_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isCheckedInToday) {
                            stringResource(R.string.block_checked_in_done)
                        } else {
                            stringResource(R.string.block_quick_checkin)
                        },
                        color = if (isCheckedInToday) colors.emerald else colors.brandDeep,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun OpenCountdownUnit(
    value: String,
    label: String,
    valueColor: Color,
    underlineColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Column(modifier = modifier) {
        Text(
            text = value,
            color = valueColor,
            fontSize = 33.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.8).sp,
            maxLines = 1
        )
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(thickness = 2.dp, color = underlineColor)
    }
}

@Composable
private fun OpenCountdownRow(
    item: CountdownEventUiItem,
    onDelete: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formatTargetDateDisplay(item.targetDateIso),
                color = colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (item.countdown.isEnded) colors.buttonSurface else colors.goldBadgeFill)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (item.countdown.isEnded) {
                        stringResource(R.string.event_ended_badge)
                    } else {
                        item.countdown.compactText
                    },
                    color = if (item.countdown.isEnded) colors.textMuted else colors.goldBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("home_delete_event_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_event),
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
