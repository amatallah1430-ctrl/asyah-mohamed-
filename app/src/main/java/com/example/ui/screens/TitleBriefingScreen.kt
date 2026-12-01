package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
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
fun TitleBriefingScreen(
    audioEnabled: Boolean,
    onToggleAudio: () -> Unit,
    onBeginShift: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "rec_pulse")
    val recAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "rec_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VhsBlack)
    ) {
        // Atmospheric underground tunnel artwork
        Image(
            painter = painterResource(id = R.drawable.img_redline_title),
            contentDescription = "Redline Sublevel 04 transit tunnel",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.45f)
        )

        // Dark VHS vignette gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            VhsBlack.copy(alpha = 0.78f),
                            VhsBlack.copy(alpha = 0.55f),
                            VhsBlack.copy(alpha = 0.94f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 620.dp)
                .align(Alignment.Center),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top VHS Bodycam Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(SignalCrimson.copy(alpha = recAlpha))
                    )
                    Text(
                        text = "TAPE-04 // 05:45 AM",
                        style = MaterialTheme.typography.labelSmall,
                        color = ColdFluorescent
                    )
                }

                OutlinedButton(
                    onClick = onToggleAudio,
                    border = BorderStroke(1.dp, GrateBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ColdFluorescent),
                    modifier = Modifier.testTag("toggle_audio_button")
                ) {
                    Icon(
                        imageVector = if (audioEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Toggle binaural audio",
                        modifier = Modifier.size(18.dp),
                        tint = if (audioEnabled) PhosphorGreen else SignalCrimson
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (audioEnabled) "AUDIO ON" else "MUTED",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            // Title & Facility Subtitle
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.subtitle_facility),
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalCrimson
                )
                Text(
                    text = stringResource(R.string.title_full),
                    style = MaterialTheme.typography.displayLarge,
                    color = ColdFluorescent
                )
            }

            // Inspector Dossier Card
            Surface(
                color = TunnelSlate.copy(alpha = 0.88f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, GrateBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_inspector_badge),
                        contentDescription = "Inspector Vance safety badge",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(MaterialTheme.shapes.small)
                            .border(1.dp, GrateBorder, MaterialTheme.shapes.small)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "INSPECTOR: E. VANCE // BADGE #409",
                            style = MaterialTheme.typography.titleMedium,
                            color = PhosphorAmber
                        )
                        Text(
                            text = "Sublevel 04 is scheduled for demolition at 06:00 AM. Audit beacons, structural cracks, diesel generator, and control interlock—then reach the North Extraction Lift.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ColdFluorescent.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            // Field Protocol Rules
            Surface(
                color = SteelPanel.copy(alpha = 0.86f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, GrateBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "FIELD PROTOCOL // SURVIVAL BRIEF",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteelText
                    )
                    ProtocolRow(
                        icon = Icons.Default.FlashlightOn,
                        tint = PhosphorAmber,
                        title = "LIGHT VS. SOUND",
                        detail = "Work Lamp & UV Beam reveal chalk codes and trails, but attract Specimen-04. Metal floor grates echo loudly. Hide in lockers with lamp OFF."
                    )
                    ProtocolRow(
                        icon = Icons.Default.Visibility,
                        tint = SignalCrimson,
                        title = "THE OBSERVATION RULE",
                        detail = "Illuminating Specimen-04 freezes it in place—but don't watch too long or static surges. Hold Breath/Blink or use Camera Flash to break lock."
                    )
                    ProtocolRow(
                        icon = Icons.Default.Warning,
                        tint = UvViolet,
                        title = "POWER ALLOCATION",
                        detail = "Breaker supports only 2 wings at once. Diverting power to Control Wing or Lift cuts Corridor Lights."
                    )
                }
            }

            // Primary CTA
            Button(
                onClick = onBeginShift,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalCrimson,
                    contentColor = Color.White
                ),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("begin_shift_button")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.btn_begin_shift),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "CONTROLS: Drag left side to walk/sprint • Drag right side to look • Tap Interact when prompted • Headphones recommended.",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSteelText
            )
        }
    }
}

@Composable
private fun ProtocolRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    detail: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = tint
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = ColdFluorescent.copy(alpha = 0.85f)
            )
        }
    }
}
