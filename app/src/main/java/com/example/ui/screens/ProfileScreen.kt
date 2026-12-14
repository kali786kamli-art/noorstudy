package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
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
import com.example.ui.components.NoorButton
import com.example.ui.components.NoorCard
import com.example.ui.components.NoorCardTitle
import com.example.ui.components.NoorTextField
import com.example.ui.theme.NoorStudyThemeTokens

@Composable
fun ProfileScreen(
    userName: String,
    userGoal: String,
    soundEnabled: Boolean,
    lightMode: Boolean,
    onSaveProfile: (name: String, goal: String) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleLightMode: (Boolean) -> Unit,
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
        NoorCard {
            NoorCardTitle(text = stringResource(R.string.edit_profile_title))
            Spacer(modifier = Modifier.height(12.dp))
            NoorTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = stringResource(R.string.placeholder_your_name),
                modifier = Modifier.testTag("profile_name_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            NoorTextField(
                value = goalInput,
                onValueChange = { goalInput = it },
                placeholder = stringResource(R.string.placeholder_study_goal),
                modifier = Modifier.testTag("profile_goal_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            NoorButton(
                onClick = { onSaveProfile(nameInput, goalInput) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_profile_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save_profile),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // App Settings Card
        NoorCard {
            NoorCardTitle(text = stringResource(R.string.app_settings_title))
            Spacer(modifier = Modifier.height(4.dp))

            SettingCheckboxRow(
                label = stringResource(R.string.setting_bell_sound),
                checked = soundEnabled,
                onCheckedChange = onToggleSound,
                testTag = "setting_sound_checkbox"
            )

            HorizontalDivider(thickness = 1.dp, color = colors.border)

            SettingCheckboxRow(
                label = stringResource(R.string.setting_light_mode),
                checked = lightMode,
                onCheckedChange = onToggleLightMode,
                testTag = "setting_theme_checkbox"
            )

            Spacer(modifier = Modifier.height(16.dp))

            NoorButton(
                onClick = { showResetConfirm = true },
                containerColor = colors.danger,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_app_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_reset_all_data),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = colors.bgCard,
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

@Composable
private fun SettingCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val colors = NoorStudyThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .testTag("${testTag}_row"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            color = colors.textPrimary
        )
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = colors.accent,
                uncheckedColor = colors.border,
                checkmarkColor = colors.onAccent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
