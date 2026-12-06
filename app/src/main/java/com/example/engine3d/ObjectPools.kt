package com.example.engine3d

import kotlin.math.sqrt

data class Aabb(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
    val isCover: Boolean = true
) {
    fun centerX(): Float = (minX + maxX) * 0.5f
    fun centerY(): Float = (minY + maxY) * 0.5f
    fun centerZ(): Float = (minZ + maxZ) * 0.5f

    /**
     * Slab method ray-AABB intersection. Returns distance t >= 0f or Float.MAX_VALUE if no hit.
     */
    fun intersectRay(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Float {
        var tMin = 0f
        var tMax = maxDist

        // X slab
        if (kotlin.math.abs(dx) < 1e-6f) {
            if (ox < minX || ox > maxX) return Float.MAX_VALUE
        } else {
            val invD = 1f / dx
            var t1 = (minX - ox) * invD
            var t2 = (maxX - ox) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            if (t1 > tMin) tMin = t1
            if (t2 < tMax) tMax = t2
            if (tMin > tMax) return Float.MAX_VALUE
        }

        // Y slab
        if (kotlin.math.abs(dy) < 1e-6f) {
            if (oy < minY || oy > maxY) return Float.MAX_VALUE
        } else {
            val invD = 1f / dy
            var t1 = (minY - oy) * invD
            var t2 = (maxY - oy) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            if (t1 > tMin) tMin = t1
            if (t2 < tMax) tMax = t2
            if (tMin > tMax) return Float.MAX_VALUE
        }

        // Z slab
        if (kotlin.math.abs(dz) < 1e-6f) {
            if (oz < minZ || oz > maxZ) return Float.MAX_VALUE
        } else {
            val invD = 1f / dz
            var t1 = (minZ - oz) * invD
            var t2 = (maxZ - oz) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            if (t1 > tMin) tMin = t1
            if (t2 < tMax) tMax = t2
            if (tMin > tMax) return Float.MAX_VALUE
        }

        return if (tMin >= 0f && tMin <= maxDist) tMin else Float.MAX_VALUE
    }
}

class TracerSlot {
    var active = false
    var x0 = 0f; var y0 = 0f; var z0 = 0f
    var x1 = 0f; var y1 = 0f; var z1 = 0f
    var life = 0f
    var maxLife = 0.09f
    var isEnemy = false
}

class TracerPool(capacity: Int = 40) {
    val slots = Array(capacity) { TracerSlot() }
    private var cursor = 0
    var activeCount = 0
        private set

    fun spawn(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        isEnemy: Boolean = false,
        duration: Float = 0.085f
    ) {
        var chosen: TracerSlot? = null
        for (i in slots.indices) {
            val idx = (cursor + i) % slots.size
            if (!slots[idx].active) {
                chosen = slots[idx]
                cursor = (idx + 1) % slots.size
                break
            }
        }
        if (chosen == null) {
            chosen = slots[cursor]
            cursor = (cursor + 1) % slots.size
        }
        chosen.active = true
        chosen.x0 = x0; chosen.y0 = y0; chosen.z0 = z0
        chosen.x1 = x1; chosen.y1 = y1; chosen.z1 = z1
        chosen.life = duration
        chosen.maxLife = duration
        chosen.isEnemy = isEnemy
    }

    fun update(dt: Float) {
        var count = 0
        for (slot in slots) {
            if (slot.active) {
                slot.life -= dt
                if (slot.life <= 0f) {
                    slot.active = false
                } else {
                    count++
                }
            }
        }
        activeCount = count
    }

    fun clear() {
        for (slot in slots) slot.active = false
        activeCount = 0
    }
}

class SparkSlot {
    var active = false
    var x = 0f; var y = 0f; var z = 0f
    var vx = 0f; var vy = 0f; var vz = 0f
    var life = 0f
    var maxLife = 0.25f
    var r = 1f; var g = 0.7f; var b = 0.2f
    var size = 0.08f
}

class SparkPool(capacity: Int = 110) {
    val slots = Array(capacity) { SparkSlot() }
    private var cursor = 0
    var activeCount = 0
        private set

    fun spawnBurst(
        x: Float, y: Float, z: Float,
        count: Int,
        r: Float, g: Float, b: Float,
        speed: Float = 5.5f
    ) {
        for (n in 0 until count) {
            var chosen: SparkSlot? = null
            for (i in slots.indices) {
                val idx = (cursor + i) % slots.size
                if (!slots[idx].active) {
                    chosen = slots[idx]
                    cursor = (idx + 1) % slots.size
                    break
                }
            }
            if (chosen == null) {
                chosen = slots[cursor]
                cursor = (cursor + 1) % slots.size
            }
            // Deterministic fast pseudo-random hash from cursor & n to avoid Random allocations
            val h1 = (((cursor * 73856093) xor (n * 19349663)) and 0xFFFF) / 65535f - 0.5f
            val h2 = (((cursor * 83492791) xor (n * 297121507)) and 0xFFFF) / 65535f
            val h3 = (((cursor * 49979687) xor (n * 15485863)) and 0xFFFF) / 65535f - 0.5f
            val len = sqrt(h1 * h1 + h2 * h2 + h3 * h3).coerceAtLeast(0.01f)

            chosen.active = true
            chosen.x = x; chosen.y = y; chosen.z = z
            chosen.vx = (h1 / len) * speed
            chosen.vy = (h2 / len) * speed + 1.5f
            chosen.vz = (h3 / len) * speed
            chosen.life = 0.22f + h2 * 0.16f
            chosen.maxLife = chosen.life
            chosen.r = r; chosen.g = g; chosen.b = b
            chosen.size = 0.06f + h2 * 0.05f
        }
    }

    fun update(dt: Float) {
        var count = 0
        for (slot in slots) {
            if (slot.active) {
                slot.life -= dt
                if (slot.life <= 0f) {
                    slot.active = false
                } else {
                    slot.vy -= 14f * dt
                    slot.x += slot.vx * dt
                    slot.y += slot.vy * dt
                    slot.z += slot.vz * dt
                    if (slot.y < 0.03f) {
                        slot.y = 0.03f
                        slot.vy = -slot.vy * 0.3f
                    }
                    count++
                }
            }
        }
        activeCount = count
    }

    fun clear() {
        for (slot in slots) slot.active = false
        activeCount = 0
    }
}
