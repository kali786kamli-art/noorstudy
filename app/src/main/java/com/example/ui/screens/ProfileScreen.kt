package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.EmeraldCard
import com.example.ui.components.EmeraldTextField
import com.example.ui.components.GoldButton
import com.example.ui.theme.NoorStudyThemeTokens

@Composable
fun ProfileScreen(
    userName: String,
    userGoal: String,
    soundEnabled: Boolean,
    onSaveProfile: (name: String, goal: String) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onResetAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    var nameInput by remember { mutableStateOf(userName) }
    var goalInput by remember { mutableStateOf(userGoal) }
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(userName, userGoal) {
        nameInput = userName
        goalInput = userGoal
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Edit Profile Card
        EmeraldCard(contentPadding = PaddingValues(20.dp)) {
            Text(
                text = stringResource(R.string.profile_title),
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(14.dp))
            EmeraldTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = stringResource(R.string.placeholder_your_name),
                modifier = Modifier.testTag("profile_name_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            EmeraldTextField(
                value = goalInput,
                onValueChange = { goalInput = it },
                placeholder = stringResource(R.string.placeholder_study_goal),
                modifier = Modifier.testTag("profile_goal_input")
            )
            Spacer(modifier = Modifier.height(14.dp))
            GoldButton(
                onClick = { onSaveProfile(nameInput, goalInput) },
                cornerRadius = 12.dp,
                minHeight = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_profile_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save_profile),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // App Settings Card
        EmeraldCard(contentPadding = PaddingValues(20.dp)) {
            Text(
                text = stringResource(R.string.app_settings_title),
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clickable { onSetSoundEnabled(!soundEnabled) }
                    .testTag("setting_sound_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.setting_bell_sound),
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Switch(
                    checked = soundEnabled,
                    onCheckedChange = onSetSoundEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.textOnGold,
                        checkedTrackColor = colors.gold,
                        uncheckedThumbColor = colors.textSecondary,
                        uncheckedTrackColor = colors.deepInset,
                        uncheckedBorderColor = colors.insetBorder
                    ),
                    modifier = Modifier.testTag("setting_sound_switch")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = { showResetConfirm = true },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.danger,
                    contentColor = colors.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("reset_app_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_reset_all_data),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = colors.cardSurface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(
                    text = stringResource(R.string.dialog_reset_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_reset_confirm),
                    fontSize = 14.sp,
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetAllData()
                    },
                    modifier = Modifier.testTag("confirm_reset_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_reset),
                        color = colors.danger,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.textSecondary
                    )
                }
            }
        )
    }
}
