package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.engine.GameViewModel
import com.example.game.model.ActiveOverlay
import com.example.game.model.GamePhase
import com.example.ui.screens.GameViewportScreen
import com.example.ui.screens.OutcomeScreen
import com.example.ui.screens.TitleBriefingScreen
import com.example.ui.theme.RedlineShiftTheme

class MainActivity : ComponentActivity() {

    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            RedlineShiftTheme {
                val state by gameViewModel.uiState.collectAsStateWithLifecycle()

                when (state.phase) {
                    GamePhase.BRIEFING -> {
                        TitleBriefingScreen(
                            audioEnabled = state.audioEnabled,
                            onToggleAudio = { gameViewModel.toggleAudio() },
                            onBeginShift = { gameViewModel.startNewShift() }
                        )
                    }

                    GamePhase.PLAYING -> {
                        BackHandler(enabled = true) {
                            if (state.activeOverlay != ActiveOverlay.NONE) {
                                gameViewModel.closeOverlay()
                            } else {
                                gameViewModel.abortToBriefing()
                            }
                        }

                        GameViewportScreen(
                            state = state,
                            viewportBitmap = gameViewModel.raycaster.bitmap,
                            viewportTick = gameViewModel.viewportFrameCounter.value,
                            cctvBitmap = gameViewModel.raycaster.cctvBitmap,
                            cctvTick = gameViewModel.cctvFrameCounter.value,
                            onMoveInput = { fwd, strafe -> gameViewModel.setMovementInput(fwd, strafe) },
                            onLookDelta = { delta -> gameViewModel.addLookDelta(delta) },
                            onKeyTurn = { dir -> gameViewModel.setKeyTurn(dir) },
                            onCycleLamp = { gameViewModel.cycleLampMode() },
                            onCameraFlash = { gameViewModel.triggerCameraFlash() },
                            onHoldBreath = { holding -> gameViewModel.setHoldBreath(holding) },
                            onInteract = { gameViewModel.interact() },
                            onToggleClipboard = { gameViewModel.toggleClipboard() },
                            onCloseOverlay = { gameViewModel.closeOverlay() },
                            onSelectCctv = { ch -> gameViewModel.selectCctvChannel(ch) },
                            onToggleWing = { wing -> gameViewModel.togglePowerWing(wing) },
                            onKeypadDigit = { d -> gameViewModel.pressKeypadDigit(d) },
                            onKeypadClear = { gameViewModel.clearKeypad() },
                            onKeypadSubmit = { gameViewModel.submitKeypad() },
                            onToggleAudio = { gameViewModel.toggleAudio() },
                            onAbortShift = { gameViewModel.abortToBriefing() }
                        )
                    }

                    GamePhase.OUTCOME_WIN -> {
                        BackHandler(enabled = true) {
                            gameViewModel.abortToBriefing()
                        }
                        OutcomeScreen(
                            isWin = true,
                            state = state,
                            onReplay = { gameViewModel.startNewShift() },
                            onReturnBriefing = { gameViewModel.abortToBriefing() }
                        )
                    }

                    GamePhase.OUTCOME_LOSE -> {
                        BackHandler(enabled = true) {
                            gameViewModel.abortToBriefing()
                        }
                        OutcomeScreen(
                            isWin = false,
                            state = state,
                            onReplay = { gameViewModel.startNewShift() },
                            onReturnBriefing = { gameViewModel.abortToBriefing() }
                        )
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        gameViewModel.onAppPause()
    }

    override fun onResume() {
        super.onResume()
        gameViewModel.onAppResume()
    }
}
