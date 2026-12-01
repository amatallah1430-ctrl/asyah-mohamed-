package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.game.model.CctvChannel
import com.example.game.model.GameUiState
import com.example.game.model.LampMode
import com.example.game.model.PowerWing
import com.example.game.model.StalkerState
import com.example.ui.theme.ColdFluorescent
import com.example.ui.theme.GrateBorder
import com.example.ui.theme.MutedSteelText
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TunnelSlate
import com.example.ui.theme.UvViolet
import com.example.ui.theme.VhsBlack
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
fun GameViewportScreen(
    state: GameUiState,
    viewportBitmap: Bitmap,
    viewportTick: Long,
    cctvBitmap: Bitmap,
    cctvTick: Long,
    onMoveInput: (Float, Float) -> Unit,
    onLookDelta: (Float) -> Unit,
    onKeyTurn: (Float) -> Unit,
    onCycleLamp: () -> Unit,
    onCameraFlash: () -> Unit,
    onHoldBreath: (Boolean) -> Unit,
    onInteract: () -> Unit,
    onToggleClipboard: () -> Unit,
    onCloseOverlay: () -> Unit,
    onSelectCctv: (CctvChannel) -> Unit,
    onToggleWing: (PowerWing) -> Unit,
    onKeypadDigit: (String) -> Unit,
    onKeypadClear: () -> Unit,
    onKeypadSubmit: () -> Unit,
    onToggleAudio: () -> Unit,
    onAbortShift: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "hud_rec")
    val recAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "rec_alpha"
    )

    // Auto-fade PA Banner after 5.5s
    var showPaBanner by remember(state.paMessage?.timestamp) { mutableStateOf(state.paMessage != null) }
    LaunchedEffect(state.paMessage?.timestamp) {
        if (state.paMessage != null) {
            showPaBanner = true
            delay(5500L)
            showPaBanner = false
        }
    }

    // Track virtual stick visual origin & offset
    var stickCenter by remember { mutableStateOf<Offset?>(null) }
    var stickKnob by remember { mutableStateOf(Offset.Zero) }

    // Keyboard state for Streaming Emulator convenience
    var keyW by remember { mutableStateOf(false) }
    var keyS by remember { mutableStateOf(false) }
    var keyA by remember { mutableStateOf(false) }
    var keyD by remember { mutableStateOf(false) }

    fun syncKeyMove() {
        val fwd = (if (keyW) 1f else 0f) - (if (keyS) 1f else 0f)
        val strafe = (if (keyD) 1f else 0f) - (if (keyA) 1f else 0f)
        onMoveInput(fwd, strafe)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VhsBlack)
            .focusable()
            .onKeyEvent { event ->
                val isDown = event.type == KeyEventType.KeyDown
                val isUp = event.type == KeyEventType.KeyUp
                if (!isDown && !isUp) return@onKeyEvent false
                when (event.key) {
                    Key.W, Key.DirectionUp -> { keyW = isDown; syncKeyMove(); true }
                    Key.S, Key.DirectionDown -> { keyS = isDown; syncKeyMove(); true }
                    Key.A -> { keyA = isDown; syncKeyMove(); true }
                    Key.D -> { keyD = isDown; syncKeyMove(); true }
                    Key.DirectionLeft -> { onKeyTurn(if (isDown) -1f else 0f); true }
                    Key.DirectionRight -> { onKeyTurn(if (isDown) 1f else 0f); true }
                    Key.E -> { if (isDown) onInteract(); true }
                    Key.F -> { if (isDown) onCycleLamp(); true }
                    Key.Spacebar -> { if (isDown) onCameraFlash(); true }
                    Key.B -> { onHoldBreath(isDown); true }
                    Key.C, Key.Tab -> { if (isDown) onToggleClipboard(); true }
                    else -> false
                }
            }
    ) {
        // 1. Live 3D Raycasted VHS Viewport
        Canvas(modifier = Modifier.fillMaxSize()) {
            val _tick = viewportTick
            drawImage(
                image = viewportBitmap.asImageBitmap(),
                dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.None // Crisp lo-fi VHS pixel texture
            )

            // Subtle red cognitive static border when staring too long at Specimen-04
            if (state.stareExposure > 0.12f) {
                drawRect(
                    color = SignalCrimson.copy(alpha = (state.stareExposure * 0.42f).coerceIn(0f, 0.45f)),
                    style = Stroke(width = 18f * state.stareExposure)
                )
            }
        }

        // 2. Split Touch Input Layer (Left Half = Walk/Sprint Stick, Right Half = Smooth Look Drag)
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            stickCenter = down.position
                            stickKnob = Offset.Zero
                            val maxRadius = 110f
                            do {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                val delta = change.position - (stickCenter ?: down.position)
                                val dist = hypot(delta.x, delta.y)
                                val clamped = if (dist > maxRadius) {
                                    Offset(delta.x / dist * maxRadius, delta.y / dist * maxRadius)
                                } else delta
                                stickKnob = clamped
                                val normForward = (-clamped.y / maxRadius).coerceIn(-1f, 1f)
                                val normStrafe = (clamped.x / maxRadius).coerceIn(-1f, 1f)
                                onMoveInput(normForward, normStrafe)
                                change.consume()
                            } while (true)
                            stickCenter = null
                            stickKnob = Offset.Zero
                            onMoveInput(0f, 0f)
                        }
                    }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onLookDelta(dragAmount.x * 0.0052f)
                        }
                    }
            )
        }

        // Subtle Virtual Thumbstick Visual Feedback when touching left zone
        stickCenter?.let { center ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = ColdFluorescent.copy(alpha = 0.22f),
                    radius = 96f,
                    center = center,
                    style = Stroke(width = 2.5f)
                )
                drawCircle(
                    color = ColdFluorescent.copy(alpha = 0.45f),
                    radius = 34f,
                    center = center + stickKnob
                )
            }
        }

        // 3. Minimal Diegetic Bodycam HUD (Inside Safe Drawing Insets)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(14.dp)
        ) {
            // Top-Left: VHS REC & Timestamp
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(SignalCrimson.copy(alpha = recAlpha))
                )
                Column {
                    Text(
                        text = "REC // ${state.shiftTimeDisplay}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ColdFluorescent
                    )
                    Text(
                        text = "CAM-07 // TASKS ${state.tasks.completedCount}/5",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteelText
                    )
                }
            }

            // Top-Right: Audio & Exit to Briefing
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleAudio,
                    modifier = Modifier.testTag("hud_audio_button")
                ) {
                    Icon(
                        imageVector = if (state.audioEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Toggle audio",
                        tint = if (state.audioEnabled) ColdFluorescent else SignalCrimson
                    )
                }
                IconButton(
                    onClick = onAbortShift,
                    modifier = Modifier.testTag("hud_abort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Exit to briefing",
                        tint = ColdFluorescent
                    )
                }
            }

            // Top-Center: PA System Broadcast Toast
            AnimatedVisibility(
                visible = showPaBanner && state.paMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp)
            ) {
                state.paMessage?.let { msg ->
                    Surface(
                        color = VhsBlack.copy(alpha = 0.85f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, if (msg.isUrgent) SignalCrimson else PhosphorAmber)
                    ) {
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (msg.isUrgent) SignalCrimson else PhosphorAmber,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Center Reticle & Contextual Interact Button
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                state.stalkerState == StalkerState.OBSERVED_FROZEN -> SignalCrimson
                                state.interactTarget != null -> PhosphorGreen
                                else -> ColdFluorescent.copy(alpha = 0.6f)
                            }
                        )
                )

                state.interactTarget?.let { target ->
                    Button(
                        onClick = onInteract,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TunnelSlate.copy(alpha = 0.9f),
                            contentColor = PhosphorGreen
                        ),
                        border = BorderStroke(1.dp, PhosphorGreen),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("interact_button")
                    ) {
                        Text(
                            text = "[E] ${target.prompt}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Bottom-Left: Minimal Footstep / Grate / Locker Indicator
            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.isHidingInLocker) {
                    Text(
                        text = "HIDING IN LOCKER — LAMP OFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = PhosphorGreen,
                        modifier = Modifier
                            .background(VhsBlack.copy(alpha = 0.72f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                } else if (state.isOnGrate) {
                    Text(
                        text = "SURFACE: METAL GRATE (LOUD)",
                        style = MaterialTheme.typography.labelSmall,
                        color = PhosphorAmber,
                        modifier = Modifier
                            .background(VhsBlack.copy(alpha = 0.72f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (state.stareExposure > 0.25f) {
                    Text(
                        text = "OBSERVATION STATIC RISING — LOOK AWAY OR BLINK",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCrimson,
                        modifier = Modifier
                            .background(VhsBlack.copy(alpha = 0.8f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Bottom-Right: Diegetic Wrist-Rig & Gear Action Cluster
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Diegetic Wrist Rig Readout (BPM + Battery)
                Surface(
                    color = VhsBlack.copy(alpha = 0.76f),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, GrateBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Heart rate",
                                tint = if (state.heartRateBpm > 125) SignalCrimson else PhosphorGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${state.heartRateBpm} BPM",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.heartRateBpm > 125) SignalCrimson else ColdFluorescent
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                imageVector = Icons.Default.BatteryStd,
                                contentDescription = "Lamp battery",
                                tint = if (state.batteryPercent < 25f) SignalCrimson else PhosphorAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${state.batteryPercent.toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.batteryPercent < 25f) SignalCrimson else ColdFluorescent
                            )
                        }
                    }
                }

                // Gear Action Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Clipboard Button
                    GearButton(
                        label = "NOTES",
                        icon = Icons.AutoMirrored.Filled.Assignment,
                        accent = ColdFluorescent,
                        active = false,
                        testTag = "clipboard_button",
                        onClick = onToggleClipboard
                    )

                    // Hold Breath / Blink Button (Press and Hold!)
                    val breathAccent = if (state.isHoldingBreath) UvViolet else ColdFluorescent
                    Surface(
                        color = if (state.isHoldingBreath) UvViolet.copy(alpha = 0.25f) else TunnelSlate.copy(alpha = 0.85f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, if (state.isHoldingBreath) UvViolet else GrateBorder),
                        modifier = Modifier
                            .size(width = 68.dp, height = 54.dp)
                            .testTag("hold_breath_button")
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        onHoldBreath(true)
                                        tryAwaitRelease()
                                        onHoldBreath(false)
                                    }
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.VisibilityOff, contentDescription = "Hold breath and blink", tint = breathAccent, modifier = Modifier.size(20.dp))
                            Text(
                                text = if (state.isHoldingBreath) "BLINKING" else "BLINK",
                                style = MaterialTheme.typography.labelSmall,
                                color = breathAccent
                            )
                        }
                    }

                    // Camera Flash / Flare Button
                    val flashReady = state.flashCooldownSec <= 0.1f && state.batteryPercent >= 6f
                    GearButton(
                        label = if (flashReady) "FLASH" else "${state.flashCooldownSec.toInt() + 1}s",
                        icon = Icons.Default.Bolt,
                        accent = if (flashReady) PhosphorAmber else MutedSteelText,
                        active = false,
                        testTag = "flash_button",
                        onClick = onCameraFlash
                    )

                    // Lamp Mode Cycle Button (OFF -> WORK -> UV)
                    val lampColor = when (state.lampMode) {
                        LampMode.OFF -> MutedSteelText
                        LampMode.WORK -> PhosphorAmber
                        LampMode.UV -> UvViolet
                    }
                    GearButton(
                        label = state.lampMode.label.take(4),
                        icon = Icons.Default.FlashlightOn,
                        accent = lampColor,
                        active = state.lampMode != LampMode.OFF,
                        testTag = "lamp_button",
                        onClick = onCycleLamp
                    )
                }
            }
        }

        // 4. Diegetic Modal Overlays (Clipboard, CRT Monitor, Breaker Panel, Keypad)
        DiegeticOverlayHost(
            state = state,
            cctvBitmap = cctvBitmap,
            cctvTick = cctvTick,
            onClose = onCloseOverlay,
            onSelectCctv = onSelectCctv,
            onToggleWing = onToggleWing,
            onKeypadDigit = onKeypadDigit,
            onKeypadClear = onKeypadClear,
            onKeypadSubmit = onKeypadSubmit
        )
    }
}

@Composable
private fun GearButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (active) accent.copy(alpha = 0.22f) else TunnelSlate.copy(alpha = 0.85f),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, if (active) accent else GrateBorder),
        modifier = Modifier
            .size(width = 64.dp, height = 54.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(2.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = accent)
        }
    }
}
