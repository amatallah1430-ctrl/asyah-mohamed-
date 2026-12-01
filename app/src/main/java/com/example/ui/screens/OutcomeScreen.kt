package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.GameUiState
import com.example.ui.theme.ColdFluorescent
import com.example.ui.theme.GrateBorder
import com.example.ui.theme.MutedSteelText
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TunnelSlate
import com.example.ui.theme.VhsBlack

@Composable
fun OutcomeScreen(
    isWin: Boolean,
    state: GameUiState,
    onReplay: () -> Unit,
    onReturnBriefing: () -> Unit
) {
    val accent = if (isWin) PhosphorGreen else SignalCrimson
    val minutes = state.elapsedSeconds / 60
    val seconds = state.elapsedSeconds % 60
    val durationText = "${minutes}m ${seconds.toString().padStart(2, '0')}s"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VhsBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TunnelSlate,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(2.dp, accent),
            modifier = Modifier.widthIn(max = 500.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (isWin) "TAPE ARCHIVED // DAWN REACHED" else "FATAL INCIDENT // SUBLEVEL 04",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                Text(
                    text = stringResource(if (isWin) R.string.outcome_win_title else R.string.outcome_lose_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ColdFluorescent
                )
                Text(
                    text = if (isWin) {
                        "Inspector E. Vance cleared all Sublevel 04 safety interlocks and boarded the 06:00 AM Extraction Lift intact."
                    } else {
                        state.lossReason.ifBlank { "Bodycam CAM-07 lost signal in Sublevel 04." }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ColdFluorescent.copy(alpha = 0.88f)
                )

                Surface(
                    color = VhsBlack,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, GrateBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatLine("SHIFT DURATION", durationText)
                        StatLine("AUDIT TASKS LOGGED", "${state.tasks.completedCount} / 5")
                        StatLine("PEAK HEART RATE", "${state.peakHeartRateBpm} BPM")
                        StatLine("REMAINING BATTERY", "${state.batteryPercent.toInt()}%")
                    }
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onReplay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = if (isWin) VhsBlack else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("retry_shift_button")
                ) {
                    Text(
                        text = stringResource(R.string.btn_retry_shift),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onReturnBriefing,
                    border = BorderStroke(1.dp, GrateBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ColdFluorescent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("return_briefing_button")
                ) {
                    Text(
                        text = stringResource(R.string.btn_abort_shift),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSteelText)
        Text(value, style = MaterialTheme.typography.labelSmall, color = ColdFluorescent, fontWeight = FontWeight.Bold)
    }
}
