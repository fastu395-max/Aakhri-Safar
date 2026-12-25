package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.audio.SpatialAudioEngine
import com.example.game.data.CheckpointStore
import com.example.game.engine.GameRenderer
import com.example.game.model.AppScreen
import com.example.game.model.CutsceneType
import com.example.game.model.GameUiState
import com.example.game.story.StoryDirector
import com.example.ui.game.EndingScreen
import com.example.ui.game.NewspaperOverlay
import com.example.ui.game.PauseOverlay
import com.example.ui.game.PhoneYouTubeOverlay
import com.example.ui.game.PlayingHudOverlay
import com.example.ui.game.TitleScreen
import com.example.ui.game.TouchControlsOverlay
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private lateinit var audio: SpatialAudioEngine
    private lateinit var checkpoints: CheckpointStore
    private lateinit var director: StoryDirector
    private lateinit var renderer: GameRenderer
    private var glView: GLSurfaceView? = null

    private val uiStateFlow = MutableStateFlow(GameUiState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        audio = SpatialAudioEngine(applicationContext)
        checkpoints = CheckpointStore(applicationContext)
        director = StoryDirector(audio, checkpoints)
        renderer = GameRenderer(director)

        uiStateFlow.value = director.uiState
        director.onUiUpdated = { newState ->
            val prevMarker = uiStateFlow.value.markerProjection
            uiStateFlow.value = newState.copy(markerProjection = prevMarker)
        }
        renderer.markerCallback = { marker ->
            uiStateFlow.value = uiStateFlow.value.copy(markerProjection = marker)
        }

        setContent {
            MyApplicationTheme {
                val state by uiStateFlow.collectAsStateWithLifecycle()
                AakhriSafarApp(
                    state = state,
                    director = director,
                    onAttachGlView = { view -> glView = view },
                    renderer = renderer,
                )
            }
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        if (director.uiState.screen == AppScreen.PLAYING) {
            audio.setPaused(false)
        }
    }

    override fun onPause() {
        super.onPause()
        glView?.onPause()
        audio.setPaused(true)
    }

    override fun onDestroy() {
        super.onDestroy()
        audio.release()
    }
}

@Composable
private fun AakhriSafarApp(
    state: GameUiState,
    director: StoryDirector,
    onAttachGlView: (GLSurfaceView) -> Unit,
    renderer: GameRenderer,
) {
    BackHandler(enabled = state.screen == AppScreen.PLAYING || state.screen == AppScreen.PAUSED) {
        when {
            state.showYouTubeOverlay -> director.closePhoneYouTube()
            state.showNewspaperOverlay -> director.closeNewspaperAndTriggerTwist()
            state.screen == AppScreen.PLAYING -> director.pauseGame()
            state.screen == AppScreen.PAUSED -> director.resumeGame()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        when (state.screen) {
            AppScreen.TITLE -> {
                TitleScreen(
                    savedChapter = state.savedChapter,
                    onStartNew = { director.startNewGame() },
                    onContinue = { director.continueGame() },
                    onSelectChapter = { director.jumpToChapter(it) },
                )
            }

            AppScreen.PLAYING, AppScreen.PAUSED -> {
                // Live 3D OpenGL ES world viewport
                AndroidView(
                    factory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            setEGLContextClientVersion(2)
                            preserveEGLContextOnPause = true
                            setRenderer(renderer)
                            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                            onAttachGlView(this)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                DisposableEffect(Unit) {
                    onDispose { }
                }

                // Touchscreen controls (hidden during full overlays or cutscenes)
                if (state.screen == AppScreen.PLAYING &&
                    !state.showYouTubeOverlay &&
                    !state.showNewspaperOverlay &&
                    state.cutscene == CutsceneType.NONE
                ) {
                    TouchControlsOverlay(
                        interactPrompt = state.interactPrompt,
                        showPhoneButton = state.showPhoneButton,
                        isRunning = state.isRunning,
                        horrorIntensity = state.horrorIntensity,
                        onMoveChange = { x, y ->
                            director.moveInputX = x
                            director.moveInputY = y
                        },
                        onLookDelta = { dx, dy -> director.addLookDelta(dx, dy) },
                        onInteract = { director.triggerInteract() },
                        onRunToggle = { running -> director.runningInput = running },
                        onPhoneClick = { director.openPhoneYouTube() },
                    )
                }

                // Diegetic HUD, subtitles, waypoints, horror post-effects
                PlayingHudOverlay(
                    state = state,
                    onPause = { director.pauseGame() },
                    onDialogueTap = { director.advanceDialogue() },
                )

                // Chapter 3 realistic YouTube video overlay
                if (state.showYouTubeOverlay) {
                    PhoneYouTubeOverlay(
                        transcript = state.youTubeTranscript,
                        progress = state.youTubeProgress,
                        onClose = { director.closePhoneYouTube() },
                    )
                }

                // Chapter 7 old 1971 newspaper clipping reveal overlay
                if (state.showNewspaperOverlay) {
                    NewspaperOverlay(
                        onCloseAndReveal = { director.closeNewspaperAndTriggerTwist() },
                    )
                }

                // Pause menu overlay
                if (state.screen == AppScreen.PAUSED) {
                    PauseOverlay(
                        soundEnabled = state.soundEnabled,
                        onResume = { director.resumeGame() },
                        onRestart = { director.restartCheckpoint() },
                        onToggleSound = { director.toggleSound() },
                        onMainMenu = { director.returnToTitle() },
                    )
                }
            }

            AppScreen.ENDING -> {
                EndingScreen(
                    onPlayAgain = { director.startNewGame() },
                    onMainMenu = { director.returnToTitle() },
                )
            }
        }
    }
}
