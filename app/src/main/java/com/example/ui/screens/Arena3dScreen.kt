package com.example.ui.screens

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.audio.TacticalAudioEngine
import com.example.engine3d.TacticalGlRenderer
import com.example.engine3d.TacticalInputBridge
import com.example.model.CameraPerspective
import com.example.model.CombatScenario
import com.example.model.HudTelemetry
import com.example.model.PlayerSettings
import com.example.ui.components.CombatModalOverlay
import com.example.ui.components.CombatTopStatusStrip
import com.example.ui.components.EnemyHealthBarsOverlay
import com.example.ui.components.TacticalCrosshairOverlay
import com.example.ui.components.TacticalFireButton
import com.example.ui.components.TacticalHudPillButton
import com.example.ui.components.TacticalRadarMinimap
import com.example.ui.components.TouchLookSurface
import com.example.ui.components.VirtualJoystick
import com.example.ui.components.WeaponAndHealthHudCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.TacticalAmber

@Composable
fun Arena3dScreen(
    scenario: CombatScenario,
    settings: PlayerSettings,
    audioEngine: TacticalAudioEngine,
    onScoreFinalized: (Int) -> Unit,
    onExitToLobby: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val inputBridge = remember { TacticalInputBridge() }
    var telemetry by remember { mutableStateOf(HudTelemetry()) }
    var isPaused by remember { mutableStateOf(false) }
    var isAds by remember { mutableStateOf(false) }
    var isCrouching by remember { mutableStateOf(false) }
    var perspective by remember { mutableStateOf(CameraPerspective.TPP) }

    val renderer = remember(scenario) {
        TacticalGlRenderer(
            inputBridge = inputBridge,
            audioEngine = audioEngine,
            scenario = scenario,
            onTelemetryUpdate = { snapshot -> telemetry = snapshot },
            onScoreFinalized = onScoreFinalized
        )
    }

    LaunchedEffect(settings) {
        renderer.settings = settings
        audioEngine.enabled = settings.soundEnabled
    }

    LaunchedEffect(isPaused) {
        inputBridge.isPaused = isPaused
        if (isPaused) inputBridge.resetInputs()
    }

    val glSurfaceView = remember(renderer) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glSurfaceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glSurfaceView.onResume()
                Lifecycle.Event.ON_PAUSE -> glSurfaceView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glSurfaceView.onPause()
        }
    }

    BackHandler {
        if (telemetry.isGameOver) {
            onExitToLobby()
        } else {
            isPaused = !isPaused
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. 90 FPS OpenGL ES 3D Viewport
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Projected 3D Enemy Health Bars
        EnemyHealthBarsOverlay(markers = telemetry.enemyMarkers)

        // 3. Damage Vignette Flash
        if (telemetry.damageFlashAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CrimsonAlert.copy(alpha = telemetry.damageFlashAlpha * 0.35f))
            )
        }

        // 4. Dynamic Crosshair & Hit Marker
        TacticalCrosshairOverlay(
            spreadDp = telemetry.crosshairSpreadDp,
            isAds = isAds,
            hitMarkerAlpha = telemetry.hitMarkerAlpha,
            hitMarkerKill = telemetry.hitMarkerKill
        )

        // 5. Right-side Invisible Look Drag Pad
        TouchLookSurface(
            onLookDelta = { dx, dy -> inputBridge.addLookDelta(dx, dy) },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.55f)
                .fillMaxHeight()
        )

        // 6. Tactical HUD Controls inside safeDrawing insets
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Top Row: Radar | Wave & Score | TPP/FPP & Pause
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

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TacticalHudPillButton(
                            label = if (perspective == CameraPerspective.TPP) stringResource(R.string.hud_tpp) else stringResource(R.string.hud_fpp),
                            icon = Icons.Default.Visibility,
                            active = perspective == CameraPerspective.FPP,
                            activeColor = RadarEmerald,
                            testTag = "perspective_toggle_button",
                            onClick = {
                                perspective = if (perspective == CameraPerspective.TPP) CameraPerspective.FPP else CameraPerspective.TPP
                                inputBridge.perspective = perspective
                            }
                        )
                        TacticalHudPillButton(
                            label = "",
                            icon = Icons.Default.Pause,
                            testTag = "pause_button",
                            onClick = { isPaused = true }
                        )
                    }
                }
            }

            // Bottom Left: Virtual Movement Joystick + Crouch Toggle
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                VirtualJoystick(
                    onMove = { mx, my ->
                        inputBridge.moveX = mx
                        inputBridge.moveY = my
                    },
                    label = "SPRINT",
                    testTag = "move_joystick"
                )

                TacticalHudPillButton(
                    label = stringResource(R.string.hud_crouch),
                    icon = Icons.Default.ArrowDownward,
                    active = isCrouching,
                    activeColor = TacticalAmber,
                    testTag = "crouch_button",
                    onClick = {
                        isCrouching = !isCrouching
                        inputBridge.isCrouching = isCrouching
                    },
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            // Bottom Center: Health & Weapon Card
            WeaponAndHealthHudCard(
                telemetry = telemetry,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
            )

            // Bottom Right: ADS, Jump, Reload, and Primary Fire Button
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
                        testTag = "ads_button",
                        onClick = {
                            isAds = !isAds
                            inputBridge.isAds = isAds
                        }
                    )
                    TacticalHudPillButton(
                        label = stringResource(R.string.hud_jump),
                        icon = Icons.Default.ArrowUpward,
                        testTag = "jump_button",
                        onClick = { inputBridge.triggerJump() }
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TacticalHudPillButton(
                        label = stringResource(R.string.hud_reload),
                        icon = Icons.Default.Refresh,
                        active = telemetry.isReloading,
                        activeColor = RadarEmerald,
                        testTag = "reload_button",
                        onClick = { inputBridge.triggerReload() }
                    )
                    TacticalFireButton(
                        isFiring = telemetry.isFiring,
                        onFiringChanged = { firing -> inputBridge.isFiring = firing },
                        onDragLook = { dx, dy -> inputBridge.addLookDelta(dx, dy) }
                    )
                }
            }
        }

        // 7. Pause / Game Over Modal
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
                    isCrouching = false
                    inputBridge.isAds = false
                    inputBridge.isCrouching = false
                    renderer.requestRestart()
                },
                onExit = onExitToLobby
            )
        }
    }
}
