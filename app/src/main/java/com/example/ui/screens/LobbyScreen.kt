package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CombatScenario
import com.example.model.PlayerSettings
import com.example.ui.theme.ElevatedBunker
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalSilver
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TitaniumWhite
import java.util.Locale

@Composable
fun LobbyScreen(
    settings: PlayerSettings,
    selectedScenario: CombatScenario,
    onSelectScenario: (CombatScenario) -> Unit,
    onDeploy3d: () -> Unit,
    onDeployTopDown: () -> Unit,
    onUpdateSensitivity: (Float) -> Unit,
    onUpdateShowFps: (Boolean) -> Unit,
    onUpdateSoundEnabled: (Boolean) -> Unit,
    onUpdateAutoSprint: (Boolean) -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianVoid, TacticalSlate, ObsidianVoid)
                )
            )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier.widthIn(max = 820.dp)
            ) {
                // Top Header Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = "STRIKEZONE",
                            style = MaterialTheme.typography.displaySmall,
                            color = TitaniumWhite
                        )
                        Text(
                            text = stringResource(R.string.lobby_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalAmber
                        )
                    }
                    IconButton(
                        onClick = { showSettings = true },
                        modifier = Modifier
                            .testTag("settings_button")
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElevatedBunker)
                            .border(1.dp, SteelBorder, RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Tactical Settings",
                            tint = TitaniumWhite
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tactical Compound Hero Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, SteelBorder, RoundedCornerShape(16.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_arena_banner_1796525116302),
                        contentDescription = "Tactical Compound Arena",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x220B0F14), Color(0xDD0B0F14))
                                )
                            )
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = null,
                                    tint = RadarEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "90 FPS POOLED ENGINE • M416 RAYCAST AR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RadarEmerald
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "COMPOUND DEPLOYMENT",
                                style = MaterialTheme.typography.titleLarge,
                                color = TitaniumWhite
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Scenario Selector (Wave Survival vs Target Range)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ScenarioChip(
                        title = stringResource(R.string.scenario_wave_survival),
                        subtitle = "Hostile bots + waves",
                        icon = Icons.Default.Shield,
                        selected = selectedScenario == CombatScenario.WAVE_SURVIVAL,
                        testTag = "scenario_wave_survival",
                        onClick = { onSelectScenario(CombatScenario.WAVE_SURVIVAL) },
                        modifier = Modifier.weight(1f)
                    )
                    ScenarioChip(
                        title = stringResource(R.string.scenario_training_range),
                        subtitle = "Dummies + strafing targets",
                        icon = Icons.Default.GpsFixed,
                        selected = selectedScenario == CombatScenario.TARGET_RANGE,
                        testTag = "scenario_target_range",
                        onClick = { onSelectScenario(CombatScenario.TARGET_RANGE) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Mode Cards (Adaptive Row on Wide Screens, Column on Compact)
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isWide = maxWidth >= 600.dp
                    if (isWide) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ModeDeployCard(
                                title = stringResource(R.string.mode_3d_title),
                                badge = "TPP / FPP • ADS • JUMP / CROUCH",
                                description = stringResource(R.string.mode_3d_desc),
                                bestScore = settings.best3dScore,
                                buttonLabel = stringResource(R.string.deploy_3d_button),
                                icon = Icons.Default.ViewInAr,
                                accentColor = TacticalAmber,
                                testTag = "deploy_3d_button",
                                onDeploy = onDeploy3d,
                                modifier = Modifier.weight(1f)
                            )
                            ModeDeployCard(
                                title = stringResource(R.string.mode_topdown_title),
                                badge = "TWIN-STICK • WASD • CANVAS",
                                description = stringResource(R.string.mode_topdown_desc),
                                bestScore = settings.bestTopDownScore,
                                buttonLabel = stringResource(R.string.deploy_topdown_button),
                                icon = Icons.Default.Bolt,
                                accentColor = RadarEmerald,
                                testTag = "deploy_topdown_button",
                                onDeploy = onDeployTopDown,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            ModeDeployCard(
                                title = stringResource(R.string.mode_3d_title),
                                badge = "TPP / FPP • ADS • JUMP / CROUCH",
                                description = stringResource(R.string.mode_3d_desc),
                                bestScore = settings.best3dScore,
                                buttonLabel = stringResource(R.string.deploy_3d_button),
                                icon = Icons.Default.ViewInAr,
                                accentColor = TacticalAmber,
                                testTag = "deploy_3d_button",
                                onDeploy = onDeploy3d,
                                modifier = Modifier.fillMaxWidth()
                            )
                            ModeDeployCard(
                                title = stringResource(R.string.mode_topdown_title),
                                badge = "TWIN-STICK • WASD • CANVAS",
                                description = stringResource(R.string.mode_topdown_desc),
                                bestScore = settings.bestTopDownScore,
                                buttonLabel = stringResource(R.string.deploy_topdown_button),
                                icon = Icons.Default.Bolt,
                                accentColor = RadarEmerald,
                                testTag = "deploy_topdown_button",
                                onDeploy = onDeployTopDown,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        TacticalSettingsDialog(
            settings = settings,
            onDismiss = { showSettings = false },
            onUpdateSensitivity = onUpdateSensitivity,
            onUpdateShowFps = onUpdateShowFps,
            onUpdateSoundEnabled = onUpdateSoundEnabled,
            onUpdateAutoSprint = onUpdateAutoSprint
        )
    }
}

@Composable
private fun ScenarioChip(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) TacticalAmber.copy(alpha = 0.16f) else ElevatedBunker
    val border = if (selected) TacticalAmber else SteelBorder
    Column(
        modifier = modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.5.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) TacticalAmber else TacticalSilver,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TitaniumWhite
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TacticalSilver
        )
    }
}

@Composable
private fun ModeDeployCard(
    title: String,
    badge: String,
    description: String,
    bestScore: Int,
    buttonLabel: String,
    icon: ImageVector,
    accentColor: Color,
    testTag: String,
    onDeploy: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedBunker),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.border(1.dp, SteelBorder, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accentColor
                        )
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = TitaniumWhite
                        )
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                }
                if (bestScore > 0) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "BEST",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalSilver
                        )
                        Text(
                            text = "$bestScore",
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TacticalSilver
            )
            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onDeploy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = ObsidianVoid
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun TacticalSettingsDialog(
    settings: PlayerSettings,
    onDismiss: () -> Unit,
    onUpdateSensitivity: (Float) -> Unit,
    onUpdateShowFps: (Boolean) -> Unit,
    onUpdateSoundEnabled: (Boolean) -> Unit,
    onUpdateAutoSprint: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedBunker,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = null, tint = TacticalAmber)
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TitaniumWhite
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Aim Sensitivity", style = MaterialTheme.typography.bodyLarge, color = TitaniumWhite)
                        Text(
                            text = String.format(Locale.US, "%.1fx", settings.aimSensitivity),
                            style = MaterialTheme.typography.labelMedium,
                            color = TacticalAmber
                        )
                    }
                    Slider(
                        value = settings.aimSensitivity,
                        onValueChange = onUpdateSensitivity,
                        valueRange = 0.4f..2.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = TacticalAmber,
                            activeTrackColor = TacticalAmber
                        )
                    )
                }

                SettingSwitchRow(
                    title = "Auto-Sprint (Outer Stick)",
                    checked = settings.autoSprint,
                    onCheckedChange = onUpdateAutoSprint
                )
                SettingSwitchRow(
                    title = "Show FPS & Pool Telemetry",
                    checked = settings.showFps,
                    onCheckedChange = onUpdateShowFps
                )
                SettingSwitchRow(
                    title = "Tactical Sound FX",
                    checked = settings.soundEnabled,
                    onCheckedChange = onUpdateSoundEnabled
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("DONE", style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
            }
        }
    )
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = TitaniumWhite)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = TacticalAmber
            )
        )
    }
}
