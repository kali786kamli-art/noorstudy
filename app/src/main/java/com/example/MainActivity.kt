package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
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

            SideEffect {
                val barStyle = if (uiState.lightMode) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            NoorStudyTheme(lightMode = uiState.lightMode) {
                NoorStudyApp(
                    uiState = uiState,
                    messages = viewModel.messages,
                    onSelectTab = viewModel::selectTab,
                    onSaveCountdown = viewModel::updateCountdown,
                    onRingStudyBell = viewModel::ringStudyBell,
                    onSelectFilter = viewModel::selectFilter,
                    onAddCategory = viewModel::addCategory,
                    onAddNote = viewModel::addNote,
                    onDeleteNote = viewModel::deleteNote,
                    onSaveProfile = viewModel::saveProfile,
                    onToggleSound = viewModel::setSoundEnabled,
                    onToggleLightMode = viewModel::setLightMode,
                    onResetAllData = viewModel::resetAllData
                )
            }
        }
    }
}
