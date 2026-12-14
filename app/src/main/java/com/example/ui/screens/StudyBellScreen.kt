package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.NoorButton
import com.example.ui.components.NoorCard
import com.example.ui.components.NoorCardTitle
import com.example.ui.theme.NoorStudyThemeTokens

@Composable
fun StudyBellScreen(
    streak: Int,
    isTappedToday: Boolean,
    onRingStudyBell: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors

    NoorCard(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NoorCardTitle(text = stringResource(R.string.daily_study_streak_title))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.daily_study_streak_subtitle),
            fontSize = 13.5.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Streak Circle (140dp diameter, 4dp accent border, bgInput fill)
        Column(
            modifier = Modifier
                .size(140.dp)
                .clip(CircleShape)
                .background(colors.bgInput)
                .border(4.dp, colors.accent, CircleShape),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = streak.toString(),
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.accent,
                lineHeight = 40.sp,
                modifier = Modifier.testTag("streak_count")
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.label_day_streak),
                fontSize = 13.5.sp,
                color = colors.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        NoorButton(
            onClick = onRingStudyBell,
            enabled = !isTappedToday,
            containerColor = colors.success,
            cornerRadius = 14.dp,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bell_button")
        ) {
            Text(text = "\uD83D\uDD14", fontSize = 18.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isTappedToday) {
                    stringResource(R.string.btn_marked_done_today)
                } else {
                    stringResource(R.string.btn_tap_study_bell)
                },
                fontSize = 17.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (isTappedToday) {
                stringResource(R.string.bell_status_done)
            } else {
                stringResource(R.string.bell_status_pending)
            },
            fontSize = 13.5.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("bell_status")
        )
    }
}
