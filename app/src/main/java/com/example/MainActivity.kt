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
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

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
                statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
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
    val scope = rememberCoroutineScope()

    var retryCounter by remember { mutableIntStateOf(0) }
    var startupError by remember { mutableStateOf<String?>(null) }
    var forceOfflineFallback by remember { mutableStateOf(false) }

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
                        isGuest = isGuest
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
            onToggleSound = viewModel::toggleSound,
            onSetSoundEnabled = viewModel::setSoundEnabled,
            onSaveProfile = viewModel::saveProfile,
            onSignInClick = { updateGuestMode(false) },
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
            onSendAiMessage = viewModel::sendAiMessage,
            onGenerateAiImage = viewModel::generateAiImage,
            onNewAiChat = viewModel::startNewAiChat,
            onSelectAiSession = viewModel::selectAiChatSession,
            onDeleteAiSession = viewModel::deleteAiChatSession,
            onDeleteAllAiChats = viewModel::deleteAllAiChats,
            onDeleteAiMessage = viewModel::deleteAiMessage,
            onDismissSyncError = viewModel::dismissSyncError
        )
    }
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
