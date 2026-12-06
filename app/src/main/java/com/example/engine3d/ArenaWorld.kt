package com.example.engine3d

import com.example.model.CombatScenario
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class EnemyEntity(
    val id: Int,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var yawDeg: Float = 0f,
    var hp: Float = 100f,
    var maxHp: Float = 100f,
    var alive: Boolean = false,
    var isMovingBot: Boolean = false,
    var respawnTimer: Float = 0f,
    var strafeDir: Float = 1f,
    var patrolTimer: Float = 0f,
    var fireCooldown: Float = 1.5f,
    var hitFlashTimer: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var walkAnimPhase: Float = 0f,
    var homeX: Float = 0f,
    var homeZ: Float = 0f
) {
    fun bodyMinX() = x - 0.36f
    fun bodyMaxX() = x + 0.36f
    fun bodyMinY() = y
    fun bodyMaxY() = y + 1.38f
    fun bodyMinZ() = z - 0.36f
    fun bodyMaxZ() = z + 0.36f

    fun headMinX() = x - 0.24f
    fun headMaxX() = x + 0.24f
    fun headMinY() = y + 1.38f
    fun headMaxY() = y + 1.84f
    fun headMinZ() = z - 0.24f
    fun headMaxZ() = z + 0.24f

    fun intersectRay(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Pair<Float, Boolean> {
        if (!alive) return Float.MAX_VALUE to false
        val headT = intersectBox(
            ox, oy, oz, dx, dy, dz, maxDist,
            headMinX(), headMinY(), headMinZ(), headMaxX(), headMaxY(), headMaxZ()
        )
        val bodyT = intersectBox(
            ox, oy, oz, dx, dy, dz, maxDist,
            bodyMinX(), bodyMinY(), bodyMinZ(), bodyMaxX(), bodyMaxY(), bodyMaxZ()
        )
        return if (headT < bodyT) {
            headT to true
        } else {
            bodyT to false
        }
    }

    private fun intersectBox(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float,
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float
    ): Float {
        var tMin = 0f
        var tMax = maxDist
        if (abs(dx) < 1e-6f) {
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
        if (abs(dy) < 1e-6f) {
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
        if (abs(dz) < 1e-6f) {
            if (oz < minZ || oz > maxZ) return Float.MAX_VALUE
        } else {
            val inv = 1f / dz
            var t1 = (minZ - oz) * inv
            var t2 = (maxZ - oz) * inv
            if (t1 > t2) { val t = t1; t1 = t2; t2 = t }
            if (t1 > tMin) tMin = t1
            if (t2 < tMax) tMax = t2
            if (tMin > tMax) return Float.MAX_VALUE
        }
        return if (tMin >= 0f && tMin <= maxDist) tMin else Float.MAX_VALUE
    }
}

class ArenaWorld {
    val arenaHalfExtent = 30f
    val obstacles = ArrayList<Aabb>(36)
    val enemies = Array(18) { EnemyEntity(it) }
    val staticMesh: StaticMesh

    private val rng = Random(2026)

    // Curated tactical spawn lanes guaranteed free of obstacles
    private val botSpawnPoints = arrayOf(
        floatArrayOf(-18f, -18f),
        floatArrayOf(0f, -21f),
        floatArrayOf(18f, -18f),
        floatArrayOf(-21f, 0f),
        floatArrayOf(21f, 0f),
        floatArrayOf(-16f, 16f),
        floatArrayOf(16f, 16f),
        floatArrayOf(-7f, -19f),
        floatArrayOf(7f, -19f),
        floatArrayOf(-11f, 11f),
        floatArrayOf(11f, -11f)
    )

    init {
        val mb = MeshBuilder()
        mb.addFloorGrid(arenaHalfExtent, 3f)

        // Perimeter tactical walls
        addObstacle(mb, -30.5f, 0f, -30.5f, 30.5f, 4.2f, -29.5f, 0.36f, 0.38f, 0.42f)
        addObstacle(mb, -30.5f, 0f, 29.5f, 30.5f, 4.2f, 30.5f, 0.36f, 0.38f, 0.42f)
        addObstacle(mb, -30.5f, 0f, -29.5f, -29.5f, 4.2f, 29.5f, 0.36f, 0.38f, 0.42f)
        addObstacle(mb, 29.5f, 0f, -29.5f, 30.5f, 4.2f, 29.5f, 0.36f, 0.38f, 0.42f)

        // Central Shipping Containers (Olive Drab & Rust Red - PUBG compound feel)
        addObstacle(mb, -9.5f, 0f, -12.5f, -4.5f, 2.7f, -9.8f, 0.25f, 0.38f, 0.26f)
        addObstacle(mb, 4.5f, 0f, -12.5f, 9.5f, 2.7f, -9.8f, 0.58f, 0.23f, 0.20f)
        // Stacked container
        addObstacle(mb, 5.0f, 2.7f, -12.3f, 9.0f, 5.2f, -10.0f, 0.27f, 0.36f, 0.44f)

        // Side Containers
        addObstacle(mb, -17.5f, 0f, -2.5f, -14.8f, 2.7f, 4.5f, 0.26f, 0.37f, 0.43f)
        addObstacle(mb, 14.8f, 0f, -4.5f, 17.5f, 2.7f, 2.5f, 0.56f, 0.34f, 0.17f)

        // Concrete Jersey Barriers (waist-high / crouch cover)
        addObstacle(mb, -2.6f, 0f, -6.2f, 2.6f, 1.15f, -5.2f, 0.54f, 0.55f, 0.56f)
        addObstacle(mb, -11.0f, 0f, 5.0f, -6.5f, 1.15f, 6.0f, 0.54f, 0.55f, 0.56f)
        addObstacle(mb, 6.5f, 0f, 5.0f, 11.0f, 1.15f, 6.0f, 0.54f, 0.55f, 0.56f)
        addObstacle(mb, -2.5f, 0f, 9.5f, 2.5f, 1.15f, 10.5f, 0.54f, 0.55f, 0.56f)

        // Wooden Tactical Supply Crates
        addObstacle(mb, -6.5f, 0f, -1.5f, -4.9f, 1.5f, 0.1f, 0.55f, 0.40f, 0.23f)
        addObstacle(mb, 4.9f, 0f, 0.2f, 6.5f, 1.5f, 1.8f, 0.55f, 0.40f, 0.23f)
        addObstacle(mb, -13.5f, 0f, -14.5f, -11.5f, 1.8f, -12.5f, 0.50f, 0.36f, 0.21f)
        addObstacle(mb, 12.0f, 0f, 12.0f, 14.2f, 1.8f, 14.2f, 0.50f, 0.36f, 0.21f)

        // Watchtower in North-East Corner (4 pillars + deck + roof)
        val wx = 20f
        val wz = -20f
        addObstacle(mb, wx - 2.0f, 0f, wz - 2.0f, wx - 1.5f, 5.5f, wz - 1.5f, 0.34f, 0.37f, 0.40f)
        addObstacle(mb, wx + 1.5f, 0f, wz - 2.0f, wx + 2.0f, 5.5f, wz - 1.5f, 0.34f, 0.37f, 0.40f)
        addObstacle(mb, wx - 2.0f, 0f, wz + 1.5f, wx - 1.5f, 5.5f, wz + 2.0f, 0.34f, 0.37f, 0.40f)
        addObstacle(mb, wx + 1.5f, 0f, wz + 1.5f, wx + 2.0f, 5.5f, wz + 2.0f, 0.34f, 0.37f, 0.40f)
        // Tower platform & roof (visual + raycast cover)
        addVisualBox(mb, wx - 2.3f, 5.3f, wz - 2.3f, wx + 2.3f, 5.7f, wz + 2.3f, 0.45f, 0.35f, 0.24f)
        addVisualBox(mb, wx - 2.4f, 7.6f, wz - 2.4f, wx + 2.4f, 8.0f, wz + 2.4f, 0.28f, 0.31f, 0.35f)

        // Sandbag Bunker in North-West
        addObstacle(mb, -22f, 0f, -20f, -17f, 1.35f, -18.8f, 0.62f, 0.55f, 0.40f)
        addObstacle(mb, -22f, 0f, -18.8f, -20.8f, 1.35f, -15f, 0.62f, 0.55f, 0.40f)

        staticMesh = mb.build()
    }

    private fun addObstacle(
        mb: MeshBuilder,
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        r: Float, g: Float, b: Float
    ) {
        obstacles.add(Aabb(minX, minY, minZ, maxX, maxY, maxZ))
        mb.addBox(minX, minY, minZ, maxX, maxY, maxZ, r, g, b)
        if (minY < 0.05f && (maxX - minX) < 40f && (maxZ - minZ) < 40f) {
            mb.addGroundShadow(minX, minZ, maxX, maxZ)
        }
    }

    private fun addVisualBox(
        mb: MeshBuilder,
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        r: Float, g: Float, b: Float
    ) {
        obstacles.add(Aabb(minX, minY, minZ, maxX, maxY, maxZ))
        mb.addBox(minX, minY, minZ, maxX, maxY, maxZ, r, g, b)
    }

    fun setupScenario(scenario: CombatScenario, wave: Int) {
        for (e in enemies) e.alive = false
        if (scenario == CombatScenario.TARGET_RANGE) {
            // Setup stationary + strafing range dummies across multiple distances
            val dummies = arrayOf(
                Triple(-3.5f, -14.5f, false),
                Triple(0f, -16.5f, true),
                Triple(3.5f, -14.5f, false),
                Triple(-9.5f, -21f, true),
                Triple(9.5f, -21f, true),
                Triple(-12.5f, -5.5f, false),
                Triple(12.5f, -5.5f, false)
            )
            for (i in dummies.indices) {
                val (dx, dz, moving) = dummies[i]
                val e = enemies[i]
                e.x = dx; e.y = 0f; e.z = dz
                e.homeX = dx; e.homeZ = dz
                e.yawDeg = 0f
                e.maxHp = 100f
                e.hp = 100f
                e.alive = true
                e.isMovingBot = moving
                e.respawnTimer = 0f
                e.strafeDir = if (i % 2 == 0) 1f else -1f
                e.hitFlashTimer = 0f
            }
        } else {
            val count = (3 + wave * 2).coerceAtMost(enemies.size)
            val hpScale = 100f + (wave - 1) * 20f
            for (i in 0 until count) {
                val sp = botSpawnPoints[(i + wave * 3) % botSpawnPoints.size]
                val e = enemies[i]
                e.x = sp[0] + (rng.nextFloat() - 0.5f) * 1.5f
                e.y = 0f
                e.z = sp[1] + (rng.nextFloat() - 0.5f) * 1.5f
                e.homeX = e.x; e.homeZ = e.z
                e.maxHp = hpScale
                e.hp = hpScale
                e.alive = true
                e.isMovingBot = true
                e.respawnTimer = 0f
                e.strafeDir = if (i % 2 == 0) 1f else -1f
                e.patrolTimer = rng.nextFloat() * 3f
                e.fireCooldown = 1.2f + rng.nextFloat() * 1.6f
                e.hitFlashTimer = 0f
                e.muzzleFlashTimer = 0f
            }
        }
    }

    fun raycastObstacles(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Float {
        var bestT = maxDist
        for (i in 0 until obstacles.size) {
            val t = obstacles[i].intersectRay(ox, oy, oz, dx, dy, dz, bestT)
            if (t < bestT) bestT = t
        }
        // Floor plane y = 0
        if (dy < -1e-5f && oy > 0f) {
            val floorT = -oy / dy
            if (floorT in 0f..bestT) bestT = floorT
        }
        return bestT
    }

    fun resolveHorizontalCollision(
        x: Float,
        z: Float,
        radius: Float,
        entityHeight: Float = 1.75f
    ): Pair<Float, Float> {
        var nx = x.coerceIn(-arenaHalfExtent + radius + 0.6f, arenaHalfExtent - radius - 0.6f)
        var nz = z.coerceIn(-arenaHalfExtent + radius + 0.6f, arenaHalfExtent - radius - 0.6f)

        for (i in 0 until obstacles.size) {
            val box = obstacles[i]
            if (box.minY >= entityHeight || box.maxY <= 0.05f) continue
            val closestX = max(box.minX, min(nx, box.maxX))
            val closestZ = max(box.minZ, min(nz, box.maxZ))
            val dx = nx - closestX
            val dz = nz - closestZ
            val distSq = dx * dx + dz * dz
            if (distSq < radius * radius) {
                val dist = sqrt(distSq)
                if (dist > 1e-5f) {
                    val push = radius - dist
                    nx += (dx / dist) * push
                    nz += (dz / dist) * push
                } else {
                    // Fallback push out along shallowest axis
                    val penLeft = abs(nx - box.minX)
                    val penRight = abs(box.maxX - nx)
                    val penFront = abs(box.maxZ - nz)
                    val penBack = abs(nz - box.minZ)
                    val minPen = min(min(penLeft, penRight), min(penFront, penBack))
                    when (minPen) {
                        penLeft -> nx = box.minX - radius
                        penRight -> nx = box.maxX + radius
                        penBack -> nz = box.minZ - radius
                        else -> nz = box.maxZ + radius
                    }
                }
            }
        }
        return nx to nz
    }

    fun hasLineOfSight(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float
    ): Boolean {
        val vx = x1 - x0
        val vy = y1 - y0
        val vz = z1 - z0
        val dist = sqrt(vx * vx + vy * vy + vz * vz)
        if (dist < 0.05f) return true
        val hitDist = raycastObstacles(x0, y0, z0, vx / dist, vy / dist, vz / dist, dist)
        return hitDist >= dist - 0.12f
    }

    fun countAliveEnemies(): Int {
        var count = 0
        for (e in enemies) if (e.alive) count++
        return count
    }

    fun updateEnemies(
        dt: Float,
        scenario: CombatScenario,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        playerAlive: Boolean,
        tracerPool: TracerPool,
        onDamagePlayer: (Int) -> Unit
    ) {
        for (e in enemies) {
            if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)
            if (e.muzzleFlashTimer > 0f) e.muzzleFlashTimer = (e.muzzleFlashTimer - dt).coerceAtLeast(0f)

            if (!e.alive) {
                if (scenario == CombatScenario.TARGET_RANGE && e.maxHp > 0f && e.respawnTimer > 0f) {
                    e.respawnTimer -= dt
                    if (e.respawnTimer <= 0f) {
                        e.alive = true
                        e.hp = e.maxHp
                        e.x = e.homeX
                        e.z = e.homeZ
                    }
                }
                continue
            }

            if (scenario == CombatScenario.TARGET_RANGE) {
                // Target dummy: face south toward range shooter, optionally strafe laterally
                e.yawDeg = 180f
                if (e.isMovingBot) {
                    e.patrolTimer += dt
                    val offset = sin(e.patrolTimer * 1.8f) * 2.6f
                    val (rx, rz) = resolveHorizontalCollision(e.homeX + offset, e.homeZ, 0.42f)
                    e.x = rx
                    e.z = rz
                    e.walkAnimPhase += dt * 6f
                }
                continue
            }

            // Wave Survival tactical bot AI
            val toPlayerX = playerX - e.x
            val toPlayerZ = playerZ - e.z
            val dist = sqrt(toPlayerX * toPlayerX + toPlayerZ * toPlayerZ).coerceAtLeast(0.01f)
            val dirX = toPlayerX / dist
            val dirZ = toPlayerZ / dist

            // Face player
            e.yawDeg = Math.toDegrees(kotlin.math.atan2(dirX.toDouble(), (-dirZ).toDouble())).toFloat()

            e.patrolTimer -= dt
            if (e.patrolTimer <= 0f) {
                e.patrolTimer = 1.4f + rng.nextFloat() * 1.8f
                e.strafeDir = -e.strafeDir
            }

            // Advance if far (> 10m), strafe at medium range, keep distance if very close (< 4.5m)
            val forwardSpeed = when {
                dist > 11f -> 3.4f
                dist < 4.5f -> -1.5f
                else -> 0.8f
            }
            val strafeSpeed = 2.1f * e.strafeDir
            val rightX = -dirZ
            val rightZ = dirX
            val moveX = (dirX * forwardSpeed + rightX * strafeSpeed) * dt
            val moveZ = (dirZ * forwardSpeed + rightZ * strafeSpeed) * dt
            val (nx, nz) = resolveHorizontalCollision(e.x + moveX, e.z + moveZ, 0.44f)
            e.x = nx
            e.z = nz
            e.walkAnimPhase += dt * 7.5f

            if (playerAlive && dist < 34f) {
                e.fireCooldown -= dt
                if (e.fireCooldown <= 0f) {
                    e.fireCooldown = 0.85f + rng.nextFloat() * 0.9f
                    val eyeY = e.y + 1.45f
                    val targetY = playerY + 1.25f
                    if (hasLineOfSight(e.x, eyeY, e.z, playerX, targetY, playerZ)) {
                        e.muzzleFlashTimer = 0.06f
                        val spreadX = (rng.nextFloat() - 0.5f) * 1.1f
                        val spreadY = (rng.nextFloat() - 0.5f) * 0.6f
                        val spreadZ = (rng.nextFloat() - 0.5f) * 1.1f
                        tracerPool.spawn(
                            e.x + dirX * 0.5f, eyeY - 0.08f, e.z + dirZ * 0.5f,
                            playerX + spreadX, targetY + spreadY, playerZ + spreadZ,
                            isEnemy = true,
                            duration = 0.12f
                        )
                        // Hit chance falls off with distance & player movement
                        val hitProb = (0.58f - dist * 0.012f).coerceIn(0.14f, 0.52f)
                        if (rng.nextFloat() < hitProb) {
                            onDamagePlayer(8 + rng.nextInt(5))
                        }
                    }
                }
            }
        }
    }
}
