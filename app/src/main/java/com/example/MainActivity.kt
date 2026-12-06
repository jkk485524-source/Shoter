package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ScreenRoute
import com.example.ui.screens.Arena3dScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.TopDownScreen
import com.example.ui.theme.StrikeZoneTheme
import com.example.viewmodel.StrikeZoneViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            StrikeZoneTheme {
                val viewModel: StrikeZoneViewModel = viewModel()
                val route by viewModel.currentRoute.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val scenario by viewModel.selectedScenario.collectAsStateWithLifecycle()

                when (route) {
                    ScreenRoute.LOBBY -> LobbyScreen(
                        settings = settings,
                        selectedScenario = scenario,
                        onSelectScenario = viewModel::selectScenario,
                        onDeploy3d = viewModel::deploy3dArena,
                        onDeployTopDown = viewModel::deployTopDown,
                        onUpdateSensitivity = viewModel::updateSensitivity,
                        onUpdateShowFps = viewModel::updateShowFps,
                        onUpdateSoundEnabled = viewModel::updateSoundEnabled,
                        onUpdateAutoSprint = viewModel::updateAutoSprint
                    )
                    ScreenRoute.ARENA_3D -> Arena3dScreen(
                        scenario = scenario,
                        settings = settings,
                        audioEngine = viewModel.audioEngine,
                        onScoreFinalized = viewModel::record3dScore,
                        onExitToLobby = viewModel::returnToLobby
                    )
                    ScreenRoute.TOPDOWN_BLITZ -> TopDownScreen(
                        scenario = scenario,
                        settings = settings,
                        audioEngine = viewModel.audioEngine,
                        onScoreFinalized = viewModel::recordTopDownScore,
                        onExitToLobby = viewModel::returnToLobby
                    )
                }
            }
        }
    }
}
