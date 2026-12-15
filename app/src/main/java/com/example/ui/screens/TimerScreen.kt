package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.EmeraldCard
import com.example.ui.components.GoldButton
import com.example.ui.components.HeroEmeraldCard
import com.example.ui.components.formatTargetDateDisplay
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.NoorStudyThemeTokens

data class CountdownParts(
    val days: String = "00",
    val hours: String = "00",
    val mins: String = "00",
    val secs: String = "00",
    val isEnded: Boolean = false
) {
    val compactText: String
        get() = if (isEnded) "Ended" else "${days.trimStart('0').ifEmpty { "0" }}d ${hours}h ${mins}m ${secs}s"
}

data class CountdownEventUiItem(
    val id: String,
    val name: String,
    val targetDateIso: String,
    val formattedTarget: String,
    val countdown: CountdownParts
)

@Composable
fun TimerScreen(
    userName: String,
    eventName: String,
    eventDateIso: String,
    countdown: CountdownParts,
    otherEvents: List<CountdownEventUiItem>,
    onOpenAiChat: () -> Unit,
    onUpdateMainCountdown: (name: String, dateIsoLocal: String) -> Unit,
    onAddEvent: (name: String, dateIsoLocal: String) -> Unit,
    onDeleteEvent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    var showEditMainDialog by remember { mutableStateOf(false) }
    var showAddEventDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Very Top Row of Timer Page: Greeting + Top-Corner AI Chat Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            ) {
                Text(
                    text = stringResource(R.string.timer_ai_greeting, userName),
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.timer_ai_hint),
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(colors.gold, colors.goldBright)
                        )
                    )
                    .clickable(onClick = onOpenAiChat)
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("open_ai_chat_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = colors.textOnGold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.btn_ai_chat),
                    color = colors.textOnGold,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Main Live Countdown Hero Card
        HeroEmeraldCard(contentPadding = PaddingValues(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Live Countdown pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.goldBadgeFill)
                        .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(50))
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colors.gold)
                    )
                    Text(
                        text = stringResource(R.string.badge_live_countdown),
                        color = colors.goldBright,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Edit Timer button
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.buttonSurface)
                        .border(1.dp, colors.buttonBorder, RoundedCornerShape(14.dp))
                        .clickable { showEditMainDialog = true }
                        .defaultMinSize(minHeight = 40.dp)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                        .testTag("edit_timer_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        tint = colors.gold,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = stringResource(R.string.btn_edit_timer),
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = eventName,
                color = colors.textPrimary,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 38.sp,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.testTag("event_title")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.label_target_prefix, formatTargetDateDisplay(eventDateIso)),
                color = colors.textSecondary,
                fontSize = 14.5.sp,
                modifier = Modifier.testTag("event_target_date")
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroTimeBox(
                    value = countdown.days,
                    label = stringResource(R.string.label_days),
                    valueColor = colors.gold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_days")
                )
                HeroTimeBox(
                    value = countdown.hours,
                    label = stringResource(R.string.label_hours),
                    valueColor = colors.textPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_hours")
                )
                HeroTimeBox(
                    value = countdown.mins,
                    label = stringResource(R.string.label_mins),
                    valueColor = colors.textPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_mins")
                )
                HeroTimeBox(
                    value = countdown.secs,
                    label = stringResource(R.string.label_secs),
                    valueColor = colors.emerald,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_secs")
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Other Countdowns Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.section_other_countdowns),
                color = colors.textBody,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            GoldButton(
                onClick = { showAddEventDialog = true },
                cornerRadius = 50.dp,
                minHeight = 40.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                modifier = Modifier.testTag("add_event_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.btn_add_event),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (otherEvents.isEmpty()) {
            EmeraldCard(
                contentPadding = PaddingValues(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.empty_other_countdowns),
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                otherEvents.forEach { item ->
                    OtherCountdownRowCard(
                        item = item,
                        onDelete = { onDeleteEvent(item.id) }
                    )
                }
            }
        }
    }

    if (showEditMainDialog) {
        CountdownEventDialog(
            title = stringResource(R.string.dialog_edit_timer_title),
            initialName = eventName,
            initialDateIso = eventDateIso,
            onDismiss = { showEditMainDialog = false },
            onConfirm = { name, iso ->
                onUpdateMainCountdown(name, iso)
                if (iso.isNotBlank()) {
                    showEditMainDialog = false
                }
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
                if (name.isNotBlank() && iso.isNotBlank()) {
                    showAddEventDialog = false
                }
            }
        )
    }
}

@Composable
private fun HeroTimeBox(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val digitFontSize = if (value.length >= 3) 26.sp else 32.sp

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.deepInset)
            .border(1.dp, colors.insetBorder, RoundedCornerShape(18.dp))
            .padding(vertical = 20.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = value,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontSize = digitFontSize,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                fontFeatureSettings = "tnum",
                letterSpacing = (-0.5).sp
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun OtherCountdownRowCard(
    item: CountdownEventUiItem,
    onDelete: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    EmeraldCard(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 6.dp),
        modifier = Modifier.testTag("other_event_card_${item.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    color = colors.textPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.formattedTarget,
                    color = colors.textSecondary,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.deepInset)
                    .border(1.dp, colors.insetBorder, RoundedCornerShape(50))
                    .padding(horizontal = 13.dp, vertical = 7.dp)
            ) {
                Text(
                    text = item.countdown.compactText,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        color = colors.goldBright,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_event_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.cd_delete_event),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
