package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EnemyScreenMarker
import com.example.model.RadarBlip
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TitaniumWhite
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun VirtualJoystick(
    onMove: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 124.dp,
    accentColor: Color = TacticalAmber,
    label: String? = null,
    testTag: String = "virtual_joystick"
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (size * 0.40f).toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isActive by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .testTag(testTag)
            .clip(CircleShape)
            .background(Color(0x550B0F14))
            .border(
                width = 1.5.dp,
                color = if (isActive) accentColor.copy(alpha = 0.85f) else Color(0x44F1F5F9),
                shape = CircleShape
            )
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isActive = true
                        val center = Offset(this.size.width / 2f, this.size.height / 2f)

                        fun updateFromPos(pos: Offset) {
                            val delta = pos - center
                            val dist = sqrt(delta.x * delta.x + delta.y * delta.y)
                            val clamped = if (dist > radiusPx && dist > 0f) {
                                Offset(delta.x / dist * radiusPx, delta.y / dist * radiusPx)
                            } else {
                                delta
                            }
                            knobOffset = clamped
                            val normX = (clamped.x / radiusPx).coerceIn(-1f, 1f)
                            val normY = (-clamped.y / radiusPx).coerceIn(-1f, 1f) // +Y is UP
                            onMove(normX, normY)
                        }

                        updateFromPos(down.position)
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || change.changedToUpIgnoreConsumed()) {
                                break
                            }
                            updateFromPos(change.position)
                            change.consume()
                        }
                        isActive = false
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    }
                }
            }
    ) {
        // Sprint outer ring hint at top
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color(0x22FFFFFF),
                radius = this.size.minDimension * 0.28f,
                style = Stroke(width = 1.5f)
            )
            if (knobOffset.y < -radiusPx * 0.72f) {
                drawArc(
                    color = RadarEmerald,
                    startAngle = -135f,
                    sweepAngle = 90f,
                    useCenter = false,
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }
        }

        if (label != null && !isActive) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0x88F1F5F9),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(46.dp)
                .clip(CircleShape)
                .background(if (isActive) accentColor.copy(alpha = 0.85f) else Color(0xAA1C2532))
                .border(2.dp, TitaniumWhite.copy(alpha = 0.85f), CircleShape)
        )
    }
}

@Composable
fun TouchLookSurface(
    onLookDelta: (dxDeg: Float, dyDeg: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .testTag("touch_look_pad")
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var lastPos = down.position
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || change.changedToUpIgnoreConsumed()) break
                            val delta = change.position - lastPos
                            lastPos = change.position
                            if (delta != Offset.Zero) {
                                // Drag right -> positive yaw, drag up -> positive pitch
                                onLookDelta(delta.x * 0.22f, -delta.y * 0.18f)
                                change.consume()
                            }
                        }
                    }
                }
            }
    )
}

@Composable
fun TacticalFireButton(
    isFiring: Boolean,
    onFiringChanged: (Boolean) -> Unit,
    onDragLook: ((Float, Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(76.dp)
            .testTag("fire_button")
            .clip(CircleShape)
            .background(if (isFiring) CrimsonAlert.copy(alpha = 0.90f) else TacticalAmber.copy(alpha = 0.82f))
            .border(2.5.dp, TitaniumWhite.copy(alpha = 0.9f), CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        onFiringChanged(true)
                        var lastPos = down.position
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || change.changedToUpIgnoreConsumed()) break
                            val delta = change.position - lastPos
                            lastPos = change.position
                            if (onDragLook != null && delta != Offset.Zero) {
                                onDragLook(delta.x * 0.16f, -delta.y * 0.14f)
                            }
                            change.consume()
                        }
                        onFiringChanged(false)
                    }
                }
            }
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(modifier = Modifier.size(26.dp)) {
                val c = center
                drawCircle(ObsidianVoid, radius = 4f, center = c)
                drawCircle(ObsidianVoid, radius = 11f, center = c, style = Stroke(width = 2.5f))
                drawLine(ObsidianVoid, Offset(c.x - 15f, c.y), Offset(c.x - 7f, c.y), strokeWidth = 2.5f)
                drawLine(ObsidianVoid, Offset(c.x + 7f, c.y), Offset(c.x + 15f, c.y), strokeWidth = 2.5f)
                drawLine(ObsidianVoid, Offset(c.x, c.y - 15f), Offset(c.x, c.y - 7f), strokeWidth = 2.5f)
                drawLine(ObsidianVoid, Offset(c.x, c.y + 7f), Offset(c.x, c.y + 15f), strokeWidth = 2.5f)
            }
            Text(
                text = "FIRE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ObsidianVoid
            )
        }
    }
}

@Composable
fun TacticalHudPillButton(
    label: String,
    icon: ImageVector? = null,
    active: Boolean = false,
    activeColor: Color = TacticalAmber,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (active) activeColor.copy(alpha = 0.88f) else Color(0x99141B24)
    val fg = if (active) ObsidianVoid else TitaniumWhite
    val border = if (active) TitaniumWhite.copy(alpha = 0.85f) else Color(0x5594A3B8)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.2.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg
            )
        }
    }
}

@Composable
fun TacticalCrosshairOverlay(
    spreadDp: Float,
    isAds: Boolean,
    hitMarkerAlpha: Float,
    hitMarkerKill: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val gap = spreadDp.dp.toPx()
        val tickLen = if (isAds) 7.dp.toPx() else 9.dp.toPx()
        val lineColor = if (isAds) TacticalAmber else TitaniumWhite

        // Center dot
        drawCircle(
            color = if (isAds) CrimsonAlert else lineColor.copy(alpha = 0.9f),
            radius = if (isAds) 2.5.dp.toPx() else 1.8.dp.toPx(),
            center = Offset(cx, cy)
        )

        // 4 dynamic spread ticks
        val strokeW = 2.dp.toPx()
        drawLine(lineColor, Offset(cx - gap - tickLen, cy), Offset(cx - gap, cy), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(lineColor, Offset(cx + gap, cy), Offset(cx + gap + tickLen, cy), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(lineColor, Offset(cx, cy - gap - tickLen), Offset(cx, cy - gap), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(lineColor, Offset(cx, cy + gap), Offset(cx, cy + gap + tickLen), strokeWidth = strokeW, cap = StrokeCap.Round)

        // Hit-marker X flash
        if (hitMarkerAlpha > 0.02f) {
            val hmColor = (if (hitMarkerKill) CrimsonAlert else TitaniumWhite).copy(alpha = hitMarkerAlpha)
            val inner = 6.dp.toPx()
            val outer = 14.dp.toPx()
            val hmStroke = 2.4.dp.toPx()
            drawLine(hmColor, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), strokeWidth = hmStroke, cap = StrokeCap.Round)
            drawLine(hmColor, Offset(cx + inner, cy - inner), Offset(cx + outer, cy - outer), strokeWidth = hmStroke, cap = StrokeCap.Round)
            drawLine(hmColor, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), strokeWidth = hmStroke, cap = StrokeCap.Round)
            drawLine(hmColor, Offset(cx + inner, cy + inner), Offset(cx + outer, cy + outer), strokeWidth = hmStroke, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun EnemyHealthBarsOverlay(
    markers: List<EnemyScreenMarker>,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxW = constraints.maxWidth.toFloat()
        val maxH = constraints.maxHeight.toFloat()
        val density = LocalDensity.current

        for (m in markers) {
            val px = m.screenX * maxW
            val py = m.screenY * maxH
            val barWidth = (56f - (m.distanceMeters * 0.6f)).coerceIn(30f, 56f)
            val barHalfPx = with(density) { (barWidth * 0.5f).dp.toPx() }
            val yOffsetPx = with(density) { 18.dp.toPx() }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset {
                    IntOffset((px - barHalfPx).roundToInt(), (py - yOffsetPx).roundToInt())
                }
            ) {
                Text(
                    text = "${m.distanceMeters.roundToInt()}m",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = TitaniumWhite.copy(alpha = 0.85f)
                )
                Box(
                    modifier = Modifier
                        .width(barWidth.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xAA0B0F14))
                        .border(0.7.dp, Color(0x66FFFFFF), RoundedCornerShape(3.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .width((barWidth * m.hpFraction).dp)
                            .height(5.dp)
                            .background(
                                if (m.isHitFlashing) TitaniumWhite
                                else if (m.isMovingBot) CrimsonAlert
                                else TacticalAmber
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun TacticalRadarMinimap(
    blips: List<RadarBlip>,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xAA0B0F14))
            .border(1.5.dp, Color(0x6610B981), CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension * 0.5f
            val c = center
            drawCircle(Color(0x2810B981), radius = r * 0.66f, center = c, style = Stroke(1f))
            drawCircle(Color(0x2810B981), radius = r * 0.33f, center = c, style = Stroke(1f))

            // FOV cone upward
            val conePath = Path().apply {
                moveTo(c.x, c.y)
                lineTo(c.x - r * 0.45f, c.y - r * 0.85f)
                lineTo(c.x + r * 0.45f, c.y - r * 0.85f)
                close()
            }
            drawPath(conePath, color = Color(0x1E10B981))

            // Player center chevron
            drawCircle(RadarEmerald, radius = 3.5.dp.toPx(), center = c)

            // Enemy blips
            for (b in blips) {
                val bx = c.x + b.relX * (r * 0.88f)
                val by = c.y + b.relZ * (r * 0.88f)
                drawCircle(
                    color = if (b.isMovingBot) CrimsonAlert else TacticalAmber,
                    radius = 2.8.dp.toPx(),
                    center = Offset(bx, by)
                )
            }
        }
    }
}
