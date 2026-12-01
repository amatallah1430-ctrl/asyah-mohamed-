package com.example.game.engine

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.BinauralAudioEngine
import com.example.game.map.RedlineFacilityMap
import com.example.game.model.ActiveOverlay
import com.example.game.model.CctvChannel
import com.example.game.model.GamePhase
import com.example.game.model.GameUiState
import com.example.game.model.InspectionTasks
import com.example.game.model.InteractTarget
import com.example.game.model.LampMode
import com.example.game.model.PaMessage
import com.example.game.model.PowerWing
import com.example.game.model.SpriteKind
import com.example.game.model.StalkerState
import com.example.game.model.TileType
import com.example.game.model.WorldSprite
import com.example.game.render.FirstPersonRaycaster
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    val raycaster = FirstPersonRaycaster()
    val cctvFrameCounter = mutableStateOf(0L)
    val viewportFrameCounter = mutableStateOf(0L)

    private val map = RedlineFacilityMap()
    private val audioEngine = BinauralAudioEngine()
    private var sprites: MutableList<WorldSprite> = map.createInitialSprites()

    // Continuous simulation state
    private var playerX = 3.5
    private var playerY = 3.0
    private var playerAngle = 0.0 // Facing East out of Security Booth
    private var walkBobPhase = 0.0
    private var stepAccum = 0.0

    // Input axes (-1..1)
    @Volatile private var inputMoveForward = 0f
    @Volatile private var inputMoveStrafe = 0f
    @Volatile private var pendingLookDelta = 0f
    @Volatile private var inputTurnKey = 0f

    // Stalker AI state
    private var patrolIdx = 0
    private var stalkerStepAccum = 0.0
    private var stalkerStunTimer = 0f
    private var investigateX = 10.5
    private var investigateY = 2.5
    private var investigateTimer = 0f
    private var dummySwapCooldown = 8f
    private var flashIntensity = 0f
    private var eyelidProgress = 0f
    private var preHidePos = Triple(2.5, 4.5, 0.0)
    private var lockerCooldown = 0f

    private var simTimeAccum = 0f
    private var paCooldown = 0f
    private var triggeredPaMilestones = mutableSetOf<String>()

    private var loopJob: Job? = null

    init {
        audioEngine.start()
    }

    fun onAppPause() {
        audioEngine.inGameplay = false
    }

    fun onAppResume() {
        audioEngine.inGameplay = (_uiState.value.phase == GamePhase.PLAYING)
    }

    fun toggleAudio() {
        val next = !_uiState.value.audioEnabled
        audioEngine.setAudioEnabled(next)
        _uiState.update { it.copy(audioEnabled = next) }
    }

    fun startNewShift() {
        map.resetDynamicTiles()
        sprites = map.createInitialSprites()
        playerX = 3.5
        playerY = 3.0
        playerAngle = 0.0
        walkBobPhase = 0.0
        stepAccum = 0.0
        patrolIdx = 0
        stalkerStepAccum = 0.0
        stalkerStunTimer = 0f
        investigateTimer = 0f
        flashIntensity = 0f
        eyelidProgress = 0f
        lockerCooldown = 0f
        simTimeAccum = 0f
        paCooldown = 0f
        triggeredPaMilestones.clear()

        // Generate fresh 4-digit Control Room code for this run
        val code = (1..4).map { Random.nextInt(1, 10) }.joinToString("")

        _uiState.value = GameUiState(
            phase = GamePhase.PLAYING,
            controlCode = code,
            audioEnabled = _uiState.value.audioEnabled,
            paMessage = PaMessage(
                text = "PA // GOOD MORNING, INSPECTOR VANCE. COMPLETE SUBLEVEL 04 AUDIT BEFORE 06:00 AM.",
                isUrgent = false,
                timestamp = System.currentTimeMillis()
            )
        )
        audioEngine.inGameplay = true
        audioEngine.triggerPaChime()

        startLoop()
    }

    fun abortToBriefing() {
        loopJob?.cancel()
        audioEngine.inGameplay = false
        _uiState.update { it.copy(phase = GamePhase.BRIEFING, activeOverlay = ActiveOverlay.NONE) }
    }

    private fun startLoop() {
        loopJob?.cancel()
        loopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive) {
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000.0f).coerceIn(0.005f, 0.05f)
                lastNs = now

                val state = _uiState.value
                if (state.phase == GamePhase.PLAYING) {
                    stepSimulation(dt)
                }
                delay(16L) // ~60fps cap
            }
        }
    }

    fun setMovementInput(forward: Float, strafe: Float) {
        inputMoveForward = forward.coerceIn(-1f, 1f)
        inputMoveStrafe = strafe.coerceIn(-1f, 1f)
    }

    fun addLookDelta(deltaRad: Float) {
        pendingLookDelta += deltaRad
    }

    fun setKeyTurn(turnDir: Float) {
        inputTurnKey = turnDir.coerceIn(-1f, 1f)
    }

    fun cycleLampMode() {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING || state.activeOverlay != ActiveOverlay.NONE) return
        val next = when (state.lampMode) {
            LampMode.OFF -> if (state.batteryPercent > 1f) LampMode.WORK else LampMode.OFF
            LampMode.WORK -> if (state.batteryPercent > 1f) LampMode.UV else LampMode.OFF
            LampMode.UV -> LampMode.OFF
        }
        audioEngine.triggerSwitchClick()
        _uiState.update { it.copy(lampMode = next) }
    }

    fun selectLampMode(mode: LampMode) {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING) return
        val effective = if (mode != LampMode.OFF && state.batteryPercent <= 1f) LampMode.OFF else mode
        if (effective != state.lampMode) {
            audioEngine.triggerSwitchClick()
            _uiState.update { it.copy(lampMode = effective) }
        }
    }

    fun triggerCameraFlash() {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING || state.activeOverlay != ActiveOverlay.NONE) return
        if (state.flashCooldownSec > 0f || state.batteryPercent < 6f) return

        flashIntensity = 1.0f
        audioEngine.triggerCameraFlash()
        vibratePulse(45L)

        // Check if Specimen-04 is in front & within 7.5m -> Stun!
        val mimic = sprites.firstOrNull { it.kind == SpriteKind.ENTITY_MIMIC }
        if (mimic != null) {
            val dx = mimic.x - playerX
            val dy = mimic.y - playerY
            val dist = hypot(dx, dy)
            val angDiff = abs(normalizeAngle(atan2(dy, dx) - playerAngle))
            if (dist < 7.8 && angDiff < 0.72 && map.hasLineOfSight(playerX, playerY, mimic.x, mimic.y)) {
                stalkerStunTimer = 4.0f
                _uiState.update {
                    it.copy(
                        stalkerState = StalkerState.STUNNED,
                        stareExposure = 0f,
                        paMessage = PaMessage("FLASH DISCHARGE // SPECIMEN-04 STUNNED", isUrgent = false, timestamp = System.currentTimeMillis())
                    )
                }
            }
        }

        _uiState.update {
            it.copy(
                flashCooldownSec = 7.5f,
                batteryPercent = (it.batteryPercent - 5f).coerceAtLeast(0f)
            )
        }
    }

    fun setHoldBreath(holding: Boolean) {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING) return
        _uiState.update { it.copy(isHoldingBreath = holding) }
    }

    fun toggleClipboard() {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING) return
        audioEngine.triggerSwitchClick()
        val next = if (state.activeOverlay == ActiveOverlay.CLIPBOARD) ActiveOverlay.NONE else ActiveOverlay.CLIPBOARD
        _uiState.update { it.copy(activeOverlay = next) }
    }

    fun closeOverlay() {
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.NONE, keypadError = null) }
    }

    fun selectCctvChannel(channel: CctvChannel) {
        audioEngine.triggerSwitchClick()
        _uiState.update { it.copy(activeCctvChannel = channel) }
        renderCurrentCctv()
    }

    fun togglePowerWing(wing: PowerWing) {
        val state = _uiState.value
        if (!state.tasks.generatorRestored && wing != PowerWing.CORRIDOR_LIGHTS) {
            _uiState.update {
                it.copy(
                    paMessage = PaMessage("BREAKER FAULT // RESTORE GENERATOR IN SE BAY FIRST", isUrgent = true, timestamp = System.currentTimeMillis())
                )
            }
            return
        }
        audioEngine.triggerSwitchClick()
        val current = state.poweredWings.toMutableSet()
        if (current.contains(wing)) {
            current.remove(wing)
        } else {
            // Maximum 2 wings powered simultaneously!
            if (current.size >= 2) {
                // Shed oldest / non-selected wing (prefer shedding corridor lights first)
                val toDrop = if (current.contains(PowerWing.CORRIDOR_LIGHTS)) {
                    PowerWing.CORRIDOR_LIGHTS
                } else {
                    current.first()
                }
                current.remove(toDrop)
            }
            current.add(wing)
        }
        _uiState.update { it.copy(poweredWings = current) }
    }

    fun pressKeypadDigit(digit: String) {
        audioEngine.triggerKeypadBeep()
        val current = _uiState.value.keypadInput
        if (current.length < 4) {
            val next = current + digit
            _uiState.update { it.copy(keypadInput = next, keypadError = null) }
        }
    }

    fun clearKeypad() {
        audioEngine.triggerSwitchClick()
        _uiState.update { it.copy(keypadInput = "", keypadError = null) }
    }

    fun submitKeypad() {
        val state = _uiState.value
        if (state.keypadInput == state.controlCode) {
            audioEngine.triggerPaChime()
            map.setTile(13, 2, TileType.DOOR_CONTROL_OPEN)
            _uiState.update {
                it.copy(
                    controlDoorUnlocked = true,
                    activeOverlay = ActiveOverlay.NONE,
                    keypadInput = "",
                    keypadError = null,
                    paMessage = PaMessage("CONTROL ROOM ACCESS GRANTED. AUDIT MASTER CONSOLE.", isUrgent = false, timestamp = System.currentTimeMillis())
                )
            }
        } else {
            audioEngine.triggerSwitchClick()
            vibratePulse(60L)
            _uiState.update {
                it.copy(
                    keypadInput = "",
                    keypadError = "ACCESS DENIED // INVALID UV CODE"
                )
            }
        }
    }

    fun interact() {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING) return

        // Exit locker if currently hiding
        if (state.isHidingInLocker) {
            if (lockerCooldown <= 0f) {
                audioEngine.triggerSwitchClick()
                playerX = preHidePos.first
                playerY = preHidePos.second
                playerAngle = preHidePos.third
                lockerCooldown = 0.6f
                _uiState.update { it.copy(isHidingInLocker = false) }
            }
            return
        }

        val target = state.interactTarget ?: return
        when {
            target.id == "crt_desk" -> {
                audioEngine.triggerSwitchClick()
                renderCurrentCctv()
                _uiState.update { it.copy(activeOverlay = ActiveOverlay.CRT_MONITOR) }
            }
            target.id.startsWith("locker_") -> {
                audioEngine.triggerSwitchClick()
                val key = target.tileX to target.tileY
                preHidePos = map.lockerReturnSpots[key] ?: Triple(playerX, playerY, playerAngle)
                lockerCooldown = 0.5f
                // Stepping inside locker hides you if lamp is off or entity isn't right in front
                _uiState.update {
                    it.copy(
                        isHidingInLocker = true,
                        lampMode = LampMode.OFF,
                        stareExposure = 0f
                    )
                }
            }
            target.id == "pickup_fuse" -> {
                audioEngine.triggerSwitchClick()
                sprites.firstOrNull { it.id == "pickup_fuse" }?.active = false
                _uiState.update {
                    it.copy(
                        hasFuse = true,
                        paMessage = PaMessage("COLLECTED 80A CERAMIC FUSE", isUrgent = false, timestamp = System.currentTimeMillis())
                    )
                }
            }
            target.id == "pickup_fuel" -> {
                audioEngine.triggerSwitchClick()
                sprites.firstOrNull { it.id == "pickup_fuel" }?.active = false
                _uiState.update {
                    it.copy(
                        hasFuel = true,
                        paMessage = PaMessage("COLLECTED DIESEL FUEL CANISTER", isUrgent = false, timestamp = System.currentTimeMillis())
                    )
                }
            }
            target.id.startsWith("beacon_") -> {
                val beacon = sprites.firstOrNull { it.id == target.id }
                if (beacon != null && !beacon.activated) {
                    beacon.activated = true
                    audioEngine.triggerBeaconAlarm()
                    // Beacon sound attracts Specimen-04 toward this spot!
                    investigateX = beacon.x
                    investigateY = beacon.y
                    investigateTimer = 7.0f
                    val tested = sprites.count { it.kind == SpriteKind.BEACON && it.activated }
                    _uiState.update {
                        it.copy(
                            tasks = it.tasks.copy(beaconsTested = tested),
                            paMessage = PaMessage("BEACON TESTED ($tested/2) // SOUND ALERT DETECTED", isUrgent = true, timestamp = System.currentTimeMillis())
                        )
                    }
                }
            }
            target.id == "crack_south" || target.id == "crack_east" -> {
                val newTile = TileType.WALL_SUBWAY_TILE // Mark logged by replacing crack state cleanly or tracking via flag
                map.setTile(target.tileX, target.tileY, newTile)
                audioEngine.triggerCameraFlash()
                flashIntensity = 0.45f
                val logged = (state.tasks.cracksLogged + 1).coerceAtMost(2)
                _uiState.update {
                    it.copy(
                        tasks = it.tasks.copy(cracksLogged = logged),
                        paMessage = PaMessage("STRUCTURAL FISSURE LOGGED ($logged/2)", isUrgent = false, timestamp = System.currentTimeMillis())
                    )
                }
            }
            target.id == "generator" -> {
                if (!state.tasks.generatorRestored) {
                    if (!state.hasFuse || !state.hasFuel) {
                        val missing = buildList {
                            if (!state.hasFuse) add("80A FUSE (SW TUNNEL)")
                            if (!state.hasFuel) add("DIESEL FUEL (EAST MAINT.)")
                        }.joinToString(" & ")
                        audioEngine.triggerSwitchClick()
                        _uiState.update {
                            it.copy(
                                paMessage = PaMessage("GENERATOR REQUIRES: $missing", isUrgent = true, timestamp = System.currentTimeMillis())
                            )
                        }
                    } else {
                        audioEngine.triggerPaChime()
                        vibratePulse(80L)
                        investigateX = 16.5
                        investigateY = 14.0
                        investigateTimer = 8.0f
                        _uiState.update {
                            it.copy(
                                generatorFuelLoaded = true,
                                generatorFuseLoaded = true,
                                tasks = it.tasks.copy(generatorRestored = true),
                                paMessage = PaMessage("PA // GENERATOR ONLINE, INSPECTOR VANCE. ROUTE WING POWER AT BREAKER.", isUrgent = false, timestamp = System.currentTimeMillis())
                            )
                        }
                    }
                }
            }
            target.id == "breaker_box" -> {
                audioEngine.triggerSwitchClick()
                _uiState.update { it.copy(activeOverlay = ActiveOverlay.BREAKER_PANEL) }
            }
            target.id == "control_door" -> {
                if (!state.poweredWings.contains(PowerWing.CONTROL_ROOM)) {
                    audioEngine.triggerSwitchClick()
                    _uiState.update {
                        it.copy(
                            paMessage = PaMessage("DOOR UNPOWERED // ROUTE POWER TO CONTROL WING AT BREAKER", isUrgent = true, timestamp = System.currentTimeMillis())
                        )
                    }
                } else {
                    audioEngine.triggerSwitchClick()
                    _uiState.update { it.copy(activeOverlay = ActiveOverlay.KEYPAD, keypadInput = "", keypadError = null) }
                }
            }
            target.id == "master_console" -> {
                if (!state.tasks.controlRoomAudited) {
                    audioEngine.triggerPaChime()
                    vibratePulse(70L)
                    _uiState.update {
                        it.copy(
                            tasks = it.tasks.copy(controlRoomAudited = true, liftAuthorized = true),
                            paMessage = PaMessage("PA // VANCE... WHY ARE YOU STILL LOOKING? EXTRACTION LIFT AUTHORIZED — ROUTE LIFT POWER NOW.", isUrgent = true, timestamp = System.currentTimeMillis())
                        )
                    }
                }
            }
            target.id == "lift_gate" -> {
                if (!state.tasks.allCoreTasksComplete) {
                    audioEngine.triggerSwitchClick()
                    _uiState.update {
                        it.copy(
                            paMessage = PaMessage("LIFT SEALED // COMPLETE ALL AUDIT TASKS FIRST (${state.tasks.completedCount}/5)", isUrgent = true, timestamp = System.currentTimeMillis())
                        )
                    }
                } else if (!state.poweredWings.contains(PowerWing.EXTRACTION_LIFT)) {
                    audioEngine.triggerSwitchClick()
                    _uiState.update {
                        it.copy(
                            paMessage = PaMessage("LIFT UNPOWERED // ROUTE POWER TO EXTRACTION LIFT AT BREAKER", isUrgent = true, timestamp = System.currentTimeMillis())
                        )
                    }
                } else {
                    // WIN!
                    audioEngine.triggerPaChime()
                    audioEngine.inGameplay = false
                    _uiState.update {
                        it.copy(
                            phase = GamePhase.OUTCOME_WIN,
                            shiftTimeDisplay = "06:00 AM"
                        )
                    }
                }
            }
        }
    }

    private fun stepSimulation(dt: Float) {
        val state = _uiState.value
        simTimeAccum += dt
        if (lockerCooldown > 0f) lockerCooldown -= dt
        if (paCooldown > 0f) paCooldown -= dt
        if (flashIntensity > 0f) flashIntensity = (flashIntensity - dt * 1.9f).coerceAtLeast(0f)

        // Pause movement while looking at overlays, though entity tension keeps ticking slowly!
        val overlayOpen = state.activeOverlay != ActiveOverlay.NONE

        // 1. Update Look Rotation
        if (!overlayOpen && !state.isHidingInLocker) {
            val keyTurnSpeed = 2.15f
            playerAngle = normalizeAngle(playerAngle + pendingLookDelta + inputTurnKey * keyTurnSpeed * dt)
        }
        pendingLookDelta = 0f

        // 2. Player Movement & Wall Sliding Collision
        var currentSpeed = 0.0
        if (!overlayOpen && !state.isHidingInLocker) {
            val mag = hypot(inputMoveForward.toDouble(), inputMoveStrafe.toDouble()).coerceAtMost(1.0)
            if (mag > 0.08) {
                val baseSpeed = if (mag > 0.78) 3.15 else 2.05 // Sprint above 78% thumb push
                val dirX = cos(playerAngle)
                val dirY = sin(playerAngle)
                val rightX = -dirY
                val rightY = dirX

                val moveVx = (dirX * inputMoveForward + rightX * inputMoveStrafe) * baseSpeed * dt
                val moveVy = (dirY * inputMoveForward + rightY * inputMoveStrafe) * baseSpeed * dt

                val nextX = playerX + moveVx
                if (map.isWalkable(nextX, playerY)) {
                    playerX = nextX
                }
                val nextY = playerY + moveVy
                if (map.isWalkable(playerX, nextY)) {
                    playerY = nextY
                }

                currentSpeed = baseSpeed * mag
                walkBobPhase += dt * (if (mag > 0.78) 12.5 else 8.2)
                stepAccum += dt * (if (mag > 0.78) 2.75 else 1.85)
                if (stepAccum >= 1.0) {
                    stepAccum = 0.0
                    val onGrate = map.getTile(playerX.toInt(), playerY.toInt()).isGrate
                    audioEngine.triggerPlayerStep(onGrate)
                }
            }
        }

        val onGrate = map.getTile(playerX.toInt(), playerY.toInt()).isGrate
        val noiseLevel = when {
            state.isHidingInLocker -> 0f
            currentSpeed > 2.4 && onGrate -> 1.0f
            currentSpeed > 2.4 -> 0.72f
            currentSpeed > 0.2 && onGrate -> 0.60f
            currentSpeed > 0.2 -> 0.28f
            else -> 0.04f
        }

        // 3. Battery Management (drain on lamps, slow trickle recharge inside Security Booth when generator or lights on)
        var battery = state.batteryPercent
        var lampMode = state.lampMode
        when (lampMode) {
            LampMode.WORK -> battery = (battery - dt * 1.45f).coerceAtLeast(0f)
            LampMode.UV -> battery = (battery - dt * 1.85f).coerceAtLeast(0f)
            LampMode.OFF -> {
                val inBooth = playerX < 5.0 && playerY < 5.0
                if (inBooth && battery < 100f) {
                    battery = (battery + dt * 4.5f).coerceAtMost(100f)
                }
            }
        }
        if (battery <= 0.1f && lampMode != LampMode.OFF) {
            lampMode = LampMode.OFF
            audioEngine.triggerSwitchClick()
        }

        val flashCooldown = (state.flashCooldownSec - dt).coerceAtLeast(0f)

        // 4. Eyelid closing animation
        eyelidProgress = if (state.isHoldingBreath) {
            (eyelidProgress + dt * 6.5f).coerceAtMost(0.96f)
        } else {
            (eyelidProgress - dt * 7.5f).coerceAtLeast(0f)
        }

        // 5. UV Wall Clue Auto-Recording when looking directly at clue walls with UV Beam
        var clueFirst = state.discoveredCodeFirstHalf
        var clueSecond = state.discoveredCodeSecondHalf
        if (lampMode == LampMode.UV || flashIntensity > 0.35f) {
            val hitTile = castCenterInteractRay(maxDist = 4.2)
            if (hitTile?.first == TileType.WALL_UV_CLUE_A && clueFirst == null) {
                clueFirst = state.controlCode.take(2)
                audioEngine.triggerPaChime()
            } else if (hitTile?.first == TileType.WALL_UV_CLUE_B && clueSecond == null) {
                clueSecond = state.controlCode.drop(2).take(2)
                audioEngine.triggerPaChime()
            }
        }

        // 6. Specimen-04 AI + Observation Rule + Transit Dummies
        val corridorLightsOn = state.poweredWings.contains(PowerWing.CORRIDOR_LIGHTS)
        val mimic = sprites.first { it.kind == SpriteKind.ENTITY_MIMIC }
        val dx = mimic.x - playerX
        val dy = mimic.y - playerY
        val distToPlayer = hypot(dx, dy)
        val angleToEntity = atan2(dy, dx)
        val angleDiff = abs(normalizeAngle(angleToEntity - playerAngle))
        val entityInFov = angleDiff < 0.52 && !state.isHoldingBreath && !state.isHidingInLocker
        val hasLoS = map.hasLineOfSight(playerX, playerY, mimic.x, mimic.y)

        val entityIlluminated = entityInFov && hasLoS && (lampMode == LampMode.WORK || (corridorLightsOn && distToPlayer < 6.2))
        var stareExposure = state.stareExposure
        var stalkerState = state.stalkerState

        if (stalkerStunTimer > 0f) {
            stalkerStunTimer -= dt
            stalkerState = StalkerState.STUNNED
            stareExposure = (stareExposure - dt * 1.2f).coerceAtLeast(0f)
        } else if (entityIlluminated && distToPlayer < 8.5) {
            // "Don't Watch Too Long" — freezes under Work Lamp, but staring builds cognitive static!
            stalkerState = StalkerState.OBSERVED_FROZEN
            stareExposure = (stareExposure + dt * 0.28f).coerceAtMost(1f)
            if (stareExposure >= 1f) {
                // Punish over-staring with an instant lunge closer!
                stareExposure = 0.25f
                stalkerState = StalkerState.HUNTING
                audioEngine.triggerScareStinger()
                vibratePulse(140L)
                moveEntityToward(mimic, playerX, playerY, speed = 3.8, dt = 0.35f)
            }
        } else {
            stareExposure = (stareExposure - dt * (if (state.isHoldingBreath) 1.5f else 0.7f)).coerceAtLeast(0f)

            // Detection from Light or Sound
            val lightAlertRange = when (lampMode) {
                LampMode.WORK -> 8.2
                LampMode.UV -> 6.8
                LampMode.OFF -> 1.8
            }
            val soundAlertRange = 2.0 + noiseLevel * 7.5
            val spottedByLight = !state.isHidingInLocker && hasLoS && distToPlayer < lightAlertRange
            val heardPlayer = !state.isHidingInLocker && distToPlayer < soundAlertRange && noiseLevel > 0.45f

            if (spottedByLight) {
                investigateX = playerX
                investigateY = playerY
                investigateTimer = 5.0f
                stalkerState = if (!entityInFov && hasLoS) StalkerState.CREEPING_IN_DARK else StalkerState.HUNTING
            } else if (heardPlayer) {
                investigateX = playerX
                investigateY = playerY
                investigateTimer = 4.5f
                stalkerState = StalkerState.INVESTIGATING
            } else if (investigateTimer > 0f) {
                investigateTimer -= dt
                stalkerState = StalkerState.INVESTIGATING
            } else {
                stalkerState = StalkerState.PATROL
            }

            // Move entity according to AI state
            val moveSpeed = when (stalkerState) {
                StalkerState.HUNTING -> if (state.tasks.controlRoomAudited) 2.05 else 1.75
                StalkerState.CREEPING_IN_DARK -> 2.15
                StalkerState.INVESTIGATING -> 1.45
                StalkerState.PATROL -> 1.15
                else -> 0.0
            }

            if (moveSpeed > 0.0) {
                val targetPos = when (stalkerState) {
                    StalkerState.PATROL -> map.patrolWaypoints[patrolIdx]
                    else -> investigateX to investigateY
                }
                val reached = moveEntityToward(mimic, targetPos.first, targetPos.second, moveSpeed, dt)
                if (reached && stalkerState == StalkerState.PATROL) {
                    patrolIdx = (patrolIdx + 1) % map.patrolWaypoints.size
                }
                if (reached && stalkerState == StalkerState.INVESTIGATING) {
                    investigateTimer = 0f
                }

                // Entity spatialized footsteps
                stalkerStepAccum += dt * moveSpeed * 1.15
                if (stalkerStepAccum >= 1.0) {
                    stalkerStepAccum = 0.0
                    val relAng = normalizeAngle(angleToEntity - playerAngle)
                    val pan = sin(relAng).toFloat()
                    val vol = (1.0f - (distToPlayer.toFloat() / 13f)).coerceIn(0f, 1f)
                    if (vol > 0.05f) {
                        audioEngine.triggerEntityStep(pan, vol)
                    }
                }
            }
        }

        // Check Catch / Lose condition
        val newDist = hypot(mimic.x - playerX, mimic.y - playerY)
        if (!state.isHidingInLocker && newDist < 0.72 && stalkerStunTimer <= 0f) {
            audioEngine.triggerScareStinger()
            audioEngine.inGameplay = false
            vibratePulse(260L)
            _uiState.update {
                it.copy(
                    phase = GamePhase.OUTCOME_LOSE,
                    lossReason = if (stareExposure > 0.6f) {
                        "YOU WATCHED SPECIMEN-04 TOO LONG."
                    } else {
                        "SPECIMEN-04 INTERCEPTED YOU IN SUBLEVEL 04."
                    }
                )
            }
            return
        }

        // Transit Dummies reposition subtly when out of sight!
        dummySwapCooldown -= dt
        if (dummySwapCooldown <= 0f) {
            dummySwapCooldown = 9f + Random.nextFloat() * 6f
            repositionDummiesOutOfSight()
        }

        // 7. Heart Rate, Proximity Danger, & Binaural Audio Sync
        val proximityDanger = (1.0f - (newDist.toFloat() / 10.5f)).coerceIn(0f, 1f)
        val targetBpm = (72 + proximityDanger * 72 + stareExposure * 36 + (if (currentSpeed > 2.4) 16 else 0)).toInt().coerceIn(68, 178)
        val smoothedBpm = ((state.heartRateBpm * 0.94f) + (targetBpm * 0.06f)).toInt()
        val peakBpm = maxOf(state.peakHeartRateBpm, smoothedBpm)

        val relEntityAngle = normalizeAngle(angleToEntity - playerAngle)
        audioEngine.proximityDanger = proximityDanger
        audioEngine.entityStereoPan = sin(relEntityAngle).toFloat()
        audioEngine.heartRateBpm = smoothedBpm
        audioEngine.isHoldingBreath = state.isHoldingBreath
        audioEngine.corridorLightsOn = corridorLightsOn
        audioEngine.generatorRunning = state.tasks.generatorRestored
        val genDx = 18.0 - playerX
        val genDy = 14.0 - playerY
        audioEngine.generatorDistance = hypot(genDx, genDy).toFloat()
        audioEngine.generatorPan = sin(normalizeAngle(atan2(genDy, genDx) - playerAngle)).toFloat()
        audioEngine.stalkerState = stalkerState
        audioEngine.stareExposure = stareExposure

        // 8. Periodic Psychological PA Broadcasts addressing Inspector Vance
        if (paCooldown <= 0f) {
            if (!corridorLightsOn && triggeredPaMilestones.add("lights_cut")) {
                triggerPa("PA // LIGHTING OFFLINE, VANCE. SOMETHING IN WEST LOOP PREFERS THE DARK.", urgent = true)
            } else if (proximityDanger > 0.72f && triggeredPaMilestones.add("close_warning")) {
                triggerPa("PA // BIOMETRIC SPIKE DETECTED NEAR CAM-07. DO NOT BLINK. DO NOT STARE.", urgent = true)
            }
        }

        // 9. Compute Interact Target
        val interactTarget = if (state.isHidingInLocker) {
            InteractTarget("exit_locker", "EXIT LOCKER")
        } else {
            findInteractTarget(state)
        }

        // 10. Shift Clock (05:45 AM -> 05:59 AM based on elapsed time + progress)
        val elapsedSec = simTimeAccum.toInt()
        val progressMin = state.tasks.completedCount * 2 + (elapsedSec / 40).coerceAtMost(6)
        val displayMinute = (45 + progressMin).coerceAtMost(59)
        val clockStr = "05:${displayMinute.toString().padStart(2, '0')} AM"

        val frameTick = state.frameTick + 1L

        // 11. Render 3D First-Person Frame (and CCTV if CRT Monitor is open!)
        val bobOffset = sin(walkBobPhase) * (if (currentSpeed > 2.4) 3.5 else if (currentSpeed > 0.2) 1.8 else 0.35)
        raycaster.renderFrame(
            map = map,
            sprites = sprites,
            camX = playerX,
            camY = playerY,
            camAngle = playerAngle,
            bobOffsetPx = bobOffset,
            lampMode = lampMode,
            batteryPercent = battery,
            flashIntensity = flashIntensity,
            corridorLightsOn = corridorLightsOn,
            controlDoorPowered = state.poweredWings.contains(PowerWing.CONTROL_ROOM),
            liftPowered = state.poweredWings.contains(PowerWing.EXTRACTION_LIFT),
            liftAuthorized = state.tasks.liftAuthorized,
            generatorRunning = state.tasks.generatorRestored,
            stalkerState = stalkerState,
            proximityDanger = proximityDanger,
            stareExposure = stareExposure,
            eyelidCloseProgress = eyelidProgress,
            isHidingInLocker = state.isHidingInLocker,
            controlCode = state.controlCode,
            frameTick = frameTick
        )
        viewportFrameCounter.value = frameTick

        if (state.activeOverlay == ActiveOverlay.CRT_MONITOR && frameTick % 2L == 0L) {
            renderCurrentCctv(frameTick)
        }

        _uiState.update {
            it.copy(
                elapsedSeconds = elapsedSec,
                shiftTimeDisplay = clockStr,
                lampMode = lampMode,
                batteryPercent = battery,
                flashCooldownSec = flashCooldown,
                heartRateBpm = smoothedBpm,
                peakHeartRateBpm = peakBpm,
                stareExposure = stareExposure,
                proximityDanger = proximityDanger,
                stalkerState = stalkerState,
                isOnGrate = onGrate,
                noiseLevel = noiseLevel,
                discoveredCodeFirstHalf = clueFirst,
                discoveredCodeSecondHalf = clueSecond,
                interactTarget = interactTarget,
                playerGridX = playerX.toInt(),
                playerGridY = playerY.toInt(),
                playerAngle = playerAngle,
                frameTick = frameTick
            )
        }
    }

    private fun renderCurrentCctv(tick: Long = _uiState.value.frameTick) {
        val state = _uiState.value
        raycaster.renderCctvFeed(
            channel = state.activeCctvChannel,
            map = map,
            sprites = sprites,
            corridorLightsOn = state.poweredWings.contains(PowerWing.CORRIDOR_LIGHTS),
            generatorRunning = state.tasks.generatorRestored,
            stalkerState = state.stalkerState,
            controlCode = state.controlCode,
            frameTick = tick
        )
        cctvFrameCounter.value = tick
    }

    private fun triggerPa(text: String, urgent: Boolean) {
        paCooldown = 14f
        audioEngine.triggerPaChime()
        _uiState.update {
            it.copy(paMessage = PaMessage(text, isUrgent = urgent, timestamp = System.currentTimeMillis()))
        }
    }

    private fun moveEntityToward(entity: WorldSprite, tx: Double, ty: Double, speed: Double, dt: Float): Boolean {
        val dx = tx - entity.x
        val dy = ty - entity.y
        val dist = hypot(dx, dy)
        if (dist < 0.35) return true

        val step = (speed * dt).coerceAtMost(dist)
        val vx = (dx / dist) * step
        val vy = (dy / dist) * step

        val nx = entity.x + vx
        if (map.isWalkable(nx, entity.y, radius = 0.22)) {
            entity.x = nx
        }
        val ny = entity.y + vy
        if (map.isWalkable(entity.x, ny, radius = 0.22)) {
            entity.y = ny
        }
        return false
    }

    private fun repositionDummiesOutOfSight() {
        val dummySpots = listOf(
            9.5 to 3.5,
            2.4 to 11.5,
            6.5 to 14.2,
            15.5 to 9.5,
            8.5 to 8.5
        )
        for (dummy in sprites.filter { it.kind == SpriteKind.TRANSIT_DUMMY }) {
            val dToPlayer = hypot(dummy.x - playerX, dummy.y - playerY)
            val angDiff = abs(normalizeAngle(atan2(dummy.y - playerY, dummy.x - playerX) - playerAngle))
            if (dToPlayer > 3.8 && (angDiff > 0.85 || !map.hasLineOfSight(playerX, playerY, dummy.x, dummy.y))) {
                val candidate = dummySpots.random()
                val candDist = hypot(candidate.first - playerX, candidate.second - playerY)
                if (candDist > 4.2) {
                    dummy.x = candidate.first
                    dummy.y = candidate.second
                }
            }
        }
    }

    private fun findInteractTarget(state: GameUiState): InteractTarget? {
        // 1. Check nearby pickups or beacons in front/near player
        for (sprite in sprites.filter { it.active }) {
            if (sprite.kind == SpriteKind.ENTITY_MIMIC || sprite.kind == SpriteKind.TRANSIT_DUMMY) continue
            val d = hypot(sprite.x - playerX, sprite.y - playerY)
            if (d < 1.55) {
                when (sprite.kind) {
                    SpriteKind.PICKUP_FUSE -> return InteractTarget("pickup_fuse", "TAKE 80A CERAMIC FUSE")
                    SpriteKind.PICKUP_FUEL -> return InteractTarget("pickup_fuel", "TAKE DIESEL CANISTER")
                    SpriteKind.BEACON -> if (!sprite.activated) {
                        return InteractTarget(sprite.id, "TEST ${sprite.label}")
                    }
                    else -> {}
                }
            }
        }

        // 2. Raycast center view up to 1.85m for wall consoles/doors/cracks/lockers
        val hit = castCenterInteractRay(maxDist = 1.85) ?: return null
        val (tile, gx, gy) = hit
        return when (tile) {
            TileType.WALL_CRT_DESK -> InteractTarget("crt_desk", "USE SECURITY CRT MONITOR", gx, gy)
            TileType.WALL_LOCKER -> InteractTarget("locker_${gx}_${gy}", "HIDE IN SECURITY LOCKER", gx, gy)
            TileType.WALL_CRACK_SOUTH -> InteractTarget("crack_south", "LOG STRUCTURAL CRACK", gx, gy)
            TileType.WALL_CRACK_EAST -> InteractTarget("crack_east", "LOG STRUCTURAL CRACK", gx, gy)
            TileType.WALL_BREAKER_BOX -> InteractTarget("breaker_box", "OPEN POWER BREAKER", gx, gy)
            TileType.WALL_GENERATOR -> if (!state.tasks.generatorRestored) {
                InteractTarget("generator", "RESTORE DIESEL GENERATOR", gx, gy)
            } else null
            TileType.DOOR_CONTROL_LOCKED -> InteractTarget("control_door", "ACCESS CONTROL KEYPAD", gx, gy)
            TileType.WALL_MASTER_CONSOLE -> if (!state.tasks.controlRoomAudited) {
                InteractTarget("master_console", "RESET MASTER INTERLOCK", gx, gy)
            } else null
            TileType.DOOR_LIFT_SEALED -> InteractTarget("lift_gate", "ACTIVATE EXTRACTION LIFT", gx, gy)
            else -> null
        }
    }

    private fun castCenterInteractRay(maxDist: Double): Triple<TileType, Int, Int>? {
        val dx = cos(playerAngle)
        val dy = sin(playerAngle)
        var t = 0.2
        while (t <= maxDist) {
            val cx = (playerX + dx * t).toInt()
            val cy = (playerY + dy * t).toInt()
            val tile = map.getTile(cx, cy)
            if (tile.isSolid) {
                return Triple(tile, cx, cy)
            }
            t += 0.1
        }
        return null
    }

    private fun normalizeAngle(angle: Double): Double {
        var a = angle
        while (a > PI) a -= 2.0 * PI
        while (a < -PI) a += 2.0 * PI
        return a
    }

    private fun vibratePulse(ms: Long) {
        try {
            val ctx = getApplication<Application>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(ms)
                }
            }
        } catch (_: Throwable) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        loopJob?.cancel()
        audioEngine.release()
    }
}
