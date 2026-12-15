package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DailyStudyGoalDoc
import com.example.data.NoteCategoryDoc
import com.example.data.TodoTaskDoc
import com.example.ui.screens.AiChatDialog
import com.example.ui.screens.NotepadScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StudyBellScreen
import com.example.ui.screens.TimerScreen
import com.example.ui.theme.NoorStudyThemeTokens
import kotlinx.coroutines.flow.SharedFlow
import java.util.Locale

@Composable
fun NoorStudyApp(
    uiState: NoorStudyUiState,
    aiChatState: AiChatUiState,
    messages: SharedFlow<Int>,
    onSelectTab: (NoorTab) -> Unit,
    onUpdateMainCountdown: (name: String, dateIsoLocal: String) -> Unit,
    onAddCountdownEvent: (name: String, dateIsoLocal: String) -> Unit,
    onDeleteCountdownEvent: (String) -> Unit,
    onRingStudyBell: () -> Unit,
    onToggleSound: () -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSaveProfile: (name: String, goal: String) -> Unit,
    onSignInClick: () -> Unit,
    onSignOut: () -> Unit,
    onResetAllData: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (String) -> Unit,
    onAddCategory: (String) -> Unit,
    onDeleteCategory: (NoteCategoryDoc) -> Unit,
    onSaveNote: (existingId: String?, category: String, title: String, text: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onChangeHijriDayOffset: (Int) -> Unit,
    onSaveTodoTask: (
        existingId: String?,
        dateKey: String,
        title: String,
        category: String,
        priority: String,
        reminderTime: String,
        completed: Boolean
    ) -> Unit,
    onToggleTodoTaskCompleted: (TodoTaskDoc) -> Unit,
    onDeleteTodoTask: (String) -> Unit,
    onAddDailyStudyGoal: (String) -> Unit,
    onToggleDailyStudyGoal: (DailyStudyGoalDoc) -> Unit,
    onDeleteDailyStudyGoal: (String) -> Unit,
    onSendAiMessage: (String) -> Unit,
    onGenerateAiImage: (String) -> Unit,
    onNewAiChat: () -> Unit,
    onSelectAiSession: (String) -> Unit,
    onDeleteAiSession: (String) -> Unit,
    onDeleteAllAiChats: () -> Unit,
    onDeleteAiMessage: (String) -> Unit,
    onDismissSyncError: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showAiChat by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(messages) {
        messages.collect { resId ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = context.getString(resId),
                duration = SnackbarDuration.Short
            )
        }
    }

    BackHandler(enabled = showAiChat || uiState.activeTab != NoorTab.TIMER) {
        if (showAiChat) {
            showAiChat = false
        } else {
            onSelectTab(NoorTab.TIMER)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.canvasTop, colors.canvasBottom)
                )
            ),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            NoorStudyHeader(
                dateText = uiState.headerDateText,
                userName = uiState.userName,
                currentStreak = uiState.streakStats.currentStreak,
                isProfileActive = uiState.activeTab == NoorTab.PROFILE,
                onClickStreakBadge = { onSelectTab(NoorTab.BELL) },
                onClickProfile = { onSelectTab(NoorTab.PROFILE) }
            )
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
                    containerColor = colors.cardSurface,
                    contentColor = colors.textPrimary,
                    actionColor = colors.gold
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
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                if (!uiState.syncError.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.danger.copy(alpha = 0.14f))
                            .border(1.dp, colors.danger.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 6.dp)
                            .testTag("sync_error_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.msg_firestore_sync_error, uiState.syncError),
                            color = colors.danger,
                            fontSize = 12.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissSyncError,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = colors.danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = uiState.activeTab,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(220)) +
                            slideInVertically(animationSpec = tween(220)) { 10 })
                            .togetherWith(fadeOut(animationSpec = tween(140)))
                    },
                    label = "tab_content"
                ) { tab ->
                    when (tab) {
                        NoorTab.TIMER -> TimerScreen(
                            userName = uiState.userName,
                            eventName = uiState.eventName,
                            eventDateIso = uiState.eventDateIso,
                            countdown = uiState.countdown,
                            otherEvents = uiState.otherEvents,
                            onOpenAiChat = { showAiChat = true },
                            onUpdateMainCountdown = onUpdateMainCountdown,
                            onAddEvent = onAddCountdownEvent,
                            onDeleteEvent = onDeleteCountdownEvent
                        )

                        NoorTab.PLANNER -> PlannerScreen(
                            todayDateKey = uiState.todayDateKey,
                            hijriDayOffset = uiState.hijriDayOffset,
                            allTasks = uiState.todoTasks,
                            onChangeHijriDayOffset = onChangeHijriDayOffset,
                            onSaveTask = onSaveTodoTask,
                            onToggleTaskCompleted = onToggleTodoTaskCompleted,
                            onDeleteTask = onDeleteTodoTask
                        )

                        NoorTab.BELL -> StudyBellScreen(
                            todayDateKey = uiState.todayDateKey,
                            dailyGoals = uiState.dailyStudyGoals,
                            currentStreak = uiState.streakStats.currentStreak,
                            bestStreak = uiState.streakStats.bestStreak,
                            totalDays = uiState.streakStats.totalDays,
                            isTappedToday = uiState.streakStats.isTappedToday,
                            soundEnabled = uiState.soundEnabled,
                            last7Days = uiState.streakStats.last7Days,
                            onAddDailyGoal = onAddDailyStudyGoal,
                            onToggleDailyGoal = onToggleDailyStudyGoal,
                            onDeleteDailyGoal = onDeleteDailyStudyGoal,
                            onRingStudyBell = onRingStudyBell,
                            onToggleSound = onToggleSound
                        )

                        NoorTab.NOTES -> NotepadScreen(
                            categories = uiState.categories,
                            notes = uiState.notes,
                            activeFilter = uiState.activeFilter,
                            searchQuery = uiState.searchQuery,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectFilter = onSelectFilter,
                            onAddCategory = onAddCategory,
                            onDeleteCategory = onDeleteCategory,
                            onSaveNote = onSaveNote,
                            onDeleteNote = onDeleteNote
                        )

                        NoorTab.PROFILE -> ProfileScreen(
                            userName = uiState.userName,
                            userEmail = uiState.userEmail,
                            userGoal = uiState.userGoal,
                            isGuest = uiState.isGuest,
                            soundEnabled = uiState.soundEnabled,
                            onSaveProfile = onSaveProfile,
                            onSetSoundEnabled = onSetSoundEnabled,
                            onSignInClick = onSignInClick,
                            onSignOut = onSignOut,
                            onResetAllData = onResetAllData
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAiChat) {
        AiChatDialog(
            activeSessionId = aiChatState.activeSessionId,
            sessions = aiChatState.sessions,
            messages = aiChatState.messages,
            isLoading = aiChatState.isLoading,
            isGeneratingImage = aiChatState.isGeneratingImage,
            streamingReplyText = aiChatState.streamingReplyText,
            errorMessage = aiChatState.errorMessage,
            onSendMessage = onSendAiMessage,
            onGenerateImage = onGenerateAiImage,
            onNewChat = onNewAiChat,
            onSelectSession = onSelectAiSession,
            onDeleteSession = onDeleteAiSession,
            onDeleteAllChats = onDeleteAllAiChats,
            onDeleteMessage = onDeleteAiMessage,
            onDismiss = { showAiChat = false }
        )
    }
}

@Composable
private fun NoorStudyHeader(
    dateText: String,
    userName: String,
    currentStreak: Int,
    isProfileActive: Boolean,
    onClickStreakBadge: () -> Unit,
    onClickProfile: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val initialChar = remember(userName) {
        userName.trim().firstOrNull()?.uppercase(Locale.US) ?: "N"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.barSurface)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_noorstudy_brand_mark),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        color = colors.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        modifier = Modifier.testTag("header_title")
                    )
                    Text(
                        text = dateText,
                        color = colors.textSecondary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("header_date")
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.buttonSurface)
                        .border(1.dp, colors.buttonBorder, RoundedCornerShape(50))
                        .clickable(onClick = onClickStreakBadge)
                        .defaultMinSize(minHeight = 40.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("header_streak_badge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(text = "\uD83D\uDD25", fontSize = 14.sp)
                    Text(
                        text = currentStreak.toString(),
                        color = colors.goldBright,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Top Header Profile Button -> opens Profile page
                val openProfileCd = stringResource(R.string.cd_open_profile)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClickProfile)
                        .semantics { contentDescription = openProfileCd }
                        .testTag("header_profile_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isProfileActive) colors.gold else colors.goldBadgeFill)
                            .border(
                                width = 1.5.dp,
                                color = if (isProfileActive) colors.goldBright else colors.gold,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initialChar,
                            color = if (isProfileActive) colors.textOnGold else colors.goldBright,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.barDivider)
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
            .background(colors.barSurface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.barDivider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavTab(
                icon = Icons.Outlined.Schedule,
                label = stringResource(R.string.nav_timer),
                active = activeTab == NoorTab.TIMER,
                onClick = { onSelectTab(NoorTab.TIMER) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_timer")
            )
            BottomNavTab(
                icon = Icons.Outlined.CalendarMonth,
                label = stringResource(R.string.nav_planner),
                active = activeTab == NoorTab.PLANNER,
                onClick = { onSelectTab(NoorTab.PLANNER) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_planner")
            )
            BottomNavTab(
                icon = Icons.Outlined.Notifications,
                label = stringResource(R.string.nav_bell),
                active = activeTab == NoorTab.BELL,
                onClick = { onSelectTab(NoorTab.BELL) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_bell")
            )
            BottomNavTab(
                icon = Icons.Outlined.EditNote,
                label = stringResource(R.string.nav_notes),
                active = activeTab == NoorTab.NOTES,
                onClick = { onSelectTab(NoorTab.NOTES) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_notes")
            )
            BottomNavTab(
                icon = Icons.Outlined.AccountCircle,
                label = stringResource(R.string.nav_profile),
                active = activeTab == NoorTab.PROFILE,
                onClick = { onSelectTab(NoorTab.PROFILE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_profile")
            )
        }
    }
}

@Composable
private fun BottomNavTab(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val contentColor = if (active) colors.gold else colors.textSecondary
    val pillColor = if (active) colors.navActivePill else Color.Transparent

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(pillColor)
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 52.dp)
            .padding(vertical = 7.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
