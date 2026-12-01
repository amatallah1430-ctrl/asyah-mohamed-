package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.ActiveOverlay
import com.example.game.model.CctvChannel
import com.example.game.model.GameUiState
import com.example.game.model.PowerWing
import com.example.ui.theme.ClipboardInk
import com.example.ui.theme.ClipboardPaper
import com.example.ui.theme.ClipboardRedInk
import com.example.ui.theme.ColdFluorescent
import com.example.ui.theme.GrateBorder
import com.example.ui.theme.MutedSteelText
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SteelPanel
import com.example.ui.theme.TunnelSlate
import com.example.ui.theme.UvViolet
import com.example.ui.theme.VhsBlack

@Composable
fun DiegeticOverlayHost(
    state: GameUiState,
    cctvBitmap: Bitmap,
    cctvTick: Long,
    onClose: () -> Unit,
    onSelectCctv: (CctvChannel) -> Unit,
    onToggleWing: (PowerWing) -> Unit,
    onKeypadDigit: (String) -> Unit,
    onKeypadClear: () -> Unit,
    onKeypadSubmit: () -> Unit
) {
    if (state.activeOverlay == ActiveOverlay.NONE) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VhsBlack.copy(alpha = 0.82f))
            .clickable(onClick = onClose)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .clickable(enabled = false) {}
        ) {
            when (state.activeOverlay) {
                ActiveOverlay.CLIPBOARD -> ClipboardOverlay(state = state, onClose = onClose)
                ActiveOverlay.CRT_MONITOR -> CctvMonitorOverlay(
                    state = state,
                    cctvBitmap = cctvBitmap,
                    cctvTick = cctvTick,
                    onSelectChannel = onSelectCctv,
                    onClose = onClose
                )
                ActiveOverlay.BREAKER_PANEL -> BreakerPanelOverlay(
                    state = state,
                    onToggleWing = onToggleWing,
                    onClose = onClose
                )
                ActiveOverlay.KEYPAD -> KeypadOverlay(
                    state = state,
                    onDigit = onKeypadDigit,
                    onClear = onKeypadClear,
                    onSubmit = onKeypadSubmit,
                    onClose = onClose
                )
                ActiveOverlay.NONE -> {}
            }
        }
    }
}

@Composable
private fun ClipboardOverlay(state: GameUiState, onClose: () -> Unit) {
    Surface(
        color = ClipboardPaper,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(3.dp, Color(0xFF4A4235))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.clipboard_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = ClipboardInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "INSPECTOR: E. VANCE // SHIFT DEADLINE 06:00 AM",
                        style = MaterialTheme.typography.labelSmall,
                        color = ClipboardRedInk
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_clipboard_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close clipboard", tint = ClipboardInk)
                }
            }

            HorizontalDivider(color = ClipboardInk.copy(alpha = 0.3f))

            val t = state.tasks
            TaskCheckRow(
                done = t.beaconsTested >= t.beaconsTotal,
                label = "1. Test Emergency Beacons (${t.beaconsTested}/${t.beaconsTotal}) — West Loop & Gen Bay"
            )
            TaskCheckRow(
                done = t.cracksLogged >= t.cracksTotal,
                label = "2. Log Structural Cracks (${t.cracksLogged}/${t.cracksTotal}) — South Tunnel & East Wall"
            )
            TaskCheckRow(
                done = t.generatorRestored,
                label = "3. Restore Diesel Generator — Collect 80A Fuse & Diesel Fuel"
            )
            TaskCheckRow(
                done = t.controlRoomAudited,
                label = "4. Unlock & Audit Control Room — Find UV Chalk Code + Power Control Wing"
            )
            TaskCheckRow(
                done = t.liftAuthorized && state.poweredWings.contains(PowerWing.EXTRACTION_LIFT) && t.allCoreTasksComplete,
                label = "5. Route Lift Power & Reach North Extraction Lift"
            )

            HorizontalDivider(color = ClipboardInk.copy(alpha = 0.3f))

            // Inventory & Discovered UV Code Notes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val codeDisplay = "${state.discoveredCodeFirstHalf ?: "__"}-${state.discoveredCodeSecondHalf ?: "__"}"
                Text(
                    text = "UV CODE: $codeDisplay",
                    style = MaterialTheme.typography.titleMedium,
                    color = ClipboardRedInk
                )
                Text(
                    text = "GEAR: ${if (state.hasFuse) "[FUSE] " else ""}${if (state.hasFuel) "[FUEL]" else ""}".ifBlank { "GEAR: NONE" },
                    style = MaterialTheme.typography.labelSmall,
                    color = ClipboardInk
                )
            }

            // Hand-drawn Schematic Blueprint (diegetic map without live HUD clutter)
            Surface(
                color = Color(0xFF15242E),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, Color(0xFF3E6178))
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "BLUEPRINT // SUBLEVEL 04 SCHEMATIC (YOU ARE PULSING)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ColdFluorescent
                    )
                    Spacer(Modifier.height(6.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        val cw = size.width / 20f
                        val ch = size.height / 18f

                        // Outer boundary
                        drawRect(Color(0xFF28485A), style = Stroke(2f))
                        // Security Booth
                        drawRect(Color(0xFF325E75), Offset(2 * cw, 1 * ch), Size(3 * cw, 4 * ch))
                        // North corridor + Control Room
                        drawRect(Color(0xFF325E75), Offset(5 * cw, 2 * ch), Size(8 * cw, 2 * ch))
                        drawRect(Color(0xFF493242), Offset(14 * cw, 1 * ch), Size(4 * cw, 4 * ch))
                        // West loop
                        drawRect(Color(0xFF325E75), Offset(2 * cw, 5 * ch), Size(3 * cw, 11 * ch))
                        // South tunnel
                        drawRect(Color(0xFF325E75), Offset(5 * cw, 13 * ch), Size(8 * cw, 3 * ch))
                        // Cross loop
                        drawRect(Color(0xFF2B4D61), Offset(5 * cw, 8 * ch), Size(9 * cw, 2 * ch))
                        drawRect(Color(0xFF2B4D61), Offset(8 * cw, 4 * ch), Size(2 * cw, 9 * ch))
                        // East maintenance + Generator Bay
                        drawRect(Color(0xFF325E75), Offset(14 * cw, 5 * ch), Size(4 * cw, 6 * ch))
                        drawRect(Color(0xFF5A4528), Offset(13 * cw, 11 * ch), Size(5 * cw, 5 * ch))

                        // Lift Marker (NW)
                        drawCircle(PhosphorGreen, radius = 5f, center = Offset(2.5f * cw, 0.8f * ch))
                        // Breaker Marker (South-Center)
                        drawCircle(PhosphorAmber, radius = 4.5f, center = Offset(11.5f * cw, 12.5f * ch))
                        // Generator Marker (SE)
                        drawCircle(SignalCrimson, radius = 5f, center = Offset(17.5f * cw, 14.5f * ch))

                        // Player Position Dot
                        drawCircle(
                            color = Color.White,
                            radius = 6f,
                            center = Offset((state.playerGridX + 0.5f) * cw, (state.playerGridY + 0.5f) * ch)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskCheckRow(done: Boolean, label: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (done) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
            contentDescription = null,
            tint = if (done) ClipboardRedInk else ClipboardInk,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (done) ClipboardInk.copy(alpha = 0.65f) else ClipboardInk,
            fontWeight = if (done) FontWeight.Normal else FontWeight.Bold
        )
    }
}

@Composable
private fun CctvMonitorOverlay(
    state: GameUiState,
    cctvBitmap: Bitmap,
    cctvTick: Long,
    onSelectChannel: (CctvChannel) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = TunnelSlate,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(2.dp, GrateBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Videocam, contentDescription = null, tint = PhosphorGreen)
                    Text(
                        text = stringResource(R.string.crt_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = PhosphorGreen
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_crt_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close CRT", tint = ColdFluorescent)
                }
            }

            // Live 3D Monochrome Phosphor CCTV Feed
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .border(2.dp, PhosphorGreen.copy(alpha = 0.55f), MaterialTheme.shapes.small)
                    .background(VhsBlack)
            ) {
                // Reference cctvTick so Compose recomposes when bitmap updates
                val _tick = cctvTick
                Image(
                    bitmap = cctvBitmap.asImageBitmap(),
                    contentDescription = "Live CCTV feed ${state.activeCctvChannel.sectorName}",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    text = "${state.activeCctvChannel.label} // ${state.activeCctvChannel.sectorName} // LIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = PhosphorGreen,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(VhsBlack.copy(alpha = 0.6f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            // Channel Selector Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CctvChannel.entries.forEach { ch ->
                    val selected = ch == state.activeCctvChannel
                    OutlinedButton(
                        onClick = { onSelectChannel(ch) },
                        border = BorderStroke(1.dp, if (selected) PhosphorGreen else GrateBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) PhosphorGreen.copy(alpha = 0.16f) else Color.Transparent,
                            contentColor = if (selected) PhosphorGreen else MutedSteelText
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cctv_${ch.name.lowercase()}")
                    ) {
                        Text(ch.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Text(
                text = "NOTE: Switching cameras momentarily refreshes buffer. Report any unaccounted mannequins immediately.",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSteelText
            )
        }
    }
}

@Composable
private fun BreakerPanelOverlay(
    state: GameUiState,
    onToggleWing: (PowerWing) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = SteelPanel,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(2.dp, PhosphorAmber.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Power, contentDescription = null, tint = PhosphorAmber)
                    Text(
                        text = stringResource(R.string.breaker_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = PhosphorAmber
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_breaker_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close breaker", tint = ColdFluorescent)
                }
            }

            Text(
                text = "CAPACITY: ${state.poweredWings.size} / 2 WINGS ACTIVE • GENERATOR: ${if (state.tasks.generatorRestored) "ONLINE" else "OFFLINE"}",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.tasks.generatorRestored) PhosphorGreen else SignalCrimson
            )

            PowerWing.entries.forEach { wing ->
                val isOn = state.poweredWings.contains(wing)
                val lockedByGen = !state.tasks.generatorRestored && wing != PowerWing.CORRIDOR_LIGHTS
                Surface(
                    color = if (isOn) PhosphorGreen.copy(alpha = 0.14f) else TunnelSlate,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, if (isOn) PhosphorGreen else GrateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleWing(wing) }
                        .testTag("breaker_${wing.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = wing.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isOn) PhosphorGreen else ColdFluorescent
                            )
                            if (lockedByGen) {
                                Text(
                                    text = "REQUIRES DIESEL GENERATOR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalCrimson
                                )
                            }
                        }
                        Text(
                            text = if (isOn) "[ ON ]" else "[ OFF ]",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isOn) PhosphorGreen else MutedSteelText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadOverlay(
    state: GameUiState,
    onDigit: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = SteelPanel,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(2.dp, UvViolet.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.keypad_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = ColdFluorescent
                )
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_keypad_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close keypad", tint = ColdFluorescent)
                }
            }

            // LED Code Display
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VhsBlack, MaterialTheme.shapes.small)
                    .border(1.dp, GrateBorder, MaterialTheme.shapes.small)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.keypadInput.padEnd(4, '-'),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (state.keypadError != null) SignalCrimson else PhosphorGreen
                )
            }

            state.keypadError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalCrimson
                )
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            )
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { digit ->
                        OutlinedButton(
                            onClick = { onDigit(digit) },
                            border = BorderStroke(1.dp, GrateBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ColdFluorescent),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("keypad_$digit")
                        ) {
                            Text(digit, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onClear,
                    border = BorderStroke(1.dp, SignalCrimson),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCrimson),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("keypad_clear")
                ) {
                    Text("CLR", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { onDigit("0") },
                    border = BorderStroke(1.dp, GrateBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ColdFluorescent),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("keypad_0")
                ) {
                    Text("0", style = MaterialTheme.typography.titleMedium)
                }
                Button(
                    onClick = onSubmit,
                    colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen, contentColor = VhsBlack),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("keypad_enter")
                ) {
                    Text("ENT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
