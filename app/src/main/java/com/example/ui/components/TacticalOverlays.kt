package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CombatScenario
import com.example.model.HudTelemetry
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedBunker
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalSilver
import com.example.ui.theme.TitaniumWhite

@Composable
fun CombatTopStatusStrip(
    telemetry: HudTelemetry,
    scenario: CombatScenario,
    showFps: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xAA0B0F14))
                .border(1.dp, Color(0x4494A3B8), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            if (scenario == CombatScenario.WAVE_SURVIVAL) {
                MetricItem("WAVE", "${telemetry.wave}", TacticalAmber)
                MetricItem("HOSTILES", "${telemetry.enemiesAlive}", CrimsonAlert)
            } else {
                MetricItem("RANGE", "${telemetry.enemiesAlive}", RadarEmerald)
            }
            MetricItem("KILLS", "${telemetry.kills}", TitaniumWhite)
            MetricItem("SCORE", "${telemetry.score}", RadarEmerald)
        }

        if (showFps) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${telemetry.fps} FPS • TRACERS:${telemetry.pooledTracersActive} SPARKS:${telemetry.pooledSparksActive}",
                style = MaterialTheme.typography.labelSmall,
                color = RadarEmerald.copy(alpha = 0.9f),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0x880B0F14))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun MetricItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TacticalSilver)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
fun WeaponAndHealthHudCard(
    telemetry: HudTelemetry,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .widthIn(min = 190.dp, max = 250.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xB80B0F14))
            .border(1.dp, SteelBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Health Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("HP ${telemetry.hp}", style = MaterialTheme.typography.labelMedium, color = if (telemetry.hp <= 30) CrimsonAlert else TitaniumWhite)
            Text(
                text = telemetry.stance.name,
                style = MaterialTheme.typography.labelSmall,
                color = if (telemetry.isSprinting) RadarEmerald else TacticalAmber
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (telemetry.hp.toFloat() / telemetry.maxHp).coerceIn(0f, 1f) },
            color = if (telemetry.hp <= 30) CrimsonAlert else RadarEmerald,
            trackColor = Color(0xFF1E293B),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )

        Spacer(modifier = Modifier.height(7.dp))

        // Ammo & Reload progress
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "M416 AR",
                style = MaterialTheme.typography.labelSmall,
                color = TacticalSilver
            )
            if (telemetry.isReloading) {
                Text(
                    text = "RELOADING...",
                    style = MaterialTheme.typography.labelMedium,
                    color = TacticalAmber
                )
            } else {
                Text(
                    text = "${telemetry.ammoInMag} / ${telemetry.reserveAmmo}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (telemetry.ammoInMag <= 6) CrimsonAlert else TacticalAmber
                )
            }
        }
        if (telemetry.isReloading) {
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { telemetry.reloadProgress },
                color = TacticalAmber,
                trackColor = Color(0xFF1E293B),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
fun CombatModalOverlay(
    isGameOver: Boolean,
    score: Int,
    kills: Int,
    wave: Int,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB070A0E))
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(ElevatedBunker)
                .border(1.5.dp, if (isGameOver) CrimsonAlert else SteelBorder, RoundedCornerShape(18.dp))
                .padding(22.dp)
        ) {
            Text(
                text = if (isGameOver) stringResource(R.string.game_over_title) else "COMBAT PAUSED",
                style = MaterialTheme.typography.headlineMedium,
                color = if (isGameOver) CrimsonAlert else TitaniumWhite
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianVoid)
                    .padding(12.dp)
            ) {
                MetricItem("WAVE", "$wave", TacticalAmber)
                MetricItem("KILLS", "$kills", TitaniumWhite)
                MetricItem("SCORE", "$score", RadarEmerald)
            }
            Spacer(modifier = Modifier.height(18.dp))

            if (!isGameOver) {
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = ObsidianVoid),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("resume_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.hud_resume), style = MaterialTheme.typography.labelLarge)
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Button(
                onClick = onRestart,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isGameOver) TacticalAmber else RadarEmerald,
                    contentColor = ObsidianVoid
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("restart_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.hud_restart), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onExit,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("exit_lobby_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = TacticalSilver, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.hud_exit), style = MaterialTheme.typography.labelLarge, color = TitaniumWhite)
            }
        }
    }
}
