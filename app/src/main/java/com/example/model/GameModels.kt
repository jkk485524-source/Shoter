package com.example.model

enum class GameMode {
    ARENA_3D,
    TOPDOWN_BLITZ
}

enum class CombatScenario {
    WAVE_SURVIVAL,
    TARGET_RANGE
}

enum class CameraPerspective {
    TPP,
    FPP
}

enum class MovementStance {
    STAND,
    CROUCH,
    SPRINT,
    AIRBORNE
}

enum class ScreenRoute {
    LOBBY,
    ARENA_3D,
    TOPDOWN_BLITZ
}

data class EnemyScreenMarker(
    val id: Int,
    val screenX: Float, // normalized 0..1
    val screenY: Float, // normalized 0..1
    val hpFraction: Float,
    val distanceMeters: Float,
    val isMovingBot: Boolean,
    val isHitFlashing: Boolean
)

data class RadarBlip(
    val relX: Float, // -1..1 relative to radar range
    val relZ: Float, // -1..1 relative to radar range
    val isMovingBot: Boolean
)

data class HudTelemetry(
    val hp: Int = 100,
    val maxHp: Int = 100,
    val ammoInMag: Int = 30,
    val magCapacity: Int = 30,
    val reserveAmmo: Int = 180,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val isAds: Boolean = false,
    val isFiring: Boolean = false,
    val perspective: CameraPerspective = CameraPerspective.TPP,
    val stance: MovementStance = MovementStance.STAND,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val wave: Int = 1,
    val score: Int = 0,
    val kills: Int = 0,
    val headshots: Int = 0,
    val enemiesAlive: Int = 0,
    val fps: Int = 90,
    val pooledTracersActive: Int = 0,
    val pooledSparksActive: Int = 0,
    val hitMarkerAlpha: Float = 0f,
    val hitMarkerKill: Boolean = false,
    val damageFlashAlpha: Float = 0f,
    val crosshairSpreadDp: Float = 14f,
    val playerYawDeg: Float = 0f,
    val isGameOver: Boolean = false,
    val isPaused: Boolean = false,
    val enemyMarkers: List<EnemyScreenMarker> = emptyList(),
    val radarBlips: List<RadarBlip> = emptyList()
)

data class PlayerSettings(
    val aimSensitivity: Float = 1.0f,
    val showFps: Boolean = true,
    val soundEnabled: Boolean = true,
    val autoSprint: Boolean = true,
    val best3dScore: Int = 0,
    val bestTopDownScore: Int = 0
)
