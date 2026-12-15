package com.example

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiChatStorage
import com.example.auth.signOutUser
import com.example.data.FirestoreRepository
import com.example.data.LocalGuestRepository
import com.example.firebase.configureAppCheck
import com.example.ui.NoorStudyApp
import com.example.ui.NoorStudyViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.NoorStudyTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private const val AUTH_PREFS_NAME = "noorstudy_auth_prefs"
private const val KEY_GUEST_MODE = "guest_mode_enabled"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App Check MUST run first before any Firebase, AI Logic, or ViewModel initialization
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }
            val authPrefs = remember(context) {
                context.applicationContext.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)
            }
            val firestoreRepository = remember(context) { FirestoreRepository(context.applicationContext) }
            val guestRepository = remember(context) { LocalGuestRepository(context.applicationContext) }

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            var isGuestMode by remember {
                mutableStateOf(authPrefs.getBoolean(KEY_GUEST_MODE, false))
            }

            fun updateGuestMode(enabled: Boolean) {
                isGuestMode = enabled
                authPrefs.edit().putBoolean(KEY_GUEST_MODE, enabled).apply()
            }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    val user = auth.currentUser
                    currentUser = user
                    if (user != null && isGuestMode) {
                        updateGuestMode(false)
                    }
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            NoorStudyTheme {
                val signedInUser = currentUser
                if (signedInUser == null && !isGuestMode) {
                    AuthScreen(
                        onAuthSuccess = {
                            updateGuestMode(false)
                            currentUser = Firebase.auth.currentUser
                        },
                        onSkipLogin = {
                            updateGuestMode(true)
                        }
                    )
                } else {
                    val isGuest = signedInUser == null
                    val sessionKey = signedInUser?.uid ?: "guest"
                    val activeDataSource = if (isGuest) guestRepository else firestoreRepository
                    val aiChatStorage = remember(sessionKey) {
                        AiChatStorage(context.applicationContext, sessionKey)
                    }

                    key(sessionKey) {
                        val viewModel: NoorStudyViewModel = viewModel(
                            key = sessionKey,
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
            }
        }
    }
}
