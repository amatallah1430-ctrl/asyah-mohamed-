package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.model.StalkerState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural binaural/stereo horror audio synthesizer using AudioTrack.
 * Generates room tone, fluorescent hum, directional footsteps, radio static,
 * heartbeat, breathing, distant train screeches, and foley SFX without external assets.
 */
class BinauralAudioEngine {
    private val sampleRate = 22050
    private var audioTrack: AudioTrack? = null
    @Volatile private var running = false
    @Volatile private var enabled = true
    private var renderThread: Thread? = null

    // Continuous state parameters updated from the 60fps game loop
    @Volatile var proximityDanger: Float = 0f
    @Volatile var entityStereoPan: Float = 0f // -1f (left) .. +1f (right)
    @Volatile var heartRateBpm: Int = 74
    @Volatile var isHoldingBreath: Boolean = false
    @Volatile var corridorLightsOn: Boolean = true
    @Volatile var generatorRunning: Boolean = false
    @Volatile var generatorPan: Float = 0f
    @Volatile var generatorDistance: Float = 15f
    @Volatile var stalkerState: StalkerState = StalkerState.PATROL
    @Volatile var stareExposure: Float = 0f
    @Volatile var inGameplay: Boolean = false

    // One-shot trigger counters/envelopes
    @Volatile private var stepTrigger = 0
    @Volatile private var stepIsGrate = false
    @Volatile private var entityStepTrigger = 0
    @Volatile private var entityStepPan = 0f
    @Volatile private var entityStepVol = 0f
    @Volatile private var clickTrigger = 0
    @Volatile private var flashTrigger = 0
    @Volatile private var beaconTrigger = 0
    @Volatile private var beepTrigger = 0
    @Volatile private var paChimeTrigger = 0
    @Volatile private var scareTrigger = 0
    @Volatile private var trainScreechTimer = 18f

    fun start() {
        if (running) return
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        running = true
        track.play()

        renderThread = Thread({
            synthesizeLoop(minBuf / 2)
        }, "RedlineBinauralSynth").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun setAudioEnabled(isEnabled: Boolean) {
        enabled = isEnabled
    }

    fun triggerPlayerStep(onGrate: Boolean) {
        stepIsGrate = onGrate
        stepTrigger = 1
    }

    fun triggerEntityStep(pan: Float, volume: Float) {
        entityStepPan = pan.coerceIn(-1f, 1f)
        entityStepVol = volume.coerceIn(0f, 1f)
        entityStepTrigger = 1
    }

    fun triggerSwitchClick() {
        clickTrigger = 1
    }

    fun triggerCameraFlash() {
        flashTrigger = 1
    }

    fun triggerBeaconAlarm() {
        beaconTrigger = 1
    }

    fun triggerKeypadBeep() {
        beepTrigger = 1
    }

    fun triggerPaChime() {
        paChimeTrigger = 1
    }

    fun triggerScareStinger() {
        scareTrigger = 1
    }

    private fun synthesizeLoop(chunkFrames: Int) {
        val frames = chunkFrames.coerceIn(512, 2048)
        val buffer = ShortArray(frames * 2)

        var phaseSub = 0.0
        var phaseHum = 0.0
        var phaseBreath = 0.0
        var phaseHeart = 0.0
        var phaseTinnitus = 0.0
        var phaseGen = 0.0

        var stepEnv = 0f
        var stepOsc = 0.0
        var entityStepEnv = 0f
        var clickEnv = 0f
        var flashEnv = 0f
        var beaconEnv = 0f
        var beaconPhase = 0.0
        var beepEnv = 0f
        var beepPhase = 0.0
        var paEnv = 0f
        var paPhase = 0.0
        var scareEnv = 0f
        var scarePhase = 0.0
        var trainEnv = 0f
        var trainPhase = 0.0

        var staticFilter = 0f
        val rng = Random(42)
        val dt = 1.0 / sampleRate

        while (running) {
            if (!enabled || !inGameplay) {
                buffer.fill(0)
                try {
                    audioTrack?.write(buffer, 0, buffer.size)
                } catch (_: Throwable) {
                    break
                }
                continue
            }

            if (stepTrigger != 0) {
                stepTrigger = 0
                stepEnv = 1f
                stepOsc = 0.0
            }
            if (entityStepTrigger != 0) {
                entityStepTrigger = 0
                entityStepEnv = 1f
            }
            if (clickTrigger != 0) {
                clickTrigger = 0
                clickEnv = 1f
            }
            if (flashTrigger != 0) {
                flashTrigger = 0
                flashEnv = 1f
            }
            if (beaconTrigger != 0) {
                beaconTrigger = 0
                beaconEnv = 1f
                beaconPhase = 0.0
            }
            if (beepTrigger != 0) {
                beepTrigger = 0
                beepEnv = 1f
                beepPhase = 0.0
            }
            if (paChimeTrigger != 0) {
                paChimeTrigger = 0
                paEnv = 1f
                paPhase = 0.0
            }
            if (scareTrigger != 0) {
                scareTrigger = 0
                scareEnv = 1f
                scarePhase = 0.0
            }

            trainScreechTimer -= (frames * dt).toFloat()
            if (trainScreechTimer <= 0f) {
                trainScreechTimer = 22f + rng.nextFloat() * 18f
                trainEnv = 1f
                trainPhase = 0.0
            }

            val prox = proximityDanger
            val pan = entityStereoPan
            val leftPan = ((1f - pan) * 0.5f).coerceIn(0.08f, 0.95f)
            val rightPan = ((1f + pan) * 0.5f).coerceIn(0.08f, 0.95f)

            val beatFreq = (heartRateBpm / 60.0)
            val breathRate = if (isHoldingBreath) 0.0 else (0.28 + (heartRateBpm - 70).coerceAtLeast(0) * 0.005)

            for (i in 0 until frames) {
                val noise = rng.nextFloat() * 2f - 1f

                // 1. Subterranean drone (44Hz + 55Hz)
                phaseSub += 44.0 * dt
                if (phaseSub > 1.0) phaseSub -= 1.0
                var baseMono = (sin(2.0 * PI * phaseSub) * 0.06).toFloat()

                // 2. Fluorescent 60Hz buzz (when corridor lights powered)
                if (corridorLightsOn) {
                    phaseHum += 120.0 * dt
                    if (phaseHum > 1.0) phaseHum -= 1.0
                    baseMono += (sin(2.0 * PI * phaseHum) * 0.022).toFloat()
                }

                // 3. Heartbeat lub-dub
                phaseHeart += beatFreq * dt
                if (phaseHeart >= 1.0) phaseHeart -= 1.0
                val hbAmp = (0.04f + prox * 0.14f + stareExposure * 0.10f)
                val lub = if (phaseHeart < 0.09) sin(phaseHeart / 0.09 * PI) else 0.0
                val dub = if (phaseHeart in 0.18..0.26) sin((phaseHeart - 0.18) / 0.08 * PI) * 0.72 else 0.0
                val heartSample = ((lub + dub) * sin(2.0 * PI * phaseHeart * 48.0) * hbAmp).toFloat()
                baseMono += heartSample

                // 4. Breathing (filtered pink-ish noise)
                staticFilter = staticFilter * 0.85f + noise * 0.15f
                if (!isHoldingBreath) {
                    phaseBreath += breathRate * dt
                    if (phaseBreath >= 1.0) phaseBreath -= 1.0
                    val breathCurve = abs(sin(PI * phaseBreath)).toFloat()
                    val breathVol = 0.018f + (heartRateBpm - 72).coerceAtLeast(0) * 0.0008f
                    baseMono += staticFilter * breathCurve * breathVol
                }

                // 5. Player footstep
                if (stepEnv > 0.001f) {
                    if (stepIsGrate) {
                        stepOsc += 420.0 * dt
                        val clang = (sin(2.0 * PI * stepOsc) + 0.5 * sin(2.0 * PI * stepOsc * 2.31)).toFloat()
                        baseMono += (clang * 0.14f + noise * 0.08f) * stepEnv
                        stepEnv *= 0.9982f
                    } else {
                        baseMono += (staticFilter * 0.24f) * stepEnv
                        stepEnv *= 0.9965f
                    }
                }

                // 6. Foley clicks & flashes
                if (clickEnv > 0.001f) {
                    baseMono += noise * 0.25f * clickEnv
                    clickEnv *= 0.985f
                }
                if (flashEnv > 0.001f) {
                    baseMono += (noise * 0.35f + sin(2.0 * PI * 1800.0 * flashEnv).toFloat() * 0.12f) * flashEnv
                    flashEnv *= 0.997f
                }
                if (beaconEnv > 0.001f) {
                    beaconPhase += 880.0 * dt
                    val pulse = if ((beaconEnv * 10f).toInt() % 2 == 0) 1f else 0.2f
                    baseMono += sin(2.0 * PI * beaconPhase).toFloat() * 0.16f * beaconEnv * pulse
                    beaconEnv *= 0.9996f
                }
                if (beepEnv > 0.001f) {
                    beepPhase += 1320.0 * dt
                    baseMono += sin(2.0 * PI * beepPhase).toFloat() * 0.14f * beepEnv
                    beepEnv *= 0.9965f
                }
                if (paEnv > 0.001f) {
                    paPhase += 523.25 * dt
                    val chime = sin(2.0 * PI * paPhase) + 0.6 * sin(2.0 * PI * paPhase * 1.25)
                    baseMono += chime.toFloat() * 0.12f * paEnv
                    paEnv *= 0.9994f
                }

                // 7. Distant Train Screech (binaural sweep)
                var trainL = 0f
                var trainR = 0f
                if (trainEnv > 0.001f) {
                    trainPhase += (310.0 - 90.0 * (1f - trainEnv)) * dt
                    val screech = (sin(2.0 * PI * trainPhase) * 0.5 + sin(2.0 * PI * trainPhase * 1.49) * 0.35).toFloat()
                    val tSample = screech * trainEnv * 0.065f
                    trainL = tSample * 0.8f
                    trainR = tSample * 0.45f
                    trainEnv *= 0.99991f
                }

                // 8. Directional Generator Hum
                var genL = 0f
                var genR = 0f
                if (generatorRunning && generatorDistance < 14f) {
                    phaseGen += 68.0 * dt
                    if (phaseGen > 1.0) phaseGen -= 1.0
                    val gVol = ((1f - generatorDistance / 14f) * 0.11f).coerceIn(0f, 0.11f)
                    val gWave = (sin(2.0 * PI * phaseGen) + 0.4 * sin(2.0 * PI * phaseGen * 2.0)).toFloat() * gVol
                    genL = gWave * ((1f - generatorPan) * 0.5f).coerceIn(0.15f, 0.85f)
                    genR = gWave * ((1f + generatorPan) * 0.5f).coerceIn(0.15f, 0.85f)
                }

                // 9. Radio Static & Observation Tinnitus (binaural panned toward entity!)
                var entityL = 0f
                var entityR = 0f
                if (prox > 0.05f) {
                    val staticVol = prox * prox * 0.16f
                    val crackle = if (rng.nextFloat() < 0.04f + prox * 0.12f) noise * 0.25f else 0f
                    val sSample = (noise * staticVol + crackle)
                    entityL += sSample * leftPan
                    entityR += sSample * rightPan
                }

                if (stareExposure > 0.15f || stalkerState == StalkerState.OBSERVED_FROZEN) {
                    val freq = 2400.0 + stareExposure * 1400.0
                    phaseTinnitus += freq * dt
                    if (phaseTinnitus > 1.0) phaseTinnitus -= 1.0
                    val tin = sin(2.0 * PI * phaseTinnitus).toFloat() * stareExposure * 0.08f
                    entityL += tin * leftPan
                    entityR += tin * rightPan
                }

                if (entityStepEnv > 0.001f) {
                    val eStep = staticFilter * 0.42f * entityStepVol * entityStepEnv
                    val eL = ((1f - entityStepPan) * 0.5f).coerceIn(0.1f, 0.9f)
                    val eR = ((1f + entityStepPan) * 0.5f).coerceIn(0.1f, 0.9f)
                    entityL += eStep * eL
                    entityR += eStep * eR
                    entityStepEnv *= 0.9975f
                }

                if (scareEnv > 0.001f) {
                    scarePhase += (190.0 + scareEnv * 440.0) * dt
                    val stinger = (sin(2.0 * PI * scarePhase).toFloat() * 0.5f + noise * 0.5f) * scareEnv * 0.34f
                    entityL += stinger
                    entityR += stinger
                    scareEnv *= 0.9994f
                }

                val mixL = (baseMono + trainL + genL + entityL).coerceIn(-0.95f, 0.95f)
                val mixR = (baseMono + trainR + genR + entityR).coerceIn(-0.95f, 0.95f)

                buffer[i * 2] = (mixL * 32767f).toInt().toShort()
                buffer[i * 2 + 1] = (mixR * 32767f).toInt().toShort()
            }

            try {
                audioTrack?.write(buffer, 0, buffer.size)
            } catch (_: Throwable) {
                break
            }
        }
    }

    fun release() {
        running = false
        try {
            renderThread?.join(250)
        } catch (_: InterruptedException) {
        }
        renderThread = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Throwable) {
        }
        audioTrack = null
    }
}
