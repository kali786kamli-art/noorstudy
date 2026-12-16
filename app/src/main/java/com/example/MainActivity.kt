package com.example

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiChatStorage
import com.example.auth.signOutUser
import com.example.data.FirestoreRepository
import com.example.data.LocalGuestRepository
import com.example.data.NoorStudyDataSource
import com.example.firebase.configureAppCheck
import com.example.firebase.isFirebaseAvailable
import com.example.ui.NoorStudyApp
import com.example.ui.NoorStudyViewModel
import com.example.ui.components.GoldButton
import com.example.ui.components.HeroEmeraldCard
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.NoorStudyTheme
import com.example.ui.theme.NoorStudyThemeTokens
import com.example.update.ApkCompatibilityResult
import com.example.update.AppUpdateManager
import com.example.update.GitHubReleaseUpdate
import com.example.update.UpdateDialogState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val TAG = "MainActivity"
private const val AUTH_PREFS_NAME = "noorstudy_auth_prefs"
private const val KEY_GUEST_MODE = "guest_mode_enabled"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // App Check MUST run first before any Firebase, AI Logic, or ViewModel initialization.
        // Wrapped safely so missing Firebase config in CI debug APKs never crashes launch.
        runCatching {
            configureAppCheck(this, intent)
        }.onFailure { error ->
            Log.e(TAG, "App Check setup failed during startup", error)
        }

        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            )
        }.onFailure { error ->
            Log.w(TAG, "enableEdgeToEdge failed", error)
        }

        setContent {
            NoorStudyTheme {
                NoorStudyRoot()
            }
        }
    }
}

@Composable
private fun NoorStudyRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var retryCounter by remember { mutableIntStateOf(0) }
    var startupError by remember { mutableStateOf<String?>(null) }
    var forceOfflineFallback by remember { mutableStateOf(false) }
    var updateDialogState by remember { mutableStateOf<UpdateDialogState>(UpdateDialogState.Hidden) }

    // Silently check GitHub Releases on launch; offline errors are caught and ignored cleanly.
    LaunchedEffect(Unit) {
        val availableUpdate = runCatching {
            AppUpdateManager.checkLatestRelease(BuildConfig.VERSION_CODE)
        }.getOrNull()
        if (availableUpdate != null) {
            updateDialogState = UpdateDialogState.Available(availableUpdate)
        }
    }

    // Re-check install permission when returning from Android Settings.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val current = updateDialogState
                if (current is UpdateDialogState.ReadyToInstall && current.needsInstallPermission) {
                    if (AppUpdateManager.canInstallPackages(appContext)) {
                        updateDialogState = current.copy(needsInstallPermission = false)
                        AppUpdateManager.launchApkInstaller(context, current.apkFile)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun startApkDownload(update: GitHubReleaseUpdate) {
        updateDialogState = UpdateDialogState.Downloading(update = update, progress = 0f)
        scope.launch {
            try {
                val apkFile = AppUpdateManager.downloadApk(
                    context = appContext,
                    update = update,
                    onProgress = { progress ->
                        updateDialogState = UpdateDialogState.Downloading(
                            update = update,
                            progress = progress
                        )
                    }
                )
                val compatibility = withContext(Dispatchers.IO) {
                    AppUpdateManager.verifyDownloadedApk(appContext, apkFile)
                }
                when (compatibility) {
                    ApkCompatibilityResult.CORRUPT_OR_INVALID -> {
                        runCatching { apkFile.delete() }
                        updateDialogState = UpdateDialogState.Error(
                            update = update,
                            message = appContext.getString(R.string.update_corrupt_apk_error)
                        )
                    }

                    ApkCompatibilityResult.VERSION_DOWNGRADE -> {
                        runCatching { apkFile.delete() }
                        updateDialogState = UpdateDialogState.Error(
                            update = update,
                            message = appContext.getString(R.string.update_version_downgrade_error)
                        )
                    }

                    ApkCompatibilityResult.SIGNATURE_MISMATCH -> {
                        val canInstall = AppUpdateManager.canInstallPackages(appContext)
                        updateDialogState = UpdateDialogState.ReadyToInstall(
                            update = update,
                            apkFile = apkFile,
                            needsInstallPermission = !canInstall,
                            signatureMismatch = true
                        )
                    }

                    ApkCompatibilityResult.COMPATIBLE -> {
                        val canInstall = AppUpdateManager.canInstallPackages(appContext)
                        updateDialogState = UpdateDialogState.ReadyToInstall(
                            update = update,
                            apkFile = apkFile,
                            needsInstallPermission = !canInstall,
                            signatureMismatch = false
                        )
                        if (canInstall) {
                            AppUpdateManager.launchApkInstaller(context, apkFile)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.w(TAG, "Update download failed", error)
                updateDialogState = UpdateDialogState.Error(
                    update = update,
                    message = error.localizedMessage ?: "Network error"
                )
            }
        }
    }

    val firebaseReady = remember(appContext, retryCounter, forceOfflineFallback) {
        if (forceOfflineFallback) false else isFirebaseAvailable(appContext)
    }

    val credentialManager = remember(context, retryCounter) {
        runCatching { CredentialManager.create(context) }
            .onFailure { Log.w(TAG, "CredentialManager unavailable on this device", it) }
            .getOrNull()
    }

    val authPrefs = remember(appContext) {
        runCatching {
            appContext.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
        }.onFailure {
            Log.e(TAG, "Failed to open auth preferences", it)
            startupError = formatStartupThrowable(it)
        }.getOrNull()
    }

    val guestRepository = remember(appContext, retryCounter) {
        runCatching {
            LocalGuestRepository(appContext)
        }.onFailure {
            Log.e(TAG, "Failed to initialize local guest repository", it)
            startupError = formatStartupThrowable(it)
        }.getOrNull()
    }

    var currentUser by remember(firebaseReady, retryCounter) {
        mutableStateOf<FirebaseUser?>(
            if (firebaseReady) {
                runCatching { Firebase.auth.currentUser }
                    .onFailure { Log.e(TAG, "Failed to read FirebaseAuth.currentUser", it) }
                    .getOrNull()
            } else {
                null
            }
        )
    }

    var isGuestMode by remember(firebaseReady, forceOfflineFallback) {
        val savedGuest = authPrefs?.getBoolean(KEY_GUEST_MODE, false) ?: false
        mutableStateOf(forceOfflineFallback || !firebaseReady || savedGuest)
    }

    fun updateGuestMode(enabled: Boolean) {
        isGuestMode = enabled
        runCatching {
            authPrefs?.edit()?.putBoolean(KEY_GUEST_MODE, enabled)?.apply()
        }
    }

    DisposableEffect(firebaseReady) {
        if (!firebaseReady) {
            onDispose {}
        } else {
            val authInstance = runCatching { Firebase.auth }
                .onFailure { Log.e(TAG, "FirebaseAuth unavailable for listener", it) }
                .getOrNull()
            if (authInstance == null) {
                onDispose {}
            } else {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    val user = runCatching { auth.currentUser }.getOrNull()
                    currentUser = user
                    if (user != null && isGuestMode) {
                        updateGuestMode(false)
                    }
                }
                runCatching { authInstance.addAuthStateListener(listener) }
                onDispose {
                    runCatching { authInstance.removeAuthStateListener(listener) }
                }
            }
        }
    }

    val activeStartupError = startupError
    if (activeStartupError != null || guestRepository == null) {
        StartupErrorScreen(
            errorDetails = activeStartupError ?: "Unable to initialize local app storage.",
            onRetry = {
                startupError = null
                forceOfflineFallback = false
                retryCounter++
            },
            onContinueOffline = {
                startupError = null
                forceOfflineFallback = true
                updateGuestMode(true)
                retryCounter++
            }
        )
        return
    }

    val signedInUser = if (firebaseReady) currentUser else null
    if (signedInUser == null && !isGuestMode) {
        AuthScreen(
            onAuthSuccess = {
                updateGuestMode(false)
                currentUser = if (firebaseReady) {
                    runCatching { Firebase.auth.currentUser }.getOrNull()
                } else {
                    null
                }
            },
            onSkipLogin = {
                updateGuestMode(true)
            }
        )
        UpdateAvailableDialog(
            state = updateDialogState,
            onUpdateNow = ::startApkDownload,
            onOpenSettings = { AppUpdateManager.openInstallPermissionSettings(context) },
            onInstallApk = { apkFile -> AppUpdateManager.launchApkInstaller(context, apkFile) },
            onDismiss = { updateDialogState = UpdateDialogState.Hidden }
        )
        return
    }

    // Lazily create FirestoreRepository ONLY when Firebase is configured AND the user is signed in.
    val activeDataSource: NoorStudyDataSource = remember(firebaseReady, signedInUser?.uid, retryCounter) {
        if (firebaseReady && signedInUser != null) {
            runCatching { FirestoreRepository(appContext) }
                .onFailure { error ->
                    Log.e(TAG, "FirestoreRepository init failed; falling back to local mode", error)
                    startupError = formatStartupThrowable(error)
                }
                .getOrDefault(guestRepository)
        } else {
            guestRepository
        }
    }

    val isGuest = activeDataSource === guestRepository
    val sessionKey = if (isGuest) "guest" else (signedInUser?.uid ?: "guest")
    val aiChatStorage = remember(sessionKey) {
        AiChatStorage(appContext, sessionKey)
    }

    key(sessionKey, retryCounter) {
        val viewModel: NoorStudyViewModel = viewModel(
            key = "${sessionKey}_$retryCounter",
            factory = viewModelFactory {
                initializer {
                    NoorStudyViewModel(
                        uid = sessionKey,
                        repository = activeDataSource,
                        aiChatStorage = aiChatStorage,
                        initialDisplayName = signedInUser?.displayName,
                        initialEmail = signedInUser?.email,
                        isGuest = isGuest,
                        ensureFirebaseReady = { isFirebaseAvailable(appContext) }
                    )
                }
            }
        )
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val aiChatState by viewModel.aiChatState.collectAsStateWithLifecycle()

        NoorStudyApp(
            uiState = uiState,
            aiChatState = aiChatState,
            messages = viewModel.messages,
            onSelectTab = viewModel::selectTab,
            onUpdateMainCountdown = viewModel::updateMainCountdown,
            onAddCountdownEvent = viewModel::addCountdownEvent,
            onDeleteCountdownEvent = viewModel::deleteCountdownEvent,
            onRingStudyBell = viewModel::ringStudyBell,
            onQuickCompleteNextGoal = viewModel::quickCompleteNextGoal,
            onToggleSound = viewModel::toggleSound,
            onSetSoundEnabled = viewModel::setSoundEnabled,
            onSaveProfile = viewModel::saveProfile,
            onUpdatePreferences = viewModel::updateAppPreferences,
            onSignInClick = { updateGuestMode(false) },
            onSwitchToGuest = {
                updateGuestMode(true)
                signOutUser(credentialManager, scope)
            },
            onSignOut = {
                updateGuestMode(false)
                signOutUser(credentialManager, scope)
            },
            onResetAllData = viewModel::resetAllData,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onSelectFilter = viewModel::selectFilter,
            onAddCategory = viewModel::addCategory,
            onDeleteCategory = viewModel::deleteCategory,
            onSaveNote = viewModel::saveNote,
            onDeleteNote = viewModel::deleteNote,
            onChangeHijriDayOffset = viewModel::setHijriDayOffset,
            onSaveTodoTask = viewModel::saveTodoTask,
            onToggleTodoTaskCompleted = viewModel::toggleTodoTaskCompleted,
            onDeleteTodoTask = viewModel::deleteTodoTask,
            onAddDailyStudyGoal = viewModel::addDailyStudyGoal,
            onToggleDailyStudyGoal = viewModel::toggleDailyStudyGoal,
            onDeleteDailyStudyGoal = viewModel::deleteDailyStudyGoal,
            onToggleCheckInDate = viewModel::toggleStudyCheckInDate,
            onAddStudyFolder = viewModel::addStudyFolder,
            onDeleteStudyFolder = viewModel::deleteStudyFolder,
            onAddStudyFile = viewModel::addStudyFile,
            onDeleteStudyFile = viewModel::deleteStudyFile,
            onPostDoubt = viewModel::postDoubt,
            onToggleDoubtUpvote = viewModel::toggleDoubtUpvote,
            onToggleDoubtSolved = viewModel::toggleDoubtSolved,
            onDeleteDoubt = viewModel::deleteDoubt,
            onAddDoubtSolution = viewModel::addDoubtSolution,
            onDeleteDoubtSolution = viewModel::deleteDoubtSolution,
            onClearLastPostedDoubtPrompt = viewModel::clearLastPostedDoubtPrompt,
            onSendDoubtSolveRequest = viewModel::sendDoubtSolveRequest,
            onRespondToDoubtRequest = viewModel::respondToDoubtRequest,
            onSendAiMessage = viewModel::sendAiMessage,
            onNewAiChat = viewModel::startNewAiChat,
            onSelectAiSession = viewModel::selectAiChatSession,
            onDeleteAiSession = viewModel::deleteAiChatSession,
            onDeleteAllAiChats = viewModel::deleteAllAiChats,
            onDeleteAiMessage = viewModel::deleteAiMessage,
            onDismissSyncError = viewModel::dismissSyncError
        )
    }

    UpdateAvailableDialog(
        state = updateDialogState,
        onUpdateNow = ::startApkDownload,
        onOpenSettings = { AppUpdateManager.openInstallPermissionSettings(context) },
        onInstallApk = { apkFile -> AppUpdateManager.launchApkInstaller(context, apkFile) },
        onDismiss = { updateDialogState = UpdateDialogState.Hidden }
    )
}

@Composable
private fun UpdateAvailableDialog(
    state: UpdateDialogState,
    onUpdateNow: (GitHubReleaseUpdate) -> Unit,
    onOpenSettings: () -> Unit,
    onInstallApk: (java.io.File) -> Unit,
    onDismiss: () -> Unit
) {
    if (state is UpdateDialogState.Hidden) return
    val colors = NoorStudyThemeTokens.colors
    val isDownloading = state is UpdateDialogState.Downloading

    AlertDialog(
        onDismissRequest = {
            if (!isDownloading) onDismiss()
        },
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        icon = {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = colors.gold,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = when (state) {
                    is UpdateDialogState.ReadyToInstall ->
                        stringResource(R.string.update_ready_install_title)
                    else ->
                        stringResource(R.string.update_dialog_title)
                },
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("update_dialog_title")
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (state) {
                    is UpdateDialogState.Available -> {
                        Text(
                            text = stringResource(
                                R.string.update_dialog_subtitle,
                                state.update.versionCode
                            ),
                            color = colors.textBody,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                        if (state.update.releaseNotes.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.deepInset)
                                    .border(1.dp, colors.insetBorder, RoundedCornerShape(12.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = state.update.releaseNotes.take(220),
                                    color = colors.textSecondary,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }

                    is UpdateDialogState.Downloading -> {
                        val percent = if (state.progress >= 0f) {
                            (state.progress * 100f).roundToInt().coerceIn(0, 100)
                        } else {
                            -1
                        }
                        Text(
                            text = if (percent >= 0) {
                                stringResource(R.string.update_downloading_percent, percent)
                            } else {
                                stringResource(R.string.update_downloading_indeterminate)
                            },
                            color = colors.goldBright,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("update_progress_text")
                        )
                        if (state.progress >= 0f) {
                            LinearProgressIndicator(
                                progress = { state.progress.coerceIn(0f, 1f) },
                                color = colors.gold,
                                trackColor = colors.deepInset,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .testTag("update_progress_bar")
                            )
                        } else {
                            LinearProgressIndicator(
                                color = colors.gold,
                                trackColor = colors.deepInset,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .testTag("update_progress_bar")
                            )
                        }
                    }

                    is UpdateDialogState.ReadyToInstall -> {
                        Text(
                            text = when {
                                state.signatureMismatch -> stringResource(R.string.update_signature_mismatch_body)
                                state.needsInstallPermission -> stringResource(R.string.update_permission_needed_body)
                                else -> stringResource(R.string.update_ready_install_body)
                            },
                            color = if (state.signatureMismatch) colors.amber else colors.textBody,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                    }

                    is UpdateDialogState.Error -> {
                        Text(
                            text = stringResource(R.string.update_download_failed, state.message),
                            color = colors.danger,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp
                        )
                    }

                    UpdateDialogState.Hidden -> Unit
                }
            }
        },
        confirmButton = {
            when (state) {
                is UpdateDialogState.Available -> {
                    GoldButton(
                        onClick = { onUpdateNow(state.update) },
                        cornerRadius = 12.dp,
                        minHeight = 44.dp,
                        modifier = Modifier.testTag("update_now_button")
                    ) {
                        Text(
                            text = stringResource(R.string.update_action_now),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                is UpdateDialogState.ReadyToInstall -> {
                    GoldButton(
                        onClick = {
                            if (state.needsInstallPermission) {
                                onOpenSettings()
                            } else {
                                onInstallApk(state.apkFile)
                            }
                        },
                        cornerRadius = 12.dp,
                        minHeight = 44.dp,
                        modifier = Modifier.testTag("update_install_button")
                    ) {
                        Text(
                            text = if (state.needsInstallPermission) {
                                stringResource(R.string.update_action_open_settings)
                            } else {
                                stringResource(R.string.update_action_install_apk)
                            },
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                is UpdateDialogState.Error -> {
                    GoldButton(
                        onClick = { onUpdateNow(state.update) },
                        cornerRadius = 12.dp,
                        minHeight = 44.dp,
                        modifier = Modifier.testTag("update_retry_button")
                    ) {
                        Text(
                            text = stringResource(R.string.update_action_retry),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                is UpdateDialogState.Downloading, UpdateDialogState.Hidden -> Unit
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("update_later_button")
                ) {
                    Text(
                        text = stringResource(R.string.update_action_later),
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    )
}

private fun formatStartupThrowable(error: Throwable): String {
    val name = error::class.java.simpleName.ifBlank { "StartupException" }
    val msg = error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unexpected initialization error."
    return "$name: $msg"
}

@Composable
private fun StartupErrorScreen(
    errorDetails: String,
    onRetry: () -> Unit,
    onContinueOffline: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.canvasTop, colors.canvasBottom)
                )
            )
            .statusBarsPadding()
            .padding(20.dp)
            .testTag("startup_error_screen"),
        contentAlignment = Alignment.Center
    ) {
        HeroEmeraldCard(
            modifier = Modifier.widthIn(max = 440.dp),
            contentPadding = PaddingValues(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.danger.copy(alpha = 0.16f))
                        .border(1.dp, colors.danger.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = colors.danger,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.startup_error_title),
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(R.string.startup_error_subtitle),
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.insetBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = errorDetails,
                        color = colors.danger,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 17.sp,
                        modifier = Modifier.testTag("startup_error_details")
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                GoldButton(
                    onClick = onContinueOffline,
                    cornerRadius = 14.dp,
                    minHeight = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("startup_error_offline_button")
                ) {
                    Text(
                        text = stringResource(R.string.startup_error_offline),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.buttonBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.buttonSurface,
                        contentColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("startup_error_retry_button")
                ) {
                    Text(
                        text = stringResource(R.string.startup_error_retry),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
