package com.example.engine2d

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.example.audio.TacticalAudioEngine
import com.example.model.CombatScenario
import com.example.model.HudTelemetry
import com.example.model.PlayerSettings
import com.example.model.RadarBlip
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class TopDownInputBridge {
    @Volatile var moveX = 0f
    @Volatile var moveY = 0f // +1 up (north), -1 down (south)
    @Volatile var aimX = 0f
    @Volatile var aimY = 0f
    @Volatile var aimStickActive = false
    @Volatile var isFiring = false
    @Volatile var isAds = false
    @Volatile var isSprinting = false
    @Volatile var isPaused = false
    @Volatile private var pendingReload = false

    // Optional WASD hardware keyboard support
    @Volatile var keyW = false
    @Volatile var keyA = false
    @Volatile var keyS = false
    @Volatile var keyD = false

    fun triggerReload() {
        pendingReload = true
    }

    fun consumeReload(): Boolean {
        if (!pendingReload) return false
        pendingReload = false
        return true
    }
}

private data class RectCover(
    val x: Float, val y: Float,
    val w: Float, val h: Float,
    val color: Color,
    val accent: Color
)

private class Bot2D {
    var active = false
    var x = 0f; var y = 0f
    var angleRad = 0f
    var hp = 100f; var maxHp = 100f
    var speed = 135f
    var strafeDir = 1f
    var strafeTimer = 0f
    var fireCooldown = 1.2f
    var hitFlash = 0f
    var muzzleFlash = 0f
    var isDummy = false
    var respawnTimer = 0f
    var homeX = 0f; var homeY = 0f
}

private class Tracer2D {
    var active = false
    var x0 = 0f; var y0 = 0f
    var x1 = 0f; var y1 = 0f
    var life = 0f; var maxLife = 0.08f
    var isEnemy = false
}

private class Spark2D {
    var active = false
    var x = 0f; var y = 0f
    var vx = 0f; var vy = 0f
    var life = 0f; var maxLife = 0.25f
    var color = Color(0xFFF59E0B)
    var radius = 3.5f
}

class TopDownSimulation(
    private val input: TopDownInputBridge,
    private val audio: TacticalAudioEngine,
    private val scenario: CombatScenario,
    private val onTelemetry: (HudTelemetry) -> Unit,
    private val onScoreFinalized: (Int) -> Unit
) {
    var settings = PlayerSettings()
    val worldWidth = 1400f
    val worldHeight = 1400f

    private val rng = Random(777)
    private val covers = listOf(
        RectCover(320f, 320f, 180f, 70f, Color(0xFF2D4635), Color(0xFF42634C)),
        RectCover(900f, 320f, 180f, 70f, Color(0xFF6B2D28), Color(0xFF8C3E37)),
        RectCover(320f, 980f, 180f, 70f, Color(0xFF33475B), Color(0xFF4A647E)),
        RectCover(900f, 980f, 180f, 70f, Color(0xFF664829), Color(0xFF87623B)),
        RectCover(620f, 520f, 160f, 44f, Color(0xFF475569), Color(0xFF64748B)),
        RectCover(620f, 836f, 160f, 44f, Color(0xFF475569), Color(0xFF64748B)),
        RectCover(450f, 640f, 55f, 120f, Color(0xFF5C472D), Color(0xFF7B603F)),
        RectCover(895f, 640f, 55f, 120f, Color(0xFF5C472D), Color(0xFF7B603F))
    )

    private val bots = Array(20) { Bot2D() }
    private val tracers = Array(40) { Tracer2D() }
    private val sparks = Array(90) { Spark2D() }
    private var tracerCursor = 0
    private var sparkCursor = 0

    var playerX = 700f
    var playerY = 700f
    var playerAngleRad = -PI.toFloat() / 2f
    var hp = 100
    val maxHp = 100
    var ammoInMag = 30
    val magCapacity = 30
    var reserveAmmo = 180
    var isReloading = false
    var reloadTimer = 0f
    private val reloadDuration = 1.45f
    var fireCooldown = 0f
    var recoilSpreadRad = 0f
    var muzzleFlashTimer = 0f

    var wave = 1
    var score = 0
    var kills = 0
    var isGameOver = false
    var hitMarkerAlpha = 0f
    var hitMarkerKill = false
    var damageFlashAlpha = 0f

    private var fpsAccum = 0f
    private var fpsFrames = 0
    private var currentFps = 90
    private var hudTimer = 0f
    private val radarScratch = ArrayList<RadarBlip>(20)

    init {
        reset()
    }

    fun reset() {
        playerX = 700f
        playerY = 700f
        playerAngleRad = -PI.toFloat() / 2f
        hp = maxHp
        ammoInMag = magCapacity
        reserveAmmo = 180
        isReloading = false
        reloadTimer = 0f
        fireCooldown = 0f
        recoilSpreadRad = 0f
        muzzleFlashTimer = 0f
        wave = 1
        score = 0
        kills = 0
        isGameOver = false
        hitMarkerAlpha = 0f
        damageFlashAlpha = 0f
        for (t in tracers) t.active = false
        for (s in sparks) s.active = false
        spawnWave(wave)
    }

    private fun spawnWave(w: Int) {
        for (b in bots) b.active = false
        if (scenario == CombatScenario.TARGET_RANGE) {
            val positions = arrayOf(
                Triple(520f, 220f, false),
                Triple(700f, 190f, true),
                Triple(880f, 220f, false),
                Triple(220f, 650f, true),
                Triple(1180f, 650f, true),
                Triple(520f, 1180f, false),
                Triple(880f, 1180f, false)
            )
            for (i in positions.indices) {
                val (bx, by, moving) = positions[i]
                val b = bots[i]
                b.active = true
                b.x = bx; b.y = by
                b.homeX = bx; b.homeY = by
                b.hp = 100f; b.maxHp = 100f
                b.isDummy = !moving
                b.speed = if (moving) 115f else 0f
                b.strafeDir = if (i % 2 == 0) 1f else -1f
                b.hitFlash = 0f
            }
        } else {
            val count = (4 + w * 2).coerceAtMost(bots.size)
            val maxBotHp = 90f + (w - 1) * 20f
            for (i in 0 until count) {
                val edge = i % 4
                val sx = when (edge) {
                    0 -> 140f + rng.nextFloat() * 1120f
                    1 -> 1260f
                    2 -> 140f + rng.nextFloat() * 1120f
                    else -> 140f
                }
                val sy = when (edge) {
                    0 -> 140f
                    1 -> 140f + rng.nextFloat() * 1120f
                    2 -> 1260f
                    else -> 140f + rng.nextFloat() * 1120f
                }
                val b = bots[i]
                b.active = true
                b.x = sx; b.y = sy
                b.homeX = sx; b.homeY = sy
                b.hp = maxBotHp; b.maxHp = maxBotHp
                b.isDummy = false
                b.speed = 118f + w * 8f
                b.strafeDir = if (i % 2 == 0) 1f else -1f
                b.strafeTimer = 1f + rng.nextFloat() * 1.5f
                b.fireCooldown = 1.0f + rng.nextFloat() * 1.5f
                b.hitFlash = 0f
                b.muzzleFlash = 0f
            }
        }
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        fpsAccum += rawDt
        fpsFrames++
        if (fpsAccum >= 0.4f) {
            currentFps = (fpsFrames / fpsAccum).toInt().coerceIn(1, 144)
            fpsAccum = 0f
            fpsFrames = 0
        }

        if (input.isPaused || isGameOver) {
            input.consumeReload()
            return
        }

        // Combine touch joystick + WASD keyboard
        var mx = input.moveX
        var my = -input.moveY // canvas +Y is down, joystick +Y is up
        if (input.keyA) mx -= 1f
        if (input.keyD) mx += 1f
        if (input.keyW) my -= 1f
        if (input.keyS) my += 1f

        val mag = sqrt(mx * mx + my * my)
        val sprinting = !input.isAds && !input.isFiring && (input.isSprinting || (settings.autoSprint && mag > 0.8f))
        val speed = when {
            input.isAds -> 180f
            sprinting -> 360f
            else -> 265f
        }
        if (mag > 0.05f) {
            val nx = mx / max(1f, mag)
            val ny = my / max(1f, mag)
            val (rx, ry) = resolveCircleObstacles(playerX + nx * speed * dt, playerY + ny * speed * dt, 22f)
            playerX = rx
            playerY = ry
            if (!input.aimStickActive) {
                playerAngleRad = atan2(ny.toDouble(), nx.toDouble()).toFloat()
            }
        }

        if (input.aimStickActive && (input.aimX * input.aimX + input.aimY * input.aimY) > 0.04f) {
            playerAngleRad = atan2((-input.aimY).toDouble(), input.aimX.toDouble()).toFloat()
        }

        recoilSpreadRad = (recoilSpreadRad - dt * 0.24f).coerceAtLeast(0f)
        if (muzzleFlashTimer > 0f) muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (hitMarkerAlpha > 0f) hitMarkerAlpha = (hitMarkerAlpha - dt * 4.5f).coerceAtLeast(0f)
        if (damageFlashAlpha > 0f) damageFlashAlpha = (damageFlashAlpha - dt * 2.8f).coerceAtLeast(0f)

        if (input.consumeReload() && !isReloading && ammoInMag < magCapacity && reserveAmmo > 0) {
            isReloading = true
            reloadTimer = reloadDuration
            audio.playReload()
        }

        if (isReloading) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) {
                isReloading = false
                val needed = magCapacity - ammoInMag
                val take = min(needed, reserveAmmo)
                ammoInMag += take
                if (scenario != CombatScenario.TARGET_RANGE) reserveAmmo -= take
            }
        }

        if (fireCooldown > 0f) fireCooldown -= dt
        val shouldFire = input.isFiring || (input.aimStickActive && sqrt(input.aimX * input.aimX + input.aimY * input.aimY) > 0.72f)
        if (shouldFire && !isReloading && fireCooldown <= 0f) {
            if (ammoInMag > 0) {
                fireCooldown = 0.095f
                firePlayerShot(mag > 0.1f)
            } else {
                fireCooldown = 0.35f
                audio.playEmptyClick()
                if (reserveAmmo > 0) {
                    isReloading = true
                    reloadTimer = reloadDuration
                    audio.playReload()
                }
            }
        }

        updateTracersAndSparks(dt)
        updateBots(dt)

        if (scenario == CombatScenario.WAVE_SURVIVAL && countAliveBots() == 0) {
            wave++
            score += wave * 120
            hp = (hp + 25).coerceAtMost(maxHp)
            reserveAmmo = (reserveAmmo + 90).coerceAtMost(240)
            spawnWave(wave)
        }

        hudTimer += dt
        if (hudTimer >= 0.03f) {
            hudTimer = 0f
            publishTelemetry(sprinting)
        }
    }

    private fun firePlayerShot(moving: Boolean) {
        ammoInMag--
        audio.playShot()
        muzzleFlashTimer = 0.045f

        val baseSpread = if (input.isAds) 0.015f else if (moving) 0.08f else 0.04f
        val totalSpread = baseSpread + recoilSpreadRad
        val angle = playerAngleRad + (rng.nextFloat() - 0.5f) * totalSpread
        val dx = cos(angle)
        val dy = sin(angle)

        val muzzleX = playerX + dx * 28f
        val muzzleY = playerY + dy * 28f

        var hitDist = raycastCovers(muzzleX, muzzleY, dx, dy, 850f)
        var hitBot: Bot2D? = null
        for (b in bots) {
            if (!b.active) continue
            val t = rayCircleIntersect(muzzleX, muzzleY, dx, dy, b.x, b.y, 22f, hitDist)
            if (t < hitDist) {
                hitDist = t
                hitBot = b
            }
        }

        val endX = muzzleX + dx * hitDist
        val endY = muzzleY + dy * hitDist
        spawnTracer(muzzleX, muzzleY, endX, endY, isEnemy = false)

        if (hitBot != null) {
            hitBot.hp -= 34f
            hitBot.hitFlash = 0.10f
            hitMarkerAlpha = 1f
            hitMarkerKill = hitBot.hp <= 0f
            audio.playHit(false)
            spawnSparks(endX, endY, 6, Color(0xFFEF4444))
            if (hitBot.hp <= 0f) {
                hitBot.active = false
                hitBot.respawnTimer = 2.2f
                kills++
                score += 100
                spawnSparks(hitBot.x, hitBot.y, 12, Color(0xFFF59E0B))
            }
        } else if (hitDist < 840f) {
            spawnSparks(endX, endY, 5, Color(0xFFFBBF24))
        }

        recoilSpreadRad = (recoilSpreadRad + if (input.isAds) 0.018f else 0.036f).coerceAtMost(0.18f)
    }

    private fun updateBots(dt: Float) {
        for (b in bots) {
            if (b.hitFlash > 0f) b.hitFlash = (b.hitFlash - dt).coerceAtLeast(0f)
            if (b.muzzleFlash > 0f) b.muzzleFlash = (b.muzzleFlash - dt).coerceAtLeast(0f)

            if (!b.active) {
                if (scenario == CombatScenario.TARGET_RANGE && b.maxHp > 0f && b.respawnTimer > 0f) {
                    b.respawnTimer -= dt
                    if (b.respawnTimer <= 0f) {
                        b.active = true
                        b.hp = b.maxHp
                        b.x = b.homeX
                        b.y = b.homeY
                    }
                }
                continue
            }

            if (scenario == CombatScenario.TARGET_RANGE) {
                val dx = playerX - b.x
                val dy = playerY - b.y
                b.angleRad = atan2(dy.toDouble(), dx.toDouble()).toFloat()
                if (!b.isDummy && b.speed > 0f) {
                    b.strafeTimer += dt
                    val offset = sin(b.strafeTimer * 1.6f) * 110f
                    val (rx, ry) = resolveCircleObstacles(b.homeX + offset, b.homeY, 21f)
                    b.x = rx; b.y = ry
                }
                continue
            }

            val vx = playerX - b.x
            val vy = playerY - b.y
            val dist = sqrt(vx * vx + vy * vy).coerceAtLeast(1f)
            val dx = vx / dist
            val dy = vy / dist
            b.angleRad = atan2(dy.toDouble(), dx.toDouble()).toFloat()

            b.strafeTimer -= dt
            if (b.strafeTimer <= 0f) {
                b.strafeTimer = 1.2f + rng.nextFloat() * 1.4f
                b.strafeDir = -b.strafeDir
            }

            val forwardFactor = if (dist > 260f) 1f else if (dist < 130f) -0.4f else 0.25f
            val rx = -dy
            val ry = dx
            val mx = (dx * forwardFactor + rx * b.strafeDir * 0.65f) * b.speed * dt
            val my = (dy * forwardFactor + ry * b.strafeDir * 0.65f) * b.speed * dt
            val (nx, ny) = resolveCircleObstacles(b.x + mx, b.y + my, 21f)
            b.x = nx; b.y = ny

            if (!isGameOver && dist < 540f) {
                b.fireCooldown -= dt
                if (b.fireCooldown <= 0f) {
                    b.fireCooldown = 1.0f + rng.nextFloat() * 0.9f
                    val coverHit = raycastCovers(b.x, b.y, dx, dy, dist)
                    if (coverHit >= dist - 8f) {
                        b.muzzleFlash = 0.05f
                        val err = (rng.nextFloat() - 0.5f) * 0.24f
                        val sdx = cos(b.angleRad + err)
                        val sdy = sin(b.angleRad + err)
                        val shotHitCover = raycastCovers(b.x + sdx * 22f, b.y + sdy * 22f, sdx, sdy, 520f)
                        val playerHit = rayCircleIntersect(b.x + sdx * 22f, b.y + sdy * 22f, sdx, sdy, playerX, playerY, 22f, shotHitCover)
                        val finalDist = min(shotHitCover, playerHit)
                        spawnTracer(b.x + sdx * 22f, b.y + sdy * 22f, b.x + sdx * (22f + finalDist), b.y + sdy * (22f + finalDist), isEnemy = true)
                        if (playerHit < shotHitCover) {
                            hp = (hp - 9).coerceAtLeast(0)
                            damageFlashAlpha = 0.65f
                            if (hp <= 0 && !isGameOver) {
                                isGameOver = true
                                onScoreFinalized(score)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateTracersAndSparks(dt: Float) {
        for (t in tracers) {
            if (t.active) {
                t.life -= dt
                if (t.life <= 0f) t.active = false
            }
        }
        for (s in sparks) {
            if (s.active) {
                s.life -= dt
                if (s.life <= 0f) {
                    s.active = false
                } else {
                    s.x += s.vx * dt
                    s.y += s.vy * dt
                    s.vx *= 0.92f
                    s.vy *= 0.92f
                }
            }
        }
    }

    private fun spawnTracer(x0: Float, y0: Float, x1: Float, y1: Float, isEnemy: Boolean) {
        val t = tracers[tracerCursor]
        tracerCursor = (tracerCursor + 1) % tracers.size
        t.active = true
        t.x0 = x0; t.y0 = y0
        t.x1 = x1; t.y1 = y1
        t.life = 0.08f
        t.maxLife = 0.08f
        t.isEnemy = isEnemy
    }

    private fun spawnSparks(x: Float, y: Float, count: Int, color: Color) {
        for (i in 0 until count) {
            val s = sparks[sparkCursor]
            sparkCursor = (sparkCursor + 1) % sparks.size
            val ang = rng.nextFloat() * 2f * PI.toFloat()
            val spd = 90f + rng.nextFloat() * 190f
            s.active = true
            s.x = x; s.y = y
            s.vx = cos(ang) * spd
            s.vy = sin(ang) * spd
            s.life = 0.20f + rng.nextFloat() * 0.14f
            s.maxLife = s.life
            s.color = color
            s.radius = 2.5f + rng.nextFloat() * 2.5f
        }
    }

    private fun resolveCircleObstacles(x: Float, y: Float, radius: Float): Pair<Float, Float> {
        var nx = x.coerceIn(radius + 16f, worldWidth - radius - 16f)
        var ny = y.coerceIn(radius + 16f, worldHeight - radius - 16f)
        for (c in covers) {
            val cx = max(c.x, min(nx, c.x + c.w))
            val cy = max(c.y, min(ny, c.y + c.h))
            val dx = nx - cx
            val dy = ny - cy
            val distSq = dx * dx + dy * dy
            if (distSq < radius * radius) {
                val dist = sqrt(distSq)
                if (dist > 0.001f) {
                    val push = radius - dist
                    nx += (dx / dist) * push
                    ny += (dy / dist) * push
                } else {
                    nx += radius
                }
            }
        }
        return nx to ny
    }

    private fun raycastCovers(ox: Float, oy: Float, dx: Float, dy: Float, maxDist: Float): Float {
        var best = maxDist
        for (c in covers) {
            val t = rayRectIntersect(ox, oy, dx, dy, c.x, c.y, c.x + c.w, c.y + c.h, best)
            if (t < best) best = t
        }
        // Arena outer walls
        if (dx > 1e-5f) best = min(best, (worldWidth - 16f - ox) / dx)
        if (dx < -1e-5f) best = min(best, (16f - ox) / dx)
        if (dy > 1e-5f) best = min(best, (worldHeight - 16f - oy) / dy)
        if (dy < -1e-5f) best = min(best, (16f - oy) / dy)
        return max(0f, best)
    }

    private fun rayRectIntersect(
        ox: Float, oy: Float, dx: Float, dy: Float,
        minX: Float, minY: Float, maxX: Float, maxY: Float, maxDist: Float
    ): Float {
        var tMin = 0f
        var tMax = maxDist
        if (kotlin.math.abs(dx) < 1e-6f) {
            if (ox < minX || ox > maxX) return Float.MAX_VALUE
        } else {
            val inv = 1f / dx
            var t1 = (minX - ox) * inv
            var t2 = (maxX - ox) * inv
            if (t1 > t2) { val t = t1; t1 = t2; t2 = t }
            if (t1 > tMin) tMin = t1
            if (t2 < tMax) tMax = t2
            if (tMin > tMax) return Float.MAX_VALUE
        }
        if (kotlin.math.abs(dy) < 1e-6f) {
            if (oy < minY || oy > maxY) return Float.MAX_VALUE
        } else {
            val inv = 1f / dy
            var t1 = (minY - oy) * inv
            var t2 = (maxY - oy) * inv
            if (t1 > t2) { val t = t1; t1 = t2; t2 = t }
            if (t1 > tMin) tMin = t1
            if (t2 < tMax) tMax = t2
            if (tMin > tMax) return Float.MAX_VALUE
        }
        return if (tMin in 0f..maxDist) tMin else Float.MAX_VALUE
    }

    private fun rayCircleIntersect(
        ox: Float, oy: Float, dx: Float, dy: Float,
        cx: Float, cy: Float, r: Float, maxDist: Float
    ): Float {
        val fx = ox - cx
        val fy = oy - cy
        val b = 2f * (fx * dx + fy * dy)
        val c = fx * fx + fy * fy - r * r
        val disc = b * b - 4f * c
        if (disc < 0f) return Float.MAX_VALUE
        val sqrtD = sqrt(disc)
        val t1 = (-b - sqrtD) * 0.5f
        return if (t1 in 0f..maxDist) t1 else Float.MAX_VALUE
    }

    private fun countAliveBots(): Int {
        var count = 0
        for (b in bots) if (b.active) count++
        return count
    }

    private fun publishTelemetry(sprinting: Boolean) {
        radarScratch.clear()
        for (b in bots) {
            if (!b.active) continue
            val rx = ((b.x - playerX) / 580f).coerceIn(-1f, 1f)
            val rz = ((b.y - playerY) / 580f).coerceIn(-1f, 1f)
            radarScratch.add(RadarBlip(rx, rz, !b.isDummy))
        }
        onTelemetry(
            HudTelemetry(
                hp = hp,
                maxHp = maxHp,
                ammoInMag = ammoInMag,
                magCapacity = magCapacity,
                reserveAmmo = reserveAmmo,
                isReloading = isReloading,
                reloadProgress = if (isReloading) (1f - reloadTimer / reloadDuration).coerceIn(0f, 1f) else 0f,
                isAds = input.isAds,
                isFiring = input.isFiring,
                isSprinting = sprinting,
                wave = wave,
                score = score,
                kills = kills,
                enemiesAlive = countAliveBots(),
                fps = currentFps,
                hitMarkerAlpha = hitMarkerAlpha,
                hitMarkerKill = hitMarkerKill,
                damageFlashAlpha = damageFlashAlpha,
                crosshairSpreadDp = 8f + recoilSpreadRad * 90f,
                isGameOver = isGameOver,
                isPaused = input.isPaused,
                radarBlips = radarScratch.toList()
            )
        )
    }

    fun render(scope: DrawScope) {
        with(scope) {
            val viewW = size.width
            val viewH = size.height
            val camScale = if (input.isAds) 1.16f else 1.0f
            val camX = playerX - (viewW * 0.5f) / camScale
            val camY = playerY - (viewH * 0.5f) / camScale

            // Background tactical asphalt
            drawRect(Color(0xFF111720))

            // Helper to map world -> screen
            fun wx(x: Float) = (x - camX) * camScale
            fun wy(y: Float) = (y - camY) * camScale

            // Floor grid lines
            val gridStep = 100f
            val startX = ((camX / gridStep).toInt() * gridStep).coerceAtLeast(0f)
            val endX = min(worldWidth, camX + viewW / camScale + gridStep)
            var gx = startX
            while (gx <= endX) {
                val sx = wx(gx)
                drawLine(Color(0xFF1B2430), Offset(sx, wy(0f)), Offset(sx, wy(worldHeight)), strokeWidth = 1.5f)
                gx += gridStep
            }
            val startY = ((camY / gridStep).toInt() * gridStep).coerceAtLeast(0f)
            val endY = min(worldHeight, camY + viewH / camScale + gridStep)
            var gy = startY
            while (gy <= endY) {
                val sy = wy(gy)
                drawLine(Color(0xFF1B2430), Offset(wx(0f), sy), Offset(wx(worldWidth), sy), strokeWidth = 1.5f)
                gy += gridStep
            }

            // Perimeter boundary
            drawRect(
                color = Color(0xFF334155),
                topLeft = Offset(wx(16f), wy(16f)),
                size = Size((worldWidth - 32f) * camScale, (worldHeight - 32f) * camScale),
                style = Stroke(width = 8f * camScale)
            )

            // Tactical cover containers & barriers
            for (c in covers) {
                drawRoundRect(
                    color = Color(0x55000000),
                    topLeft = Offset(wx(c.x + 8f), wy(c.y + 8f)),
                    size = Size(c.w * camScale, c.h * camScale),
                    cornerRadius = CornerRadius(6f * camScale)
                )
                drawRoundRect(
                    color = c.color,
                    topLeft = Offset(wx(c.x), wy(c.y)),
                    size = Size(c.w * camScale, c.h * camScale),
                    cornerRadius = CornerRadius(6f * camScale)
                )
                drawRect(
                    color = c.accent,
                    topLeft = Offset(wx(c.x + 6f), wy(c.y + 6f)),
                    size = Size((c.w - 12f) * camScale, 8f * camScale)
                )
            }

            // Sightline laser
            val laserDx = cos(playerAngleRad)
            val laserDy = sin(playerAngleRad)
            val laserLen = raycastCovers(playerX + laserDx * 26f, playerY + laserDy * 26f, laserDx, laserDy, 440f)
            drawLine(
                color = if (input.isAds) Color(0x66F59E0B) else Color(0x33F59E0B),
                start = Offset(wx(playerX + laserDx * 26f), wy(playerY + laserDy * 26f)),
                end = Offset(wx(playerX + laserDx * (26f + laserLen)), wy(playerY + laserDy * (26f + laserLen))),
                strokeWidth = 2f
            )

            // Pooled Bullet Tracers
            for (t in tracers) {
                if (!t.active) continue
                val alpha = (t.life / t.maxLife).coerceIn(0f, 1f)
                val col = if (t.isEnemy) Color(0xFFEF4444).copy(alpha = alpha) else Color(0xFFFBBF24).copy(alpha = alpha)
                drawLine(
                    color = col,
                    start = Offset(wx(t.x0), wy(t.y0)),
                    end = Offset(wx(t.x1), wy(t.y1)),
                    strokeWidth = 4.5f * camScale,
                    cap = StrokeCap.Round
                )
            }

            // Pooled Sparks
            for (s in sparks) {
                if (!s.active) continue
                val alpha = (s.life / s.maxLife).coerceIn(0f, 1f)
                drawCircle(
                    color = s.color.copy(alpha = alpha),
                    radius = s.radius * camScale,
                    center = Offset(wx(s.x), wy(s.y))
                )
            }

            // Enemies + Health Bars
            for (b in bots) {
                if (!b.active) continue
                val bx = wx(b.x)
                val by = wy(b.y)
                val r = 20f * camScale
                val bodyColor = when {
                    b.hitFlash > 0f -> Color.White
                    b.isDummy -> Color(0xFFEA580C)
                    else -> Color(0xFFDC2626)
                }
                drawCircle(Color(0x55000000), radius = r + 3f, center = Offset(bx + 4f, by + 4f))
                rotate(degrees = Math.toDegrees(b.angleRad.toDouble()).toFloat(), pivot = Offset(bx, by)) {
                    drawCircle(bodyColor, radius = r, center = Offset(bx, by))
                    drawRect(
                        color = Color(0xFF1E293B),
                        topLeft = Offset(bx + 4f * camScale, by - 4f * camScale),
                        size = Size(22f * camScale, 8f * camScale)
                    )
                    if (b.muzzleFlash > 0f) {
                        drawCircle(Color(0xFFFBBF24), radius = 9f * camScale, center = Offset(bx + 29f * camScale, by))
                    }
                }
                // Floating overhead health bar
                val barW = 42f * camScale
                val barH = 5f * camScale
                val barX = bx - barW * 0.5f
                val barY = by - r - 12f * camScale
                drawRect(Color(0xAA0B0F14), topLeft = Offset(barX, barY), size = Size(barW, barH))
                drawRect(
                    color = Color(0xFFEF4444),
                    topLeft = Offset(barX, barY),
                    size = Size(barW * (b.hp / b.maxHp).coerceIn(0f, 1f), barH)
                )
            }

            // Player Operator
            val px = wx(playerX)
            val py = wy(playerY)
            val pr = 21f * camScale
            drawCircle(Color(0x55000000), radius = pr + 3f, center = Offset(px + 4f, py + 4f))
            rotate(degrees = Math.toDegrees(playerAngleRad.toDouble()).toFloat(), pivot = Offset(px, py)) {
                drawCircle(Color(0xFF10B981), radius = pr, center = Offset(px, py))
                drawCircle(Color(0xFF064E3B), radius = pr * 0.58f, center = Offset(px, py))
                // Assault rifle barrel
                drawRect(
                    color = Color(0xFFE2E8F0),
                    topLeft = Offset(px + 6f * camScale, py - 3.5f * camScale),
                    size = Size(26f * camScale, 7f * camScale)
                )
                // Muzzle flash
                if (muzzleFlashTimer > 0f) {
                    val flashPath = Path().apply {
                        moveTo(px + 32f * camScale, py)
                        lineTo(px + 48f * camScale, py - 10f * camScale)
                        lineTo(px + 44f * camScale, py)
                        lineTo(px + 48f * camScale, py + 10f * camScale)
                        close()
                    }
                    drawPath(flashPath, color = Color(0xFFFBBF24))
                }
            }
        }
    }
}

@Composable
fun TopDownArenaCanvas(
    simulation: TopDownSimulation,
    inputBridge: TopDownInputBridge,
    modifier: Modifier = Modifier
) {
    var frameTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(simulation) {
        var prevNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            val dt = ((nowNs - prevNs) * 1e-9f).coerceIn(0.001f, 0.05f)
            prevNs = nowNs
            simulation.step(dt)
            frameTick = nowNs
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .focusable()
            .onKeyEvent { event ->
                val down = event.type == KeyEventType.KeyDown
                when (event.key) {
                    Key.W -> { inputBridge.keyW = down; true }
                    Key.A -> { inputBridge.keyA = down; true }
                    Key.S -> { inputBridge.keyS = down; true }
                    Key.D -> { inputBridge.keyD = down; true }
                    Key.R -> { if (down) inputBridge.triggerReload(); true }
                    Key.Spacebar -> { inputBridge.isFiring = down; true }
                    else -> false
                }
            }
    ) {
        // Read frameTick so Compose invalidates draw phase every vsync
        @Suppress("UNUSED_EXPRESSION")
        frameTick
        simulation.render(this)
    }
}
