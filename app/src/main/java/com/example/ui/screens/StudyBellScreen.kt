package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.EmeraldCard
import com.example.ui.components.HeroEmeraldCard
import com.example.ui.theme.NoorStudyThemeTokens

data class DayConsistencyItem(
    val dateKey: String,
    val dayShortName: String,
    val dayOfMonth: String,
    val isToday: Boolean,
    val isCompleted: Boolean
)

@Composable
fun StudyBellScreen(
    currentStreak: Int,
    bestStreak: Int,
    totalDays: Int,
    isTappedToday: Boolean,
    soundEnabled: Boolean,
    last7Days: List<DayConsistencyItem>,
    onRingStudyBell: () -> Unit,
    onToggleSound: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val ringAccent by animateColorAsState(
        targetValue = if (isTappedToday) colors.emerald else colors.gold,
        animationSpec = tween(300),
        label = "ringAccent"
    )
    val bellButtonCd = stringResource(R.string.cd_study_bell_button)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Check-in Card
        HeroEmeraldCard(contentPadding = PaddingValues(20.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Top-right Sound Toggle
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.buttonSurface)
                        .border(1.dp, colors.buttonBorder, RoundedCornerShape(12.dp))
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
                        tint = if (soundEnabled) colors.emerald else colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.bell_overline),
                        color = colors.gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(R.string.bell_title),
                        color = colors.textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = stringResource(R.string.bell_subtitle),
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(26.dp))

                    // Glowing Interactive Bell Circle
                    Box(
                        modifier = Modifier
                            .size(196.dp)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            ringAccent.copy(alpha = 0.28f),
                                            ringAccent.copy(alpha = 0.08f),
                                            Color.Transparent
                                        )
                                    ),
                                    radius = size.minDimension / 2f
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .size(164.dp)
                                .clip(CircleShape)
                                .background(colors.deepInset)
                                .border(4.dp, ringAccent, CircleShape)
                                .semantics { contentDescription = bellButtonCd }
                                .clickable(
                                    enabled = !isTappedToday,
                                    role = Role.Button,
                                    onClick = onRingStudyBell
                                )
                                .testTag("bell_button"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = null,
                                tint = colors.gold,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (isTappedToday) {
                                    stringResource(R.string.bell_ring_completed)
                                } else {
                                    stringResource(R.string.bell_ring_pending)
                                },
                                color = ringAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp,
                                lineHeight = 17.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    // Status Pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.cardSurface)
                            .border(1.dp, colors.heroBorder, RoundedCornerShape(50))
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag("bell_status"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isTappedToday) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.emerald,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = if (isTappedToday) {
                                stringResource(R.string.bell_status_done)
                            } else {
                                stringResource(R.string.bell_status_pending)
                            },
                            color = if (isTappedToday) colors.textPrimary else colors.goldBright,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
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
                valueColor = colors.gold,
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

        // Last 7 Days Card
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
                    text = stringResource(R.string.daily_consistency_label),
                    color = colors.textSecondary,
                    fontSize = 12.5.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                last7Days.forEach { day ->
                    DayConsistencyColumn(day = day)
                }
            }
        }
    }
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
private fun DayConsistencyColumn(day: DayConsistencyItem) {
    val colors = NoorStudyThemeTokens.colors
    val boxShape = RoundedCornerShape(12.dp)
    val boxBg = if (day.isCompleted) colors.checkFill else colors.deepInset
    val boxBorder = when {
        day.isCompleted -> colors.emerald
        day.isToday -> colors.gold.copy(alpha = 0.65f)
        else -> colors.insetBorder
    }

    Column(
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
                .size(40.dp)
                .clip(boxShape)
                .background(boxBg)
                .border(if (day.isCompleted) 1.5.dp else 1.dp, boxBorder, boxShape),
            contentAlignment = Alignment.Center
        ) {
            if (day.isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.cd_checked_in),
                    tint = colors.emerald,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    text = day.dayOfMonth,
                    color = if (day.isToday) colors.textPrimary else colors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
