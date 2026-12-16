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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.CountdownEventDialog
import com.example.ui.components.formatTargetDateDisplay
import com.example.ui.theme.NoorStudyThemeTokens
import com.example.util.HijriCalendar

@Composable
fun HomeWorkspaceScreen(
    todayDateText: String,
    todayDateKey: String,
    hijriDayOffset: Int,
    todoTasksCount: Int,
    notesCount: Int,
    studyFoldersCount: Int,
    studyFilesCount: Int,
    completedGoalsCount: Int,
    totalGoalsCount: Int,
    isCheckedInToday: Boolean,
    eventName: String,
    eventDateIso: String,
    countdown: CountdownParts,
    otherEvents: List<CountdownEventUiItem>,
    onOpenDualCalendar: () -> Unit,
    onOpenAiHelper: () -> Unit,
    onOpenTodoList: () -> Unit,
    onOpenNotesAndFolders: () -> Unit,
    onOpenGoalStreak: () -> Unit,
    onQuickCompleteNextGoal: () -> Unit,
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

    val goalDoneBadge = if (totalGoalsCount > 0) {
        stringResource(R.string.block_goal_done_badge, completedGoalsCount, totalGoalsCount)
    } else {
        stringResource(R.string.block_goal_done_badge, if (isCheckedInToday) 1 else 0, 1)
    }
    val allGoalsDone = if (totalGoalsCount > 0) {
        completedGoalsCount >= totalGoalsCount && isCheckedInToday
    } else {
        isCheckedInToday
    }

    val combinedNotesAndFilesCount = notesCount + studyFilesCount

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
        // TOP HALF: 5 Horizontal Full-Width Study Compartments
        // =================================================================
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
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

            // 1. Dual Calendar (Hijri + Normal Side-by-Side)
            HorizontalCompartmentRow(
                icon = Icons.Outlined.CalendarMonth,
                iconBg = colors.skySoft,
                iconTint = colors.sky,
                title = stringResource(R.string.block_dual_cal_title),
                subtitle = stringResource(R.string.block_dual_cal_subtitle),
                badgeText = stringResource(R.string.block_dual_cal_badge),
                badgeBg = colors.skySoft,
                badgeTint = colors.sky,
                onClick = onOpenDualCalendar,
                modifier = Modifier.testTag("home_block_dual_calendar")
            )

            // 2. AI Mentor
            HorizontalCompartmentRow(
                icon = Icons.Outlined.AutoAwesome,
                iconBg = colors.goldBadgeFill,
                iconTint = colors.gold,
                title = stringResource(R.string.block_ai_title),
                subtitle = stringResource(R.string.block_ai_subtitle),
                badgeText = stringResource(R.string.block_ai_badge),
                badgeBg = colors.goldBadgeFill,
                badgeTint = colors.gold,
                onClick = onOpenAiHelper,
                modifier = Modifier.testTag("home_block_ai")
            )

            // 3. To-Do List
            HorizontalCompartmentRow(
                icon = Icons.Outlined.CheckBox,
                iconBg = colors.purpleSoft,
                iconTint = colors.purple,
                title = stringResource(R.string.block_todo_title),
                subtitle = stringResource(R.string.block_todo_subtitle),
                badgeText = stringResource(R.string.block_todo_badge, todoTasksCount),
                badgeBg = colors.purpleSoft,
                badgeTint = colors.purple,
                onClick = onOpenTodoList,
                modifier = Modifier.testTag("home_block_calendar")
            )

            // 4. Notes & Study Folders
            HorizontalCompartmentRow(
                icon = Icons.Outlined.FolderOpen,
                iconBg = colors.checkFill,
                iconTint = colors.emerald,
                title = stringResource(R.string.block_notes_folders_title),
                subtitle = stringResource(R.string.block_notes_folders_subtitle),
                badgeText = if (combinedNotesAndFilesCount > 0) {
                    stringResource(R.string.block_notes_folders_badge, combinedNotesAndFilesCount)
                } else {
                    stringResource(R.string.block_folders_count_badge, studyFoldersCount)
                },
                badgeBg = colors.checkFill,
                badgeTint = colors.emerald,
                onClick = onOpenNotesAndFolders,
                modifier = Modifier.testTag("home_block_notes")
            )

            // 5. Goal & Streak (with quick inline +1 goal action)
            HorizontalCompartmentRow(
                icon = Icons.Outlined.TrackChanges,
                iconBg = colors.amberSurface,
                iconTint = colors.amber,
                title = stringResource(R.string.block_goal_streak_title),
                subtitle = stringResource(R.string.block_goal_streak_subtitle),
                badgeText = goalDoneBadge,
                badgeBg = colors.amberSurface,
                badgeTint = colors.amber,
                actionLabel = if (allGoalsDone) {
                    stringResource(R.string.block_checked_in_done)
                } else {
                    stringResource(R.string.block_quick_check_short)
                },
                actionBg = if (allGoalsDone) colors.checkFill else colors.goldBadgeFill,
                actionTint = if (allGoalsDone) colors.emerald else colors.gold,
                onActionClick = onQuickCompleteNextGoal,
                onClick = onOpenGoalStreak,
                modifier = Modifier.testTag("home_block_goal_streak")
            )
        }

        // Hairline Divider separating Compartments from Unboxed Countdown Canvas
        HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

        // =================================================================
        // BOTTOM HALF: Strictly Unboxed / Borderless Open Countdown Area
        // =================================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.buttonSurface)
                                .border(1.dp, colors.buttonBorder, RoundedCornerShape(10.dp))
                                .clickable { showEditPrimaryDialog = true }
                                .defaultMinSize(minHeight = 36.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("home_edit_timer_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.home_edit_timer),
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.gold)
                                .clickable { showAddEventDialog = true }
                                .defaultMinSize(minHeight = 36.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("home_add_event_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.home_add_event_inline),
                                color = colors.textOnGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = eventName,
                        color = colors.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("home_primary_countdown_title")
                    )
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

                // 4-column DAYS / HOURS / MINS / SECS directly on open canvas
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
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
                        underlineColor = colors.gold.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Other Countdowns Directly on Open Canvas
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.home_other_countdowns_label),
                    color = colors.textMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )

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
private fun HorizontalCompartmentRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String,
    badgeBg: Color,
    badgeTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionBg: Color = Color.Transparent,
    actionTint: Color = Color.Transparent,
    onActionClick: (() -> Unit)? = null
) {
    val colors = NoorStudyThemeTokens.colors
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 70.dp),
        shape = RoundedCornerShape(18.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeBg)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = badgeTint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                if (actionLabel != null && onActionClick != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(actionBg)
                            .clickable(onClick = onActionClick)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                            .testTag("home_quick_checkin_button")
                    ) {
                        Text(
                            text = actionLabel,
                            color = actionTint,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(18.dp)
            )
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
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = valueColor,
            fontSize = 29.sp,
            fontWeight = FontWeight.Black,
            style = TextStyle(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(8.dp))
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
                    color = if (item.countdown.isEnded) colors.textMuted else colors.gold,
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
