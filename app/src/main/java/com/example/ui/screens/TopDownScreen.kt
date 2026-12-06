package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.TacticalAudioEngine
import com.example.engine2d.TopDownArenaCanvas
import com.example.engine2d.TopDownInputBridge
import com.example.engine2d.TopDownSimulation
import com.example.model.CombatScenario
import com.example.model.HudTelemetry
import com.example.model.PlayerSettings
import com.example.ui.components.CombatModalOverlay
import com.example.ui.components.CombatTopStatusStrip
import com.example.ui.components.TacticalFireButton
import com.example.ui.components.TacticalHudPillButton
import com.example.ui.components.TacticalRadarMinimap
import com.example.ui.components.VirtualJoystick
import com.example.ui.components.WeaponAndHealthHudCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.TacticalAmber

@Composable
fun TopDownScreen(
    scenario: CombatScenario,
    settings: PlayerSettings,
    audioEngine: TacticalAudioEngine,
    onScoreFinalized: (Int) -> Unit,
    onExitToLobby: () -> Unit
) {
    val inputBridge = remember { TopDownInputBridge() }
    var telemetry by remember { mutableStateOf(HudTelemetry()) }
    var isPaused by remember { mutableStateOf(false) }
    var isAds by remember { mutableStateOf(false) }

    val simulation = remember(scenario) {
        TopDownSimulation(
            input = inputBridge,
            audio = audioEngine,
            scenario = scenario,
            onTelemetry = { telemetry = it },
            onScoreFinalized = onScoreFinalized
        )
    }

    LaunchedEffect(settings) {
        simulation.settings = settings
        audioEngine.enabled = settings.soundEnabled
    }

    LaunchedEffect(isPaused) {
        inputBridge.isPaused = isPaused
    }

    BackHandler {
        if (telemetry.isGameOver) {
            onExitToLobby()
        } else {
            isPaused = !isPaused
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        TopDownArenaCanvas(
            simulation = simulation,
            inputBridge = inputBridge,
            modifier = Modifier.fillMaxSize()
        )

        if (telemetry.damageFlashAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CrimsonAlert.copy(alpha = telemetry.damageFlashAlpha * 0.30f))
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
            ) {
                TacticalRadarMinimap(blips = telemetry.radarBlips)
                CombatTopStatusStrip(
                    telemetry = telemetry,
                    scenario = scenario,
                    showFps = settings.showFps
                )
                TacticalHudPillButton(
                    label = "",
                    icon = Icons.Default.Pause,
                    testTag = "topdown_pause_button",
                    onClick = { isPaused = true }
                )
            }

            // Bottom Left: Movement Stick
            VirtualJoystick(
                onMove = { mx, my ->
                    inputBridge.moveX = mx
                    inputBridge.moveY = my
                },
                label = "MOVE",
                testTag = "topdown_move_joystick",
                modifier = Modifier.align(Alignment.BottomStart)
            )

            // Bottom Center: Health & Ammo
            WeaponAndHealthHudCard(
                telemetry = telemetry,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
            )

            // Bottom Right: Aim Stick + ADS/Reload/Fire
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.align(Alignment.BottomEnd)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalHudPillButton(
                        label = stringResource(R.string.hud_ads),
                        icon = Icons.Default.CenterFocusStrong,
                        active = isAds,
                        activeColor = TacticalAmber,
                        testTag = "topdown_ads_button",
                        onClick = {
                            isAds = !isAds
                            inputBridge.isAds = isAds
                        }
                    )
                    TacticalHudPillButton(
                        label = stringResource(R.string.hud_reload),
                        icon = Icons.Default.Refresh,
                        active = telemetry.isReloading,
                        activeColor = RadarEmerald,
                        testTag = "topdown_reload_button",
                        onClick = { inputBridge.triggerReload() }
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VirtualJoystick(
                        onMove = { ax, ay ->
                            inputBridge.aimX = ax
                            inputBridge.aimY = ay
                            inputBridge.aimStickActive = (ax * ax + ay * ay) > 0.04f
                        },
                        size = 112.dp,
                        accentColor = CrimsonAlert,
                        label = "AIM",
                        testTag = "topdown_aim_joystick"
                    )
                    TacticalFireButton(
                        isFiring = telemetry.isFiring,
                        onFiringChanged = { inputBridge.isFiring = it }
                    )
                }
            }
        }

        if (isPaused || telemetry.isGameOver) {
            CombatModalOverlay(
                isGameOver = telemetry.isGameOver,
                score = telemetry.score,
                kills = telemetry.kills,
                wave = telemetry.wave,
                onResume = { isPaused = false },
                onRestart = {
                    isPaused = false
                    isAds = false
                    inputBridge.isAds = false
                    simulation.reset()
                },
                onExit = onExitToLobby
            )
        }
    }
}
