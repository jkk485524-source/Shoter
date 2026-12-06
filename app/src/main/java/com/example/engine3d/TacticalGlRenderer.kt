package com.example.engine3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.audio.TacticalAudioEngine
import com.example.model.CameraPerspective
import com.example.model.CombatScenario
import com.example.model.EnemyScreenMarker
import com.example.model.HudTelemetry
import com.example.model.MovementStance
import com.example.model.PlayerSettings
import com.example.model.RadarBlip
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Thread-safe input bridge written by Jetpack Compose touch gestures
 * and read at 90+ FPS on the GL rendering thread without allocations.
 */
class TacticalInputBridge {
    @Volatile var moveX = 0f
    @Volatile var moveY = 0f // +1 forward, -1 backward
    @Volatile var isSprinting = false
    @Volatile var isCrouching = false
    @Volatile var isAds = false
    @Volatile var isFiring = false
    @Volatile var perspective = CameraPerspective.TPP
    @Volatile var isPaused = false

    @Volatile private var pendingYawDelta = 0f
    @Volatile private var pendingPitchDelta = 0f
    @Volatile private var pendingJump = false
    @Volatile private var pendingReload = false

    private val lock = Any()

    fun addLookDelta(dxDeg: Float, dyDeg: Float) {
        synchronized(lock) {
            pendingYawDelta += dxDeg
            pendingPitchDelta += dyDeg
        }
    }

    fun consumeLookDelta(out: FloatArray) {
        synchronized(lock) {
            out[0] = pendingYawDelta
            out[1] = pendingPitchDelta
            pendingYawDelta = 0f
            pendingPitchDelta = 0f
        }
    }

    fun triggerJump() {
        pendingJump = true
    }

    fun consumeJump(): Boolean {
        if (!pendingJump) return false
        pendingJump = false
        return true
    }

    fun triggerReload() {
        pendingReload = true
    }

    fun consumeReload(): Boolean {
        if (!pendingReload) return false
        pendingReload = false
        return true
    }

    fun resetInputs() {
        moveX = 0f
        moveY = 0f
        isFiring = false
        isAds = false
        isSprinting = false
        synchronized(lock) {
            pendingYawDelta = 0f
            pendingPitchDelta = 0f
        }
    }
}

class TacticalGlRenderer(
    private val inputBridge: TacticalInputBridge,
    private val audioEngine: TacticalAudioEngine,
    private val scenario: CombatScenario,
    private val onTelemetryUpdate: (HudTelemetry) -> Unit,
    private val onScoreFinalized: (Int) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile
    var settings: PlayerSettings = PlayerSettings()

    @Volatile
    private var pendingRestart = false

    fun requestRestart() {
        pendingRestart = true
    }

    private lateinit var shader: TacticalShaderProgram
    private lateinit var world: ArenaWorld
    private lateinit var unitCube: StaticMesh

    private val tracerPool = TracerPool(40)
    private val sparkPool = SparkPool(110)
    private val rng = Random(991)

    // Pre-allocated matrices & scratch arrays (zero GC in render loop)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val scratchVec4 = FloatArray(4)
    private val scratchProj = FloatArray(4)
    private val lookDeltaScratch = FloatArray(2)

    private var surfaceWidth = 1280
    private var surfaceHeight = 720
    private var aspect = 16f / 9f

    // Player & Weapon state
    private var playerX = 0f
    private var playerY = 0f
    private var playerZ = 18f
    private var playerVelY = 0f
    private var isGrounded = true
    private var yawDeg = 0f
    private var pitchDeg = -3f
    private var walkPhase = 0f

    private var hp = 100
    private val maxHp = 100
    private var ammoInMag = 30
    private val magCapacity = 30
    private var reserveAmmo = 180
    private var isReloading = false
    private var reloadTimer = 0f
    private val reloadDuration = 1.55f
    private var fireCooldown = 0f
    private val fireInterval = 0.095f // ~630 RPM M416 tactical AR
    private var recoilPitchOffset = 0f
    private var recoilYawOffset = 0f
    private var recoilSpread = 0f
    private var weaponKickZ = 0f
    private var muzzleFlashTimer = 0f
    private var adsBlend = 0f // 0..1 smooth transition

    // Match stats
    private var wave = 1
    private var score = 0
    private var kills = 0
    private var headshots = 0
    private var isGameOver = false
    private var waveBannerTimer = 0f
    private var hitMarkerAlpha = 0f
    private var hitMarkerKill = false
    private var damageFlashAlpha = 0f

    // Frame timing & telemetry throttling
    private var lastFrameNs = System.nanoTime()
    private var fpsAccumTime = 0f
    private var fpsFrameCount = 0
    private var currentFps = 90
    private var hudSyncTimer = 0f

    private val markerList = ArrayList<EnemyScreenMarker>(18)
    private val radarList = ArrayList<RadarBlip>(18)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.11f, 0.14f, 0.19f, 1.0f) // Tactical dusk slate horizon
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        shader = TacticalShaderProgram()
        world = ArenaWorld()
        unitCube = MeshBuilder.buildUnitCube()
        resetMatchState()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    private fun resetMatchState() {
        playerX = 0f
        playerY = 0f
        playerZ = 19f
        playerVelY = 0f
        isGrounded = true
        yawDeg = 0f
        pitchDeg = -2f
        hp = maxHp
        ammoInMag = magCapacity
        reserveAmmo = 180
        isReloading = false
        reloadTimer = 0f
        fireCooldown = 0f
        recoilPitchOffset = 0f
        recoilYawOffset = 0f
        recoilSpread = 0f
        weaponKickZ = 0f
        muzzleFlashTimer = 0f
        wave = 1
        score = 0
        kills = 0
        headshots = 0
        isGameOver = false
        hitMarkerAlpha = 0f
        damageFlashAlpha = 0f
        tracerPool.clear()
        sparkPool.clear()
        world.setupScenario(scenario, wave)
        lastFrameNs = System.nanoTime()
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val rawDt = (nowNs - lastFrameNs) * 1e-9f
        lastFrameNs = nowNs
        val dt = rawDt.coerceIn(0.001f, 0.05f)

        fpsAccumTime += rawDt
        fpsFrameCount++
        if (fpsAccumTime >= 0.4f) {
            currentFps = (fpsFrameCount / fpsAccumTime).toInt().coerceIn(1, 144)
            fpsAccumTime = 0f
            fpsFrameCount = 0
        }

        if (pendingRestart) {
            pendingRestart = false
            resetMatchState()
        }

        if (!inputBridge.isPaused && !isGameOver) {
            stepSimulation(dt)
        } else {
            inputBridge.consumeLookDelta(lookDeltaScratch)
            inputBridge.consumeJump()
            inputBridge.consumeReload()
        }

        renderScene()

        hudSyncTimer += dt
        if (hudSyncTimer >= 0.025f) { // ~40 Hz HUD snapshot updates
            hudSyncTimer = 0f
            publishHudTelemetry()
        }
    }

    private fun stepSimulation(dt: Float) {
        // 1. Look input + recoil recovery
        inputBridge.consumeLookDelta(lookDeltaScratch)
        val adsSensMult = if (inputBridge.isAds) 0.58f else 1.0f
        val sens = settings.aimSensitivity * adsSensMult
        yawDeg = (yawDeg + lookDeltaScratch[0] * sens) % 360f
        pitchDeg = (pitchDeg + lookDeltaScratch[1] * sens).coerceIn(-68f, 68f)

        // Smooth recoil recovery
        recoilPitchOffset *= (1f - (dt * 9.5f).coerceAtMost(0.9f))
        recoilYawOffset *= (1f - (dt * 9.5f).coerceAtMost(0.9f))
        recoilSpread = (recoilSpread - dt * 2.8f).coerceAtLeast(0f)
        weaponKickZ = (weaponKickZ - dt * 0.45f).coerceAtLeast(0f)
        if (muzzleFlashTimer > 0f) muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (hitMarkerAlpha > 0f) hitMarkerAlpha = (hitMarkerAlpha - dt * 4.2f).coerceAtLeast(0f)
        if (damageFlashAlpha > 0f) damageFlashAlpha = (damageFlashAlpha - dt * 2.6f).coerceAtLeast(0f)

        val effectiveYaw = yawDeg + recoilYawOffset
        val effectivePitch = (pitchDeg + recoilPitchOffset).coerceIn(-75f, 75f)
        val yawRad = (effectiveYaw * PI / 180.0).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)

        // 2. Movement (Walk / Sprint / Crouch / Jump)
        val inX = inputBridge.moveX
        val inY = inputBridge.moveY
        val isCrouching = inputBridge.isCrouching
        val wantsSprint = !isCrouching && !inputBridge.isAds && !inputBridge.isFiring &&
            (inputBridge.isSprinting || (settings.autoSprint && inY > 0.78f))
        val moveSpeed = when {
            isCrouching -> 3.2f
            wantsSprint -> 8.6f
            inputBridge.isAds -> 3.6f
            else -> 5.6f
        }

        val moveMag = sqrt(inX * inX + inY * inY)
        if (moveMag > 0.05f) {
            val normX = inX / maxOf(1f, moveMag)
            val normY = inY / maxOf(1f, moveMag)
            val wx = (fwdX * normY + rightX * normX) * moveSpeed * dt
            val wz = (fwdZ * normY + rightZ * normX) * moveSpeed * dt
            val (nx, nz) = world.resolveHorizontalCollision(
                playerX + wx,
                playerZ + wz,
                radius = 0.44f,
                entityHeight = if (isCrouching) 1.15f else 1.78f
            )
            playerX = nx
            playerZ = nz
            if (isGrounded) {
                walkPhase += dt * (if (wantsSprint) 12.5f else 8.0f)
            }
        } else {
            walkPhase *= (1f - (dt * 8f).coerceAtMost(0.9f))
        }

        if (inputBridge.consumeJump() && isGrounded) {
            playerVelY = 7.4f
            isGrounded = false
        }
        if (!isGrounded) {
            playerVelY -= 20.5f * dt
            playerY += playerVelY * dt
            if (playerY <= 0f) {
                playerY = 0f
                playerVelY = 0f
                isGrounded = true
            }
        }

        // ADS interpolation
        val adsTarget = if (inputBridge.isAds && !isReloading) 1f else 0f
        adsBlend += (adsTarget - adsBlend) * (dt * 14f).coerceAtMost(1f)

        // 3. Reload & Firing (Raycast Assault Rifle)
        if (inputBridge.consumeReload() && !isReloading && ammoInMag < magCapacity && reserveAmmo > 0) {
            isReloading = true
            reloadTimer = reloadDuration
            audioEngine.playReload()
        }

        if (isReloading) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) {
                isReloading = false
                val needed = magCapacity - ammoInMag
                val load = minOf(needed, reserveAmmo)
                ammoInMag += load
                if (scenario != CombatScenario.TARGET_RANGE) {
                    reserveAmmo -= load
                }
            }
        }

        if (fireCooldown > 0f) fireCooldown -= dt

        if (inputBridge.isFiring && !isReloading && fireCooldown <= 0f) {
            if (ammoInMag > 0) {
                fireCooldown = fireInterval
                fireWeaponShot(effectiveYaw, effectivePitch, moveMag > 0.1f, isCrouching)
            } else {
                fireCooldown = 0.35f
                audioEngine.playEmptyClick()
                if (reserveAmmo > 0) {
                    isReloading = true
                    reloadTimer = reloadDuration
                    audioEngine.playReload()
                }
            }
        }

        // 4. Update Pools & Enemies
        tracerPool.update(dt)
        sparkPool.update(dt)
        world.updateEnemies(
            dt = dt,
            scenario = scenario,
            playerX = playerX,
            playerY = playerY,
            playerZ = playerZ,
            playerAlive = !isGameOver,
            tracerPool = tracerPool,
            onDamagePlayer = { dmg ->
                hp = (hp - dmg).coerceAtLeast(0)
                damageFlashAlpha = 0.72f
                if (hp <= 0 && !isGameOver) {
                    isGameOver = true
                    onScoreFinalized(score)
                }
            }
        )

        // Wave progression in Wave Survival
        if (scenario == CombatScenario.WAVE_SURVIVAL && world.countAliveEnemies() == 0) {
            wave++
            score += wave * 120
            hp = (hp + 25).coerceAtMost(maxHp)
            reserveAmmo = (reserveAmmo + 90).coerceAtMost(240)
            world.setupScenario(scenario, wave)
        }
    }

    private fun fireWeaponShot(effectiveYaw: Float, effectivePitch: Float, isMoving: Boolean, isCrouching: Boolean) {
        ammoInMag--
        audioEngine.playShot()
        muzzleFlashTimer = 0.045f
        weaponKickZ = 0.085f

        // Compute camera ray & muzzle origin for exact convergence
        val yawRad = (effectiveYaw * PI / 180.0).toFloat()
        val pitchRad = (effectivePitch * PI / 180.0).toFloat()
        val dirX = sin(yawRad) * cos(pitchRad)
        val dirY = sin(pitchRad)
        val dirZ = -cos(yawRad) * cos(pitchRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)

        val isFpp = inputBridge.perspective == CameraPerspective.FPP
        val eyeH = if (isCrouching) 1.05f else 1.60f

        var camX = playerX
        var camY = playerY + eyeH
        var camZ = playerZ

        if (!isFpp) {
            val shoulderOffset = 0.56f - adsBlend * 0.14f
            val camDist = 3.10f - adsBlend * 1.45f
            val pivotX = playerX + rightX * shoulderOffset
            val pivotY = playerY + eyeH + 0.14f
            val pivotZ = playerZ + rightZ * shoulderOffset
            val wallT = world.raycastObstacles(pivotX, pivotY, pivotZ, -dirX, -dirY, -dirZ, camDist)
            val safeDist = (wallT - 0.18f).coerceIn(0.45f, camDist)
            camX = pivotX - dirX * safeDist
            camY = (pivotY - dirY * safeDist).coerceAtLeast(0.35f)
            camZ = pivotZ - dirZ * safeDist
        }

        // Apply tactical spread (tight in ADS & crouch, wider on move/jump/sustained spray)
        val baseSpread = when {
            !isGrounded -> 0.048f
            adsBlend > 0.6f -> 0.004f
            isCrouching -> 0.012f
            isMoving -> 0.028f
            else -> 0.016f
        } + recoilSpread * 0.008f

        val spreadX = (rng.nextFloat() - 0.5f) * 2f * baseSpread
        val spreadY = (rng.nextFloat() - 0.5f) * 2f * baseSpread
        val spreadZ = (rng.nextFloat() - 0.5f) * 2f * baseSpread

        val rayDx = dirX + spreadX
        val rayDy = dirY + spreadY
        val rayDz = dirZ + spreadZ
        val rLen = sqrt(rayDx * rayDx + rayDy * rayDy + rayDz * rayDz).coerceAtLeast(0.001f)
        val ndx = rayDx / rLen
        val ndy = rayDy / rLen
        val ndz = rayDz / rLen

        // 1. Find where crosshair ray hits world/enemies
        val maxRange = 75f
        var hitT = world.raycastObstacles(camX, camY, camZ, ndx, ndy, ndz, maxRange)
        var hitEnemy: EnemyEntity? = null
        var hitHead = false

        for (e in world.enemies) {
            if (!e.alive) continue
            val (et, isHead) = e.intersectRay(camX, camY, camZ, ndx, ndy, ndz, hitT)
            if (et < hitT) {
                hitT = et
                hitEnemy = e
                hitHead = isHead
            }
        }

        val hitX = camX + ndx * hitT
        val hitY = camY + ndy * hitT
        val hitZ = camZ + ndz * hitT

        // 2. Tracer originates from rifle muzzle in world space
        val muzzleX = if (isFpp) {
            playerX + rightX * (0.18f - adsBlend * 0.18f) + dirX * 0.55f
        } else {
            playerX + rightX * 0.24f + dirX * 0.65f
        }
        val muzzleY = playerY + (if (isCrouching) 0.92f else 1.38f) + dirY * 0.35f
        val muzzleZ = if (isFpp) {
            playerZ + rightZ * (0.18f - adsBlend * 0.18f) + dirZ * 0.55f
        } else {
            playerZ + rightZ * 0.24f + dirZ * 0.65f
        }

        tracerPool.spawn(muzzleX, muzzleY, muzzleZ, hitX, hitY, hitZ, isEnemy = false)

        if (hitEnemy != null) {
            val dmg = if (hitHead) 64f else 28f
            hitEnemy.hp -= dmg
            hitEnemy.hitFlashTimer = 0.12f
            hitMarkerAlpha = 1f
            hitMarkerKill = hitEnemy.hp <= 0f
            audioEngine.playHit(hitHead)

            if (hitHead) {
                sparkPool.spawnBurst(hitX, hitY, hitZ, count = 8, r = 1.0f, g = 0.78f, b = 0.15f, speed = 6.5f)
            } else {
                sparkPool.spawnBurst(hitX, hitY, hitZ, count = 6, r = 0.95f, g = 0.25f, b = 0.22f, speed = 5.0f)
            }

            if (hitEnemy.hp <= 0f) {
                hitEnemy.alive = false
                hitEnemy.respawnTimer = 2.4f
                kills++
                if (hitHead) headshots++
                score += if (hitHead) 150 else 100
                sparkPool.spawnBurst(hitEnemy.x, hitEnemy.y + 1.0f, hitEnemy.z, count = 12, r = 1.0f, g = 0.55f, b = 0.1f, speed = 6.2f)
            }
        } else if (hitT < maxRange - 0.5f) {
            // Concrete/metal impact sparks
            sparkPool.spawnBurst(hitX, hitY, hitZ, count = 5, r = 1.0f, g = 0.85f, b = 0.45f, speed = 4.2f)
        }

        // 3. Apply recoil kick
        val recoilMult = (if (adsBlend > 0.6f) 0.50f else 1.0f) * (if (isCrouching) 0.72f else 1.0f)
        recoilPitchOffset = (recoilPitchOffset + 1.35f * recoilMult).coerceAtMost(9.5f)
        recoilYawOffset = (recoilYawOffset + (rng.nextFloat() - 0.5f) * 1.1f * recoilMult).coerceIn(-4f, 4f)
        recoilSpread = (recoilSpread + 0.55f).coerceAtMost(3.5f)
    }

    private fun renderScene() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(shader.programId)

        // Update Projection (smooth ADS FOV zoom: 72° -> 44°)
        val fov = 72f - adsBlend * 28f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.15f, 130f)

        val effectiveYaw = yawDeg + recoilYawOffset
        val effectivePitch = (pitchDeg + recoilPitchOffset).coerceIn(-75f, 75f)
        val yawRad = (effectiveYaw * PI / 180.0).toFloat()
        val pitchRad = (effectivePitch * PI / 180.0).toFloat()
        val dirX = sin(yawRad) * cos(pitchRad)
        val dirY = sin(pitchRad)
        val dirZ = -cos(yawRad) * cos(pitchRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)

        val isCrouching = inputBridge.isCrouching
        val isFpp = inputBridge.perspective == CameraPerspective.FPP
        val eyeH = if (isCrouching) 1.05f else 1.60f

        if (isFpp) {
            val bobY = if (isGrounded) sin(walkPhase * 2f) * 0.03f else 0f
            val camX = playerX
            val camY = playerY + eyeH + bobY
            val camZ = playerZ
            Matrix.setLookAtM(
                viewMatrix, 0,
                camX, camY, camZ,
                camX + dirX, camY + dirY, camZ + dirZ,
                0f, 1f, 0f
            )
        } else {
            val shoulderOffset = 0.56f - adsBlend * 0.14f
            val camDist = 3.10f - adsBlend * 1.45f
            val pivotX = playerX + rightX * shoulderOffset
            val pivotY = playerY + eyeH + 0.14f
            val pivotZ = playerZ + rightZ * shoulderOffset
            val wallT = world.raycastObstacles(pivotX, pivotY, pivotZ, -dirX, -dirY, -dirZ, camDist)
            val safeDist = (wallT - 0.18f).coerceIn(0.45f, camDist)
            val camX = pivotX - dirX * safeDist
            val camY = (pivotY - dirY * safeDist).coerceAtLeast(0.35f)
            val camZ = pivotZ - dirZ * safeDist
            Matrix.setLookAtM(
                viewMatrix, 0,
                camX, camY, camZ,
                pivotX + dirX * 12f, pivotY + dirY * 12f, pivotZ + dirZ * 12f,
                0f, 1f, 0f
            )
        }

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        GLES20.glUniform3f(shader.uFogColorLoc, 0.11f, 0.14f, 0.19f)

        // 1. Draw entire pre-baked static arena in ONE draw call
        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(world.staticMesh, 1f, 1f, 1f, unlit = 0f)

        // 2. Draw Player Operator in TPP mode
        if (!isFpp) {
            drawOperatorModel(
                x = playerX,
                y = playerY,
                z = playerZ,
                yaw = effectiveYaw,
                crouch = isCrouching,
                walkT = walkPhase,
                isPlayer = true,
                hitFlash = false,
                muzzleFlash = muzzleFlashTimer > 0f
            )
        }

        // 3. Draw Enemies & Target Dummies
        for (e in world.enemies) {
            if (!e.alive) continue
            drawOperatorModel(
                x = e.x,
                y = e.y,
                z = e.z,
                yaw = e.yawDeg,
                crouch = false,
                walkT = e.walkAnimPhase,
                isPlayer = false,
                isTargetDummy = (scenario == CombatScenario.TARGET_RANGE),
                hitFlash = e.hitFlashTimer > 0f,
                muzzleFlash = e.muzzleFlashTimer > 0f
            )
        }

        // 4. Draw Pooled Sparks
        for (slot in sparkPool.slots) {
            if (!slot.active) continue
            val s = slot.size * (slot.life / slot.maxLife).coerceIn(0.25f, 1f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, slot.x, slot.y, slot.z)
            Matrix.scaleM(modelMatrix, 0, s, s, s)
            drawMesh(unitCube, slot.r, slot.g, slot.b, unlit = 1f)
        }

        // 5. Draw Pooled Bullet Tracers
        for (slot in tracerPool.slots) {
            if (!slot.active) continue
            drawTracerBeam(slot)
        }

        // 6. Draw First-Person Weapon Viewmodel on top (depth cleared) in FPP mode
        if (isFpp) {
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            drawFppWeaponViewmodel()
        }
    }

    private fun drawOperatorModel(
        x: Float, y: Float, z: Float,
        yaw: Float,
        crouch: Boolean,
        walkT: Float,
        isPlayer: Boolean,
        isTargetDummy: Boolean = false,
        hitFlash: Boolean,
        muzzleFlash: Boolean
    ) {
        val bodyScaleY = if (crouch) 0.72f else 1.0f
        val legSwing = sin(walkT) * 18f

        // Colors
        val vestR: Float; val vestG: Float; val vestB: Float
        val helmR: Float; val helmG: Float; val helmB: Float
        when {
            hitFlash -> {
                vestR = 1.0f; vestG = 0.92f; vestB = 0.75f
                helmR = 1.0f; helmG = 0.95f; helmB = 0.85f
            }
            isPlayer -> {
                vestR = 0.22f; vestG = 0.34f; vestB = 0.29f
                helmR = 0.18f; helmG = 0.22f; helmB = 0.25f
            }
            isTargetDummy -> {
                vestR = 0.82f; vestG = 0.22f; vestB = 0.18f
                helmR = 0.95f; helmG = 0.65f; helmB = 0.12f
            }
            else -> {
                vestR = 0.42f; vestG = 0.16f; vestB = 0.16f
                helmR = 0.20f; helmG = 0.20f; helmB = 0.23f
            }
        }

        // Left & Right Legs
        drawTransformedBox(x, y, z, yaw, -0.16f, 0.36f * bodyScaleY, 0f, legSwing, 0f, 0.22f, 0.72f * bodyScaleY, 0.24f, 0.18f, 0.20f, 0.22f)
        drawTransformedBox(x, y, z, yaw, 0.16f, 0.36f * bodyScaleY, 0f, -legSwing, 0f, 0.22f, 0.72f * bodyScaleY, 0.24f, 0.18f, 0.20f, 0.22f)

        // Tactical Torso / Armor Vest
        val torsoY = (0.72f + 0.34f) * bodyScaleY
        drawTransformedBox(x, y, z, yaw, 0f, torsoY, 0f, 0f, 0f, 0.56f, 0.68f * bodyScaleY, 0.32f, vestR, vestG, vestB)

        // Bullseye / Visor chest accent
        if (isTargetDummy && !hitFlash) {
            drawTransformedBox(x, y, z, yaw, 0f, torsoY + 0.04f, -0.17f, 0f, 0f, 0.26f, 0.26f, 0.04f, 0.98f, 0.88f, 0.20f)
        }

        // Head + Helmet
        val headY = (1.40f + 0.20f) * bodyScaleY
        drawTransformedBox(x, y, z, yaw, 0f, headY, 0f, 0f, 0f, 0.34f, 0.36f, 0.34f, helmR, helmG, helmB)
        if (!isPlayer && !isTargetDummy) {
            // Glowing crimson visor on hostile bots
            drawTransformedBox(x, y, z, yaw, 0f, headY + 0.02f, -0.18f, 0f, 0f, 0.26f, 0.10f, 0.04f, 0.96f, 0.22f, 0.20f, unlit = 1f)
        }

        // Rifle held forward
        if (!isTargetDummy) {
            val gunY = 1.15f * bodyScaleY
            drawTransformedBox(x, y, z, yaw, 0.26f, gunY, -0.34f, 0f, 0f, 0.10f, 0.14f, 0.78f, 0.15f, 0.17f, 0.20f)
            if (muzzleFlash) {
                drawTransformedBox(x, y, z, yaw, 0.26f, gunY + 0.02f, -0.82f, 0f, 0f, 0.24f, 0.24f, 0.24f, 1.0f, 0.78f, 0.22f, unlit = 1f)
            }
        }
    }

    private fun drawFppWeaponViewmodel() {
        // Render rifle in camera-local space using identity view matrix
        Matrix.setIdentityM(viewMatrix, 0)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val bobX = sin(walkPhase) * 0.014f * (1f - adsBlend * 0.75f)
        val bobY = abs(cos(walkPhase)) * 0.014f * (1f - adsBlend * 0.75f)
        val reloadTilt = if (isReloading) {
            val p = sin((reloadTimer / reloadDuration) * PI).toFloat()
            p * 28f
        } else 0f
        val reloadDrop = if (isReloading) sin((reloadTimer / reloadDuration) * PI).toFloat() * 0.14f else 0f

        val baseX = 0.24f * (1f - adsBlend) + bobX
        val baseY = -0.21f + adsBlend * 0.055f - bobY - reloadDrop
        val baseZ = -0.46f + weaponKickZ + adsBlend * 0.08f

        // Receiver body
        drawViewmodelPart(baseX, baseY, baseZ, reloadTilt, 0.075f, 0.095f, 0.44f, 0.17f, 0.19f, 0.23f)
        // Barrel & handguard
        drawViewmodelPart(baseX, baseY + 0.012f, baseZ - 0.30f, reloadTilt, 0.048f, 0.055f, 0.32f, 0.12f, 0.14f, 0.17f)
        // Holographic sight housing + amber reticle dot
        drawViewmodelPart(baseX, baseY + 0.07f, baseZ + 0.02f, reloadTilt, 0.044f, 0.042f, 0.08f, 0.24f, 0.27f, 0.32f)
        drawViewmodelPart(baseX, baseY + 0.072f, baseZ - 0.01f, reloadTilt, 0.010f, 0.010f, 0.01f, 1.0f, 0.65f, 0.1f, unlit = 1f)
        // Magazine
        drawViewmodelPart(baseX, baseY - 0.09f, baseZ - 0.06f, reloadTilt, 0.042f, 0.13f, 0.08f, 0.22f, 0.24f, 0.28f)

        // Muzzle flash burst
        if (muzzleFlashTimer > 0f) {
            drawViewmodelPart(baseX, baseY + 0.015f, baseZ - 0.50f, 0f, 0.12f, 0.12f, 0.12f, 1.0f, 0.80f, 0.25f, unlit = 1f)
        }
    }

    private fun drawViewmodelPart(
        x: Float, y: Float, z: Float,
        tiltDeg: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        unlit: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (tiltDeg != 0f) {
            Matrix.rotateM(modelMatrix, 0, tiltDeg, 0f, 0f, 1f)
            Matrix.rotateM(modelMatrix, 0, tiltDeg * 0.6f, 1f, 0f, 0f)
        }
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(unitCube, r, g, b, unlit)
    }

    private fun drawTransformedBox(
        wx: Float, wy: Float, wz: Float,
        yawDeg: Float,
        lx: Float, ly: Float, lz: Float,
        pitchDeg: Float, rollDeg: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        unlit: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, wx, wy, wz)
        Matrix.rotateM(modelMatrix, 0, -yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, lx, ly, lz)
        if (pitchDeg != 0f) Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(unitCube, r, g, b, unlit)
    }

    private fun drawTracerBeam(slot: TracerSlot) {
        val dx = slot.x1 - slot.x0
        val dy = slot.y1 - slot.y0
        val dz = slot.z1 - slot.z0
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)
        val midX = (slot.x0 + slot.x1) * 0.5f
        val midY = (slot.y0 + slot.y1) * 0.5f
        val midZ = (slot.z0 + slot.z1) * 0.5f

        val yaw = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
        val horiz = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-5f)
        val pitch = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), horiz.toDouble())).toFloat()

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, midX, midY, midZ)
        Matrix.rotateM(modelMatrix, 0, -yaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        val fade = (slot.life / slot.maxLife).coerceIn(0.2f, 1f)
        Matrix.scaleM(modelMatrix, 0, 0.035f * fade, 0.035f * fade, len)
        if (slot.isEnemy) {
            drawMesh(unitCube, 1.0f, 0.28f, 0.22f, unlit = 1f)
        } else {
            drawMesh(unitCube, 1.0f, 0.85f, 0.35f, unlit = 1f)
        }
    }

    private fun drawMesh(mesh: StaticMesh, r: Float, g: Float, b: Float, unlit: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrixLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrixLoc, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(shader.uColorTintLoc, r, g, b)
        GLES20.glUniform1f(shader.uUnlitLoc, unlit)

        val buf = mesh.vertexBuffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPosLoc)
        GLES20.glVertexAttribPointer(shader.aPosLoc, 3, GLES20.GL_FLOAT, false, StaticMesh.STRIDE_BYTES, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormalLoc)
        GLES20.glVertexAttribPointer(shader.aNormalLoc, 3, GLES20.GL_FLOAT, false, StaticMesh.STRIDE_BYTES, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(shader.aColorLoc)
        GLES20.glVertexAttribPointer(shader.aColorLoc, 3, GLES20.GL_FLOAT, false, StaticMesh.STRIDE_BYTES, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun publishHudTelemetry() {
        markerList.clear()
        radarList.clear()

        // Project enemy head bars into 2D screen coordinates using last vpMatrix
        val yawRad = ((yawDeg + recoilYawOffset) * PI / 180.0).toFloat()
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)

        for (e in world.enemies) {
            if (!e.alive) continue
            val dx = e.x - playerX
            val dz = e.z - playerZ
            val dist = sqrt(dx * dx + dz * dz)

            // Radar blip rotated relative to player facing (-Z is up on radar)
            val rx = (dx * cosY + dz * sinY) / 30f
            val rz = (-dx * sinY + dz * cosY) / 30f
            if (abs(rx) <= 1.15f && abs(rz) <= 1.15f) {
                radarList.add(RadarBlip(rx.coerceIn(-1f, 1f), rz.coerceIn(-1f, 1f), e.isMovingBot))
            }

            if (dist < 48f) {
                scratchVec4[0] = e.x
                scratchVec4[1] = e.y + 2.15f
                scratchVec4[2] = e.z
                scratchVec4[3] = 1f
                Matrix.multiplyMV(scratchProj, 0, vpMatrix, 0, scratchVec4, 0)
                val w = scratchProj[3]
                if (w > 0.2f) {
                    val ndcX = scratchProj[0] / w
                    val ndcY = scratchProj[1] / w
                    if (ndcX in -0.95f..0.95f && ndcY in -0.95f..0.95f) {
                        val sx = (ndcX + 1f) * 0.5f
                        val sy = (1f - ndcY) * 0.5f
                        markerList.add(
                            EnemyScreenMarker(
                                id = e.id,
                                screenX = sx,
                                screenY = sy,
                                hpFraction = (e.hp / e.maxHp).coerceIn(0f, 1f),
                                distanceMeters = dist,
                                isMovingBot = e.isMovingBot,
                                isHitFlashing = e.hitFlashTimer > 0f
                            )
                        )
                    }
                }
            }
        }

        val stance = when {
            !isGrounded -> MovementStance.AIRBORNE
            inputBridge.isCrouching -> MovementStance.CROUCH
            inputBridge.isSprinting -> MovementStance.SPRINT
            else -> MovementStance.STAND
        }

        val spreadDp = 10f + recoilSpread * 5.5f + (if (adsBlend > 0.6f) -6f else 0f) +
            (if (inputBridge.isCrouching) -3f else 0f)

        onTelemetryUpdate(
            HudTelemetry(
                hp = hp,
                maxHp = maxHp,
                ammoInMag = ammoInMag,
                magCapacity = magCapacity,
                reserveAmmo = reserveAmmo,
                isReloading = isReloading,
                reloadProgress = if (isReloading) (1f - reloadTimer / reloadDuration).coerceIn(0f, 1f) else 0f,
                isAds = inputBridge.isAds,
                isFiring = inputBridge.isFiring,
                perspective = inputBridge.perspective,
                stance = stance,
                isCrouching = inputBridge.isCrouching,
                isSprinting = inputBridge.isSprinting,
                wave = wave,
                score = score,
                kills = kills,
                headshots = headshots,
                enemiesAlive = world.countAliveEnemies(),
                fps = currentFps,
                pooledTracersActive = tracerPool.activeCount,
                pooledSparksActive = sparkPool.activeCount,
                hitMarkerAlpha = hitMarkerAlpha,
                hitMarkerKill = hitMarkerKill,
                damageFlashAlpha = damageFlashAlpha,
                crosshairSpreadDp = spreadDp.coerceIn(5f, 34f),
                playerYawDeg = yawDeg,
                isGameOver = isGameOver,
                isPaused = inputBridge.isPaused,
                enemyMarkers = markerList.toList(),
                radarBlips = radarList.toList()
            )
        )
    }
}
