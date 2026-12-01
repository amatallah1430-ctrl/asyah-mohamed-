package com.example.game.model

import androidx.compose.runtime.Immutable

enum class GamePhase {
    BRIEFING,
    PLAYING,
    OUTCOME_WIN,
    OUTCOME_LOSE
}

enum class LampMode(val label: String) {
    OFF("DARK"),
    WORK("WORK LAMP"),
    UV("UV BEAM")
}

enum class ActiveOverlay {
    NONE,
    CLIPBOARD,
    CRT_MONITOR,
    BREAKER_PANEL,
    KEYPAD
}

enum class TileType(val isSolid: Boolean, val isGrate: Boolean = false) {
    EMPTY(false, false),
    GRATE(false, true),              // Metal floor grate -> louder footsteps
    WALL_CONCRETE(true),
    WALL_SUBWAY_TILE(true),
    WALL_HAZARD(true),
    WALL_UV_CLUE_A(true),            // UV reveals digits 1-2 of Control Code
    WALL_UV_CLUE_B(true),            // UV reveals digits 3-4 of Control Code
    WALL_CRACK_SOUTH(true),          // Structural crack #1
    WALL_CRACK_EAST(true),           // Structural crack #2
    WALL_CRT_DESK(true),             // Security booth CRT terminal
    WALL_LOCKER(true),               // Hideable security locker
    WALL_BREAKER_BOX(true),          // Wing power distribution panel
    WALL_GENERATOR(true),            // Sublevel diesel generator
    DOOR_CONTROL_LOCKED(true),       // Needs power + 4-digit keypad code
    DOOR_CONTROL_OPEN(false, true),
    WALL_MASTER_CONSOLE(true),       // Control room final interlock switch
    DOOR_LIFT_SEALED(true),          // Extraction lift gate (requires tasks + lift power)
    DOOR_LIFT_OPEN(false, true)
}

enum class SpriteKind {
    ENTITY_MIMIC,
    TRANSIT_DUMMY,
    BEACON,
    PICKUP_FUEL,
    PICKUP_FUSE
}

data class WorldSprite(
    val id: String,
    val kind: SpriteKind,
    var x: Double,
    var y: Double,
    var active: Boolean = true,
    var activated: Boolean = false,
    var label: String = ""
)

enum class StalkerState {
    PATROL,
    INVESTIGATING,
    OBSERVED_FROZEN,
    CREEPING_IN_DARK,
    STUNNED,
    HUNTING
}

enum class PowerWing(val displayName: String) {
    CORRIDOR_LIGHTS("CORRIDOR LIGHTS"),
    CONTROL_ROOM("CONTROL WING"),
    EXTRACTION_LIFT("EXTRACTION LIFT")
}

@Immutable
data class InspectionTasks(
    val beaconsTested: Int = 0,
    val beaconsTotal: Int = 2,
    val cracksLogged: Int = 0,
    val cracksTotal: Int = 2,
    val generatorRestored: Boolean = false,
    val controlRoomAudited: Boolean = false,
    val liftAuthorized: Boolean = false
) {
    val completedCount: Int
        get() = (if (beaconsTested >= beaconsTotal) 1 else 0) +
            (if (cracksLogged >= cracksTotal) 1 else 0) +
            (if (generatorRestored) 1 else 0) +
            (if (controlRoomAudited) 1 else 0) +
            (if (liftAuthorized) 1 else 0)

    val allCoreTasksComplete: Boolean
        get() = beaconsTested >= beaconsTotal &&
            cracksLogged >= cracksTotal &&
            generatorRestored &&
            controlRoomAudited
}

@Immutable
data class InteractTarget(
    val id: String,
    val prompt: String,
    val tileX: Int = -1,
    val tileY: Int = -1
)

@Immutable
data class PaMessage(
    val text: String,
    val isUrgent: Boolean = false,
    val timestamp: Long = 0L
)

enum class CctvChannel(val label: String, val sectorName: String, val camX: Double, val camY: Double, val camAngle: Double) {
    CAM_01("CAM-01", "WEST LOOP GRATE", 2.5, 9.5, -0.35),
    CAM_02("CAM-02", "GENERATOR BAY", 14.5, 16.5, -2.2),
    CAM_03("CAM-03", "CONTROL CORRIDOR", 12.5, 3.5, 0.2)
}

@Immutable
data class GameUiState(
    val phase: GamePhase = GamePhase.BRIEFING,
    val elapsedSeconds: Int = 0,
    val shiftTimeDisplay: String = "05:45 AM",
    val lampMode: LampMode = LampMode.OFF,
    val batteryPercent: Float = 100f,
    val flashCooldownSec: Float = 0f,
    val heartRateBpm: Int = 74,
    val peakHeartRateBpm: Int = 74,
    val isHoldingBreath: Boolean = false,
    val isHidingInLocker: Boolean = false,
    val stareExposure: Float = 0f,          // 0..1 ("Don't watch too long")
    val proximityDanger: Float = 0f,        // 0..1 (Radio static & VHS glitch)
    val stalkerState: StalkerState = StalkerState.PATROL,
    val isOnGrate: Boolean = false,
    val noiseLevel: Float = 0f,
    val tasks: InspectionTasks = InspectionTasks(),
    val hasFuse: Boolean = false,
    val hasFuel: Boolean = false,
    val controlCode: String = "4829",
    val discoveredCodeFirstHalf: String? = null,
    val discoveredCodeSecondHalf: String? = null,
    val controlDoorUnlocked: Boolean = false,
    val poweredWings: Set<PowerWing> = setOf(PowerWing.CORRIDOR_LIGHTS),
    val generatorFuelLoaded: Boolean = false,
    val generatorFuseLoaded: Boolean = false,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val activeCctvChannel: CctvChannel = CctvChannel.CAM_01,
    val keypadInput: String = "",
    val keypadError: String? = null,
    val interactTarget: InteractTarget? = null,
    val paMessage: PaMessage? = null,
    val audioEnabled: Boolean = true,
    val lossReason: String = "",
    val playerGridX: Int = 3,
    val playerGridY: Int = 2,
    val playerAngle: Double = 0.0,
    val frameTick: Long = 0L
)
