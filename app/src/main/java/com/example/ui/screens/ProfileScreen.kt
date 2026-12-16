package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.UserProfileDoc
import com.example.ui.components.EmeraldCard
import com.example.ui.components.EmeraldTextField
import com.example.ui.components.GoldButton
import com.example.ui.theme.NoorStudyThemeTokens
import java.util.Locale

@Composable
fun ProfileScreen(
    userName: String,
    userEmail: String?,
    studentClass: String,
    studentAge: String,
    targetExam: String,
    subjects: String,
    currentStreak: Int,
    isGuest: Boolean,
    soundEnabled: Boolean,
    hijriDayOffset: Int,
    pyqAutoTagEnabled: Boolean,
    pyqFocusRange: String,
    showStreakPublicly: Boolean,
    showClassPublicly: Boolean,
    notifyDoubtReplies: Boolean,
    notifyDailyStreak: Boolean,
    onSaveProfile: (
        name: String,
        studentClass: String,
        studentAge: String,
        targetExam: String,
        subjects: String
    ) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onChangeHijriDayOffset: (Int) -> Unit,
    onUpdatePreferences: (
        pyqAutoTagEnabled: Boolean,
        pyqFocusRange: String,
        showStreakPublicly: Boolean,
        showClassPublicly: Boolean,
        notifyDoubtReplies: Boolean,
        notifyDailyStreak: Boolean
    ) -> Unit,
    onSignInClick: () -> Unit,
    onSwitchToGuest: () -> Unit,
    onSignOut: () -> Unit,
    onResetAllData: () -> Unit,
    notesAndFilesCount: Int = 0,
    onOpenNotesAndFolders: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    var nameInput by remember { mutableStateOf(userName) }
    var classInput by remember { mutableStateOf(studentClass) }
    var ageInput by remember { mutableStateOf(studentAge) }
    var examInput by remember { mutableStateOf(targetExam) }
    var subjectsInput by remember { mutableStateOf(subjects) }
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(userName, studentClass, studentAge, targetExam, subjects) {
        nameInput = userName
        classInput = studentClass
        ageInput = studentAge
        examInput = targetExam
        subjectsInput = subjects
    }

    val initialChar = remember(userName) {
        userName.trim().firstOrNull()?.uppercase(Locale.US) ?: "S"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =================================================================
        // 1. ACCOUNT MODE & SWITCHER CARD (Guest <-> Google Account)
        // =================================================================
        EmeraldCard(contentPadding = PaddingValues(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(colors.gold, colors.amberBright)
                            )
                        )
                        .padding(2.5.dp)
                        .clip(CircleShape)
                        .background(colors.goldBadgeFill),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initialChar,
                        color = colors.goldBright,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userName,
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("profile_account_name")
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = userEmail,
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("profile_account_email")
                        )
                    } else if (studentClass.isNotBlank() || targetExam.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = listOf(studentClass, targetExam).filter { it.isNotBlank() }.joinToString(" • "),
                            color = colors.textSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.amberSurface)
                                .border(1.dp, colors.amberBorder, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "\uD83D\uDD25 ${currentStreak}d Streak",
                                color = colors.amber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (isGuest) colors.buttonSurface else colors.checkFill)
                                .border(
                                    1.dp,
                                    if (isGuest) colors.buttonBorder else colors.emerald.copy(alpha = 0.35f),
                                    RoundedCornerShape(50)
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isGuest) {
                                    stringResource(R.string.pill_guest_mode)
                                } else {
                                    stringResource(R.string.profile_google_mode_badge)
                                },
                                color = if (isGuest) colors.textSecondary else colors.emerald,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.deepInset)
                    .border(1.dp, colors.insetBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = if (isGuest) colors.gold else colors.emerald,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isGuest) {
                        stringResource(R.string.profile_guest_badge)
                    } else {
                        stringResource(R.string.profile_private_sync_badge)
                    },
                    color = colors.textBody,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isGuest) {
                GoldButton(
                    onClick = onSignInClick,
                    cornerRadius = 14.dp,
                    minHeight = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_sign_in_button")
                ) {
                    Text(
                        text = stringResource(R.string.btn_sign_in_google),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSwitchToGuest,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.buttonBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.buttonSurface,
                            contentColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 46.dp)
                            .testTag("switch_guest_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = null,
                            tint = colors.gold,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.btn_switch_to_guest),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.buttonBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.buttonSurface,
                            contentColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 46.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = colors.danger,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.btn_sign_out),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // =================================================================
        // 2. EDITABLE STUDENT PROFILE (Name, Class, Age, Target Exam, Subjects)
        // =================================================================
        EmeraldCard(contentPadding = PaddingValues(20.dp)) {
            SettingsSectionHeader(
                icon = Icons.Outlined.PersonOutline,
                title = stringResource(R.string.profile_student_section_title)
            )
            Spacer(modifier = Modifier.height(14.dp))

            ProfileFieldLabel(text = stringResource(R.string.profile_label_name))
            EmeraldTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = stringResource(R.string.placeholder_your_name),
                cornerRadius = 14.dp,
                modifier = Modifier.testTag("profile_name_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1.4f)) {
                    ProfileFieldLabel(text = stringResource(R.string.profile_label_class))
                    EmeraldTextField(
                        value = classInput,
                        onValueChange = { classInput = it },
                        placeholder = stringResource(R.string.placeholder_student_class),
                        cornerRadius = 14.dp,
                        modifier = Modifier.testTag("profile_class_input")
                    )
                }
                Column(modifier = Modifier.weight(0.75f)) {
                    ProfileFieldLabel(text = stringResource(R.string.profile_label_age))
                    EmeraldTextField(
                        value = ageInput,
                        onValueChange = { next ->
                            ageInput = next.filter { it.isDigit() }.take(3)
                        },
                        placeholder = stringResource(R.string.placeholder_student_age),
                        cornerRadius = 14.dp,
                        modifier = Modifier.testTag("profile_age_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            ProfileFieldLabel(text = stringResource(R.string.profile_label_target_exam))
            EmeraldTextField(
                value = examInput,
                onValueChange = { examInput = it },
                placeholder = stringResource(R.string.placeholder_target_exam),
                cornerRadius = 14.dp,
                modifier = Modifier.testTag("profile_exam_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            ProfileFieldLabel(text = stringResource(R.string.profile_label_subjects))
            EmeraldTextField(
                value = subjectsInput,
                onValueChange = { subjectsInput = it },
                placeholder = stringResource(R.string.placeholder_subjects),
                cornerRadius = 14.dp,
                modifier = Modifier.testTag("profile_subjects_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            GoldButton(
                onClick = {
                    onSaveProfile(
                        nameInput,
                        classInput,
                        ageInput,
                        examInput,
                        subjectsInput
                    )
                },
                cornerRadius = 14.dp,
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

        // Quick Access to Notes, PYQs & Study Folders
        EmeraldCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenNotesAndFolders)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("profile_open_notes_folders"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.checkFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        tint = colors.emerald,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.block_notes_folders_title),
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.block_notes_folders_subtitle),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.checkFill)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.block_notes_folders_badge, notesAndFilesCount),
                        color = colors.emerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // =================================================================
        // 3. ORGANIZED SETTINGS: STUDY PREFERENCES
        // =================================================================
        EmeraldCard(contentPadding = PaddingValues(20.dp)) {
            SettingsSectionHeader(
                icon = Icons.Outlined.Tune,
                title = stringResource(R.string.settings_section_study_prefs)
            )
            Spacer(modifier = Modifier.height(10.dp))

            SettingsSwitchRow(
                title = stringResource(R.string.setting_bell_sound),
                subtitle = stringResource(R.string.setting_bell_sound_desc),
                checked = soundEnabled,
                onCheckedChange = onSetSoundEnabled,
                rowTag = "setting_sound_row",
                switchTag = "setting_sound_switch"
            )

            HorizontalDivider(thickness = 1.dp, color = colors.barDivider)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.setting_hijri_offset_title),
                        color = colors.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.setting_hijri_offset_desc),
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(-1 to "-1d", 0 to "0", 1 to "+1d").forEach { (offsetVal, label) ->
                        val active = hijriDayOffset == offsetVal
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) colors.gold else colors.deepInset)
                                .border(
                                    1.dp,
                                    if (active) colors.gold else colors.insetBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable { onChangeHijriDayOffset(offsetVal) }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) colors.textOnGold else colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // =================================================================
        // 4. ORGANIZED SETTINGS: PYQs
        // =================================================================
        EmeraldCard(contentPadding = PaddingValues(20.dp)) {
            SettingsSectionHeader(
                icon = Icons.Outlined.Description,
                title = stringResource(R.string.settings_section_pyqs)
            )
            Spacer(modifier = Modifier.height(10.dp))

            SettingsSwitchRow(
                title = stringResource(R.string.setting_pyq_autotag),
                subtitle = stringResource(R.string.setting_pyq_autotag_desc),
                checked = pyqAutoTagEnabled,
                onCheckedChange = { enabled ->
                    onUpdatePreferences(
                        enabled,
                        pyqFocusRange,
                        showStreakPublicly,
                        showClassPublicly,
                        notifyDoubtReplies,
                        notifyDailyStreak
                    )
                },
                rowTag = "setting_pyq_autotag_row",
                switchTag = "setting_pyq_autotag_switch"
            )

            HorizontalDivider(thickness = 1.dp, color = colors.barDivider)
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.setting_pyq_range_title),
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UserProfileDoc.PYQ_RANGE_OPTIONS.forEach { rangeOption ->
                    val active = pyqFocusRange == rangeOption
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) colors.goldBadgeFill else colors.deepInset)
                            .border(
                                1.dp,
                                if (active) colors.goldBadgeBorder else colors.insetBorder,
                                RoundedCornerShape(50)
                            )
                            .clickable {
                                onUpdatePreferences(
                                    pyqAutoTagEnabled,
                                    rangeOption,
                                    showStreakPublicly,
                                    showClassPublicly,
                                    notifyDoubtReplies,
                                    notifyDailyStreak
                                )
                            }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = rangeOption,
                            color = if (active) colors.brandDeep else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // =================================================================
        // 5. ORGANIZED SETTINGS: PRIVACY
        // =================================================================
        EmeraldCard(contentPadding = PaddingValues(20.dp)) {
            SettingsSectionHeader(
                icon = Icons.Outlined.Shield,
                title = stringResource(R.string.settings_section_privacy)
            )
            Spacer(modifier = Modifier.height(10.dp))

            SettingsSwitchRow(
                title = stringResource(R.string.setting_privacy_streak),
                subtitle = stringResource(R.string.setting_privacy_streak_desc),
                checked = showStreakPublicly,
                onCheckedChange = { enabled ->
                    onUpdatePreferences(
                        pyqAutoTagEnabled,
                        pyqFocusRange,
                        enabled,
                        showClassPublicly,
                        notifyDoubtReplies,
                        notifyDailyStreak
                    )
                },
                rowTag = "setting_privacy_streak_row",
                switchTag = "setting_privacy_streak_switch"
            )

            HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

            SettingsSwitchRow(
                title = stringResource(R.string.setting_privacy_class),
                subtitle = stringResource(R.string.setting_privacy_class_desc),
                checked = showClassPublicly,
                onCheckedChange = { enabled ->
                    onUpdatePreferences(
                        pyqAutoTagEnabled,
                        pyqFocusRange,
                        showStreakPublicly,
                        enabled,
                        notifyDoubtReplies,
                        notifyDailyStreak
                    )
                },
                rowTag = "setting_privacy_class_row",
                switchTag = "setting_privacy_class_switch"
            )
        }

        // =================================================================
        // 6. ORGANIZED SETTINGS: NOTIFICATIONS & DATA RESET
        // =================================================================
        EmeraldCard(contentPadding = PaddingValues(20.dp)) {
            SettingsSectionHeader(
                icon = Icons.Outlined.Notifications,
                title = stringResource(R.string.settings_section_notifications)
            )
            Spacer(modifier = Modifier.height(10.dp))

            SettingsSwitchRow(
                title = stringResource(R.string.setting_notify_replies),
                subtitle = stringResource(R.string.setting_notify_replies_desc),
                checked = notifyDoubtReplies,
                onCheckedChange = { enabled ->
                    onUpdatePreferences(
                        pyqAutoTagEnabled,
                        pyqFocusRange,
                        showStreakPublicly,
                        showClassPublicly,
                        enabled,
                        notifyDailyStreak
                    )
                },
                rowTag = "setting_notify_replies_row",
                switchTag = "setting_notify_replies_switch"
            )

            HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

            SettingsSwitchRow(
                title = stringResource(R.string.setting_notify_streak),
                subtitle = stringResource(R.string.setting_notify_streak_desc),
                checked = notifyDailyStreak,
                onCheckedChange = { enabled ->
                    onUpdatePreferences(
                        pyqAutoTagEnabled,
                        pyqFocusRange,
                        showStreakPublicly,
                        showClassPublicly,
                        notifyDoubtReplies,
                        enabled
                    )
                },
                rowTag = "setting_notify_streak_row",
                switchTag = "setting_notify_streak_switch"
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { showResetConfirm = true },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.danger.copy(alpha = 0.10f),
                    contentColor = colors.danger
                ),
                border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("reset_app_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_reset_all_data),
                    fontSize = 14.5.sp,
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

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String
) {
    val colors = NoorStudyThemeTokens.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.goldBadgeFill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.gold,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ProfileFieldLabel(text: String) {
    val colors = NoorStudyThemeTokens.colors
    Text(
        text = text,
        color = colors.textBody,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 5.dp, start = 2.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    rowTag: String,
    switchTag: String
) {
    val colors = NoorStudyThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp)
            .testTag(rowTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.textOnGold,
                checkedTrackColor = colors.gold,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.deepInset,
                uncheckedBorderColor = colors.insetBorder
            ),
            modifier = Modifier.testTag(switchTag)
        )
    }
}
