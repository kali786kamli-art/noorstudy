package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.NoorStudyApp
import com.example.ui.NoorStudyViewModel
import com.example.ui.theme.NoorStudyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val viewModel: NoorStudyViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            NoorStudyTheme {
                NoorStudyApp(
                    uiState = uiState,
                    messages = viewModel.messages,
                    onSelectTab = viewModel::selectTab,
                    onUpdateMainCountdown = viewModel::updateMainCountdown,
                    onAddCountdownEvent = viewModel::addCountdownEvent,
                    onDeleteCountdownEvent = viewModel::deleteCountdownEvent,
                    onRingStudyBell = viewModel::ringStudyBell,
                    onToggleSound = viewModel::toggleSound,
                    onSetSoundEnabled = viewModel::setSoundEnabled,
                    onSaveProfile = viewModel::saveProfile,
                    onResetAllData = viewModel::resetAllData,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onSelectFilter = viewModel::selectFilter,
                    onAddCategory = viewModel::addCategory,
                    onDeleteCategory = viewModel::deleteCategory,
                    onSaveNote = viewModel::saveNote,
                    onDeleteNote = viewModel::deleteNote
                )
            }
        }
    }
}
