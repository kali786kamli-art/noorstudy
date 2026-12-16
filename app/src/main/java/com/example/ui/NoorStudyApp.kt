package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ConnectPeerDoc
import com.example.data.DailyStudyGoalDoc
import com.example.data.NoteCategoryDoc
import com.example.data.StudyDoubtDoc
import com.example.data.TodoTaskDoc
import com.example.ui.components.GoldButton
import com.example.ui.screens.AiChatDialog
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.DualCalendarScreen
import com.example.ui.screens.HomeWorkspaceScreen
import com.example.ui.screens.NotepadScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StudyBellScreen
import com.example.ui.screens.StudyFoldersScreen
import com.example.ui.theme.NoorStudyThemeTokens
import kotlinx.coroutines.flow.SharedFlow
import java.util.Locale

private enum class HomeToolPanel {
    DUAL_CALENDAR,
    TODO_LIST,
    NOTES_FOLDERS,
    GOAL_STREAK
}

private enum class NotesFoldersSubTab {
    NOTES,
    FOLDERS
}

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
    onQuickCompleteNextGoal: () -> Unit,
    onToggleSound: () -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSaveProfile: (
        name: String,
        studentClass: String,
        studentAge: String,
        targetExam: String,
        subjects: String
    ) -> Unit,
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
    onToggleCheckInDate: (String) -> Unit,
    onAddStudyFolder: (String) -> Unit,
    onDeleteStudyFolder: (String) -> Unit,
    onAddStudyFile: (
        folderName: String,
        title: String,
        fileType: String,
        uriOrUrl: String,
        localPath: String
    ) -> Unit,
    onDeleteStudyFile: (String) -> Unit,
    onPostDoubt: (
        subject: String,
        topic: String,
        description: String,
        photoPreset: String,
        photoLocalPath: String,
        videoLabel: String
    ) -> Unit,
    onToggleDoubtUpvote: (StudyDoubtDoc) -> Unit,
    onToggleDoubtSolved: (doubtId: String, solved: Boolean) -> Unit,
    onDeleteDoubt: (String) -> Unit,
    onAddDoubtSolution: (doubtId: String, text: String, photoLocalPath: String, videoLabel: String) -> Unit,
    onDeleteDoubtSolution: (String) -> Unit,
    onClearLastPostedDoubtPrompt: () -> Unit,
    onSendDoubtSolveRequest: (doubt: StudyDoubtDoc, recipient: ConnectPeerDoc, note: String) -> Unit,
    onRespondToDoubtRequest: (requestId: String, status: String) -> Unit,
    onSendAiMessage: (String) -> Unit,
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
    var activeToolPanel by rememberSaveable { mutableStateOf<HomeToolPanel?>(null) }
    var notesFoldersSubTab by rememberSaveable { mutableStateOf(NotesFoldersSubTab.NOTES) }
    var showAccountModal by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(messages) {
        messages.collect { resId ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = context.getString(resId),
                duration = SnackbarDuration.Short
            )
        }
    }

    BackHandler(
        enabled = showAccountModal || showAiChat || activeToolPanel != null || uiState.activeTab != NoorTab.HOME
    ) {
        when {
            showAccountModal -> showAccountModal = false
            showAiChat -> showAiChat = false
            activeToolPanel != null -> activeToolPanel = null
            else -> onSelectTab(NoorTab.HOME)
        }
    }

    val topBarTitle = when (uiState.activeTab) {
        NoorTab.HOME -> stringResource(R.string.app_name)
        NoorTab.CONNECT -> stringResource(R.string.nav_connect)
        NoorTab.PROFILE -> stringResource(R.string.nav_profile)
    }
    val topBarSubtitle = if (uiState.activeTab == NoorTab.HOME) {
        stringResource(R.string.app_header_subtitle)
    } else {
        null
    }

    val completedGoalsToday = remember(uiState.dailyStudyGoals, uiState.todayDateKey) {
        uiState.dailyStudyGoals.count { it.completedDateKey == uiState.todayDateKey }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasTop),
        containerColor = colors.canvasTop,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CleanWorkspaceHeader(
                pageTitle = topBarTitle,
                pageSubtitle = topBarSubtitle,
                userName = uiState.userName,
                isGuest = uiState.isGuest,
                currentStreak = uiState.streakStats.currentStreak,
                onClickStreakBadge = { activeToolPanel = HomeToolPanel.GOAL_STREAK },
                onClickAccount = { showAccountModal = true }
            )
        },
        bottomBar = {
            CleanWorkspaceBottomNav(
                activeTab = uiState.activeTab,
                onSelectTab = { tab ->
                    activeToolPanel = null
                    onSelectTab(tab)
                }
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = colors.textPrimary,
                    contentColor = colors.textOnGold,
                    actionColor = colors.amberBright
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
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) {
                if (!uiState.syncError.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.danger.copy(alpha = 0.08f))
                            .border(1.dp, colors.danger.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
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
                        (fadeIn(animationSpec = tween(200)) +
                            slideInVertically(animationSpec = tween(200)) { 10 })
                            .togetherWith(fadeOut(animationSpec = tween(130)))
                    },
                    label = "workspace_tab_content"
                ) { tab ->
                    when (tab) {
                        NoorTab.HOME -> HomeWorkspaceScreen(
                            todayDateText = uiState.headerDateText,
                            todayDateKey = uiState.todayDateKey,
                            hijriDayOffset = uiState.hijriDayOffset,
                            todoTasksCount = uiState.todoTasks.size,
                            notesCount = uiState.notes.size,
                            studyFoldersCount = uiState.studyFolders.size,
                            studyFilesCount = uiState.studyFiles.size,
                            completedGoalsCount = completedGoalsToday,
                            totalGoalsCount = uiState.dailyStudyGoals.size,
                            isCheckedInToday = uiState.streakStats.isTappedToday,
                            eventName = uiState.eventName,
                            eventDateIso = uiState.eventDateIso,
                            countdown = uiState.countdown,
                            otherEvents = uiState.otherEvents,
                            onOpenDualCalendar = { activeToolPanel = HomeToolPanel.DUAL_CALENDAR },
                            onOpenAiHelper = { showAiChat = true },
                            onOpenTodoList = { activeToolPanel = HomeToolPanel.TODO_LIST },
                            onOpenNotesAndFolders = { activeToolPanel = HomeToolPanel.NOTES_FOLDERS },
                            onOpenGoalStreak = { activeToolPanel = HomeToolPanel.GOAL_STREAK },
                            onQuickCompleteNextGoal = onQuickCompleteNextGoal,
                            onUpdateMainCountdown = onUpdateMainCountdown,
                            onAddEvent = onAddCountdownEvent,
                            onDeleteEvent = onDeleteCountdownEvent
                        )

                        NoorTab.CONNECT -> ConnectScreen(
                            currentUserId = uiState.currentUserId,
                            isGuest = uiState.isGuest,
                            doubts = uiState.doubts,
                            solutions = uiState.doubtSolutions,
                            connectPeers = uiState.connectPeers,
                            incomingRequests = uiState.incomingDoubtRequests,
                            sentRequests = uiState.sentDoubtRequests,
                            lastPostedDoubtId = uiState.lastPostedDoubtId,
                            onClearLastPostedDoubt = onClearLastPostedDoubtPrompt,
                            onPostDoubt = onPostDoubt,
                            onToggleDoubtUpvote = onToggleDoubtUpvote,
                            onToggleDoubtSolved = onToggleDoubtSolved,
                            onDeleteDoubt = onDeleteDoubt,
                            onAddSolution = onAddDoubtSolution,
                            onDeleteSolution = onDeleteDoubtSolution,
                            onSendDoubtRequest = onSendDoubtSolveRequest,
                            onRespondToDoubtRequest = onRespondToDoubtRequest,
                            onSignInClick = onSignInClick
                        )

                        NoorTab.PROFILE -> ProfileScreen(
                            userName = uiState.userName,
                            userEmail = uiState.userEmail,
                            studentClass = uiState.studentClass,
                            studentAge = uiState.studentAge,
                            targetExam = uiState.targetExam,
                            subjects = uiState.subjects,
                            currentStreak = uiState.streakStats.currentStreak,
                            isGuest = uiState.isGuest,
                            soundEnabled = uiState.soundEnabled,
                            hijriDayOffset = uiState.hijriDayOffset,
                            pyqAutoTagEnabled = uiState.pyqAutoTagEnabled,
                            pyqFocusRange = uiState.pyqFocusRange,
                            showStreakPublicly = uiState.showStreakPublicly,
                            showClassPublicly = uiState.showClassPublicly,
                            notifyDoubtReplies = uiState.notifyDoubtReplies,
                            notifyDailyStreak = uiState.notifyDailyStreak,
                            onSaveProfile = onSaveProfile,
                            onSetSoundEnabled = onSetSoundEnabled,
                            onChangeHijriDayOffset = onChangeHijriDayOffset,
                            onUpdatePreferences = onUpdatePreferences,
                            onSignInClick = onSignInClick,
                            onSwitchToGuest = onSwitchToGuest,
                            onSignOut = onSignOut,
                            onResetAllData = onResetAllData
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    // Account Switcher & Login Modal triggered from Top Header
    if (showAccountModal) {
        AccountSwitcherDialog(
            userName = uiState.userName,
            userEmail = uiState.userEmail,
            isGuest = uiState.isGuest,
            onSignInGoogle = {
                showAccountModal = false
                onSignInClick()
            },
            onSwitchToGuest = {
                showAccountModal = false
                onSwitchToGuest()
            },
            onOpenProfile = {
                showAccountModal = false
                onSelectTab(NoorTab.PROFILE)
            },
            onDismiss = { showAccountModal = false }
        )
    }

    // Full-screen Clean Page Views with Top Back Button for Dual Calendar, To-Do, Notes & Folders, and Goal & Streak
    activeToolPanel?.let { panel ->
        val panelTitle = when (panel) {
            HomeToolPanel.DUAL_CALENDAR -> stringResource(R.string.block_dual_cal_title)
            HomeToolPanel.TODO_LIST -> stringResource(R.string.block_todo_title)
            HomeToolPanel.NOTES_FOLDERS -> stringResource(R.string.block_notes_folders_title)
            HomeToolPanel.GOAL_STREAK -> stringResource(R.string.block_goal_streak_title)
        }
        ToolPanelOverlay(
            title = panelTitle,
            onDismiss = { activeToolPanel = null }
        ) {
            when (panel) {
                HomeToolPanel.DUAL_CALENDAR -> DualCalendarScreen(
                    todayDateKey = uiState.todayDateKey,
                    hijriDayOffset = uiState.hijriDayOffset,
                    allTasks = uiState.todoTasks,
                    primaryEventName = uiState.eventName,
                    primaryEventDateIso = uiState.eventDateIso,
                    otherEvents = uiState.otherEvents,
                    onChangeHijriDayOffset = onChangeHijriDayOffset,
                    onSaveTask = onSaveTodoTask,
                    onToggleTaskCompleted = onToggleTodoTaskCompleted,
                    onDeleteTask = onDeleteTodoTask,
                    onAddEvent = onAddCountdownEvent
                )

                HomeToolPanel.TODO_LIST -> PlannerScreen(
                    todayDateKey = uiState.todayDateKey,
                    hijriDayOffset = uiState.hijriDayOffset,
                    allTasks = uiState.todoTasks,
                    onChangeHijriDayOffset = onChangeHijriDayOffset,
                    onSaveTask = onSaveTodoTask,
                    onToggleTaskCompleted = onToggleTodoTaskCompleted,
                    onDeleteTask = onDeleteTodoTask
                )

                HomeToolPanel.NOTES_FOLDERS -> Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.buttonSurface)
                            .border(1.dp, colors.buttonBorder, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val notesSelected = notesFoldersSubTab == NotesFoldersSubTab.NOTES
                        val foldersSelected = notesFoldersSubTab == NotesFoldersSubTab.FOLDERS
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (notesSelected) colors.gold else Color.Transparent)
                                .clickable { notesFoldersSubTab = NotesFoldersSubTab.NOTES }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("notes_folders_tab_notes"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.tab_notes_pyqs),
                                color = if (notesSelected) colors.textOnGold else colors.textBody,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (foldersSelected) colors.sky else Color.Transparent)
                                .clickable { notesFoldersSubTab = NotesFoldersSubTab.FOLDERS }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("notes_folders_tab_folders"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.tab_study_folders),
                                color = if (foldersSelected) colors.textOnGold else colors.textBody,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (notesFoldersSubTab == NotesFoldersSubTab.NOTES) {
                        NotepadScreen(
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
                    } else {
                        StudyFoldersScreen(
                            folders = uiState.studyFolders,
                            files = uiState.studyFiles,
                            onAddFolder = onAddStudyFolder,
                            onDeleteFolder = onDeleteStudyFolder,
                            onAddFile = onAddStudyFile,
                            onDeleteFile = onDeleteStudyFile
                        )
                    }
                }

                HomeToolPanel.GOAL_STREAK -> StudyBellScreen(
                    currentUserId = uiState.currentUserId,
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
                    onToggleCheckInDate = onToggleCheckInDate,
                    onRingStudyBell = onRingStudyBell,
                    onToggleSound = onToggleSound
                )
            }
        }
    }

    // Full-screen AI Mentor Page View with Top Back Button
    if (showAiChat) {
        AiChatDialog(
            activeSessionId = aiChatState.activeSessionId,
            sessions = aiChatState.sessions,
            messages = aiChatState.messages,
            isLoading = aiChatState.isLoading,
            streamingReplyText = aiChatState.streamingReplyText,
            errorMessage = aiChatState.errorMessage,
            onSendMessage = onSendAiMessage,
            onNewChat = onNewAiChat,
            onSelectSession = onSelectAiSession,
            onDeleteSession = onDeleteAiSession,
            onDeleteAllChats = onDeleteAllAiChats,
            onDeleteMessage = onDeleteAiMessage,
            onDismiss = { showAiChat = false }
        )
    }
    }
}

@Composable
private fun AccountSwitcherDialog(
    userName: String,
    userEmail: String?,
    isGuest: Boolean,
    onSignInGoogle: () -> Unit,
    onSwitchToGuest: () -> Unit,
    onOpenProfile: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.account_modal_title),
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.testTag("account_modal_title")
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.insetBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = userName,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isGuest) {
                            stringResource(R.string.profile_guest_badge)
                        } else {
                            userEmail ?: stringResource(R.string.profile_private_sync_badge)
                        },
                        color = colors.textSecondary,
                        fontSize = 12.5.sp
                    )
                }

                if (isGuest) {
                    GoldButton(
                        onClick = onSignInGoogle,
                        cornerRadius = 14.dp,
                        minHeight = 46.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("modal_google_signin_button")
                    ) {
                        Text(
                            text = stringResource(R.string.btn_sign_in_google),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onSwitchToGuest,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.buttonBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.buttonSurface,
                            contentColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 46.dp)
                            .testTag("modal_switch_guest_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = null,
                            tint = colors.gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.btn_switch_to_guest),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenProfile,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.goldBadgeBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.goldBadgeFill,
                        contentColor = colors.brandDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("modal_open_profile_button")
                ) {
                    Text(
                        text = stringResource(R.string.account_modal_open_profile),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.cd_close),
                    color = colors.textSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
private fun ToolPanelOverlay(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.canvasTop
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.barSurface)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("tool_panel_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_home),
                            tint = colors.textPrimary
                        )
                    }
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = colors.barDivider)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                    ) {
                        content()
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
        }
    }
}

@Composable
private fun CleanWorkspaceHeader(
    pageTitle: String,
    pageSubtitle: String?,
    userName: String,
    isGuest: Boolean,
    currentStreak: Int,
    onClickStreakBadge: () -> Unit,
    onClickAccount: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val initialChar = remember(userName, isGuest) {
        if (isGuest && userName.equals("Student", ignoreCase = true)) {
            "G"
        } else {
            userName.trim().firstOrNull()?.uppercase(Locale.US) ?: "N"
        }
    }
    val accountLabel = if (isGuest && userName.equals("Student", ignoreCase = true)) {
        stringResource(R.string.pill_guest_mode)
    } else {
        userName.trim().substringBefore(" ").ifEmpty { stringResource(R.string.pill_guest_mode) }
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
                .padding(horizontal = 16.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(colors.darkHeroStart, colors.brandDeep)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = stringResource(R.string.cd_app_logo),
                        tint = colors.amberBright,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = pageTitle,
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("header_title")
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.buttonSurface)
                                .border(1.dp, colors.buttonBorder, RoundedCornerShape(50))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isGuest) {
                                    stringResource(R.string.pill_guest_mode)
                                } else {
                                    stringResource(R.string.pill_cloud_synced)
                                },
                                color = colors.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    if (!pageSubtitle.isNullOrBlank()) {
                        Text(
                            text = pageSubtitle,
                            color = colors.textSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.amberSurface)
                        .border(1.dp, colors.amberBorder, RoundedCornerShape(50))
                        .clickable(onClick = onClickStreakBadge)
                        .defaultMinSize(minHeight = 36.dp)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("header_streak_badge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = "\uD83D\uDD25", fontSize = 12.5.sp)
                    Text(
                        text = "${currentStreak}d",
                        color = colors.amber,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.buttonSurface)
                        .border(1.dp, colors.buttonBorder, RoundedCornerShape(50))
                        .clickable(onClick = onClickAccount)
                        .defaultMinSize(minHeight = 36.dp)
                        .padding(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
                        .testTag("header_profile_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(colors.gold),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initialChar,
                            color = colors.textOnGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = accountLabel,
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.barDivider)
    }
}

@Composable
private fun CleanWorkspaceBottomNav(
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavTab(
                icon = Icons.Outlined.Home,
                label = stringResource(R.string.nav_home),
                active = activeTab == NoorTab.HOME,
                onClick = { onSelectTab(NoorTab.HOME) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_home")
            )
            BottomNavTab(
                icon = Icons.Outlined.Forum,
                label = stringResource(R.string.nav_connect),
                active = activeTab == NoorTab.CONNECT,
                onClick = { onSelectTab(NoorTab.CONNECT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_connect")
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
            .clip(RoundedCornerShape(16.dp))
            .background(pillColor)
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 52.dp)
            .padding(vertical = 7.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
