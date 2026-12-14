package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.screens.NotepadScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StudyBellScreen
import com.example.ui.screens.TimerScreen
import com.example.ui.theme.NoorStudyThemeTokens
import kotlinx.coroutines.flow.SharedFlow

@Composable
fun NoorStudyApp(
    uiState: NoorStudyUiState,
    messages: SharedFlow<Int>,
    onSelectTab: (NoorTab) -> Unit,
    onSaveCountdown: (name: String, dateIsoLocal: String) -> Unit,
    onRingStudyBell: () -> Unit,
    onSelectFilter: (String) -> Unit,
    onAddCategory: (String) -> Unit,
    onAddNote: (category: String, text: String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onSaveProfile: (name: String, goal: String) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleLightMode: (Boolean) -> Unit,
    onResetAllData: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(messages) {
        messages.collect { resId ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = context.getString(resId),
                duration = SnackbarDuration.Short
            )
        }
    }

    BackHandler(enabled = uiState.activeTab != NoorTab.TIMER) {
        onSelectTab(NoorTab.TIMER)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.bgPrimary,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            NoorStudyHeader(userBadge = uiState.headerUserBadge)
        },
        bottomBar = {
            NoorStudyBottomNav(
                activeTab = uiState.activeTab,
                onSelectTab = onSelectTab
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = colors.bgCard,
                    contentColor = colors.textPrimary,
                    actionColor = colors.accent
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                AnimatedContent(
                    targetState = uiState.activeTab,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(250)) +
                            slideInVertically(animationSpec = tween(250)) { 12 })
                            .togetherWith(fadeOut(animationSpec = tween(150)))
                    },
                    label = "tab_content"
                ) { tab ->
                    when (tab) {
                        NoorTab.TIMER -> TimerScreen(
                            eventName = uiState.eventName,
                            countdown = uiState.countdown,
                            onSaveCountdown = onSaveCountdown
                        )

                        NoorTab.BELL -> StudyBellScreen(
                            streak = uiState.streak,
                            isTappedToday = uiState.isTappedToday,
                            onRingStudyBell = onRingStudyBell
                        )

                        NoorTab.NOTES -> NotepadScreen(
                            categories = uiState.categories,
                            notes = uiState.notes,
                            activeFilter = uiState.activeFilter,
                            onSelectFilter = onSelectFilter,
                            onAddCategory = onAddCategory,
                            onAddNote = onAddNote,
                            onDeleteNote = onDeleteNote
                        )

                        NoorTab.PROFILE -> ProfileScreen(
                            userName = uiState.userName,
                            userGoal = uiState.userGoal,
                            soundEnabled = uiState.soundEnabled,
                            lightMode = uiState.lightMode,
                            onSaveProfile = onSaveProfile,
                            onToggleSound = onToggleSound,
                            onToggleLightMode = onToggleLightMode,
                            onResetAllData = onResetAllData
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun NoorStudyHeader(userBadge: String) {
    val colors = NoorStudyThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bgCard)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.app_name),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.accent,
                letterSpacing = 0.5.sp,
                modifier = Modifier.testTag("header_title")
            )
            Text(
                text = userBadge,
                fontSize = 13.5.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .testTag("header_user_badge")
            )
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border)
    }
}

@Composable
private fun NoorStudyBottomNav(
    activeTab: NoorTab,
    onSelectTab: (NoorTab) -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bgCard)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                emoji = "\u23F3",
                label = stringResource(R.string.nav_timer),
                active = activeTab == NoorTab.TIMER,
                onClick = { onSelectTab(NoorTab.TIMER) },
                testTag = "nav_timer"
            )
            BottomNavItem(
                emoji = "\uD83D\uDD14",
                label = stringResource(R.string.nav_bell),
                active = activeTab == NoorTab.BELL,
                onClick = { onSelectTab(NoorTab.BELL) },
                testTag = "nav_bell"
            )
            BottomNavItem(
                emoji = "\uD83D\uDCDD",
                label = stringResource(R.string.nav_notes),
                active = activeTab == NoorTab.NOTES,
                onClick = { onSelectTab(NoorTab.NOTES) },
                testTag = "nav_notes"
            )
            BottomNavItem(
                emoji = "\uD83D\uDC64",
                label = stringResource(R.string.nav_profile),
                active = activeTab == NoorTab.PROFILE,
                onClick = { onSelectTab(NoorTab.PROFILE) },
                testTag = "nav_profile"
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    emoji: String,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = NoorStudyThemeTokens.colors
    val contentColor = if (active) colors.accent else colors.textSecondary
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, color = colors.accent),
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = emoji,
            fontSize = 19.sp
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1
        )
    }
}
