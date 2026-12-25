package com.example.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.model.ChapterId
import com.example.game.model.GameUiState
import com.example.game.model.SpeakerMood
import com.example.ui.theme.CoachSteel
import com.example.ui.theme.IndianRailYellow
import com.example.ui.theme.MutedFog
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import com.example.ui.theme.SodiumAmber
import com.example.ui.theme.StationSlate
import com.example.ui.theme.TubeCyan
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt

@Composable
fun TitleScreen(
    savedChapter: ChapterId?,
    onStartNew: () -> Unit,
    onContinue: () -> Unit,
    onSelectChapter: (ChapterId) -> Unit,
) {
    var showChapters by remember { mutableStateOf(false) }
    val previewBg = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_title_bg_1798194820718)
    } else null

    Box(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        AsyncImage(
            model = R.drawable.img_title_bg_1798194820718,
            contentDescription = stringResource(R.string.cd_title_bg),
            placeholder = previewBg,
            error = previewBg,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Atmospheric gradient scrim so typography dominates cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            VoidBlack.copy(alpha = 0.90f),
                            VoidBlack.copy(alpha = 0.62f),
                            VoidBlack.copy(alpha = 0.25f),
                        )
                    )
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            VoidBlack.copy(alpha = 0.55f),
                            Color.Transparent,
                            VoidBlack.copy(alpha = 0.78f),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .safeDrawingPadding()
                .padding(horizontal = 42.dp, vertical = 28.dp)
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Train, null, tint = SodiumAmber, modifier = Modifier.size(16.dp))
                Text(
                    text = "NDLS  →  CNB  →  PRYJ  →  BSB  →  PNBE",
                    style = MaterialTheme.typography.labelMedium,
                    color = SodiumAmber,
                )
            }
            Text(
                text = stringResource(R.string.game_title),
                style = MaterialTheme.typography.displayLarge,
                color = ParchmentWhite,
            )
            Text(
                text = stringResource(R.string.game_subtitle),
                style = MaterialTheme.typography.headlineSmall,
                color = SignalCrimsonBright,
                letterSpacing = 6.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Ek aam train safar jo raat ke 2:17 baje ek bhayanak sach ban jaata hai.",
                style = MaterialTheme.typography.bodyLarge,
                color = ParchmentWhite.copy(alpha = 0.80f),
            )
            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onStartNew,
                    colors = ButtonDefaults.buttonColors(containerColor = SodiumAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("start_game_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = VoidBlack, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_play),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = VoidBlack,
                    )
                }

                if (savedChapter != null && savedChapter != ChapterId.CH1_NEW_DELHI) {
                    OutlinedButton(
                        onClick = onContinue,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("continue_game_button"),
                    ) {
                        Text(
                            text = "${stringResource(R.string.btn_continue)} (CH ${savedChapter.number})",
                            style = MaterialTheme.typography.labelLarge,
                            color = ParchmentWhite,
                        )
                    }
                }
            }

            Surface(
                onClick = { showChapters = true },
                color = Color.Transparent,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("chapters_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    Icon(Icons.Rounded.MenuBook, null, tint = MutedFog, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.btn_chapters),
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedFog,
                    )
                }
            }
        }

        // Bottom subtle warning tag
        Text(
            text = "HEADPHONES RECOMMENDED  •  3D FIRST-PERSON HORROR",
            style = MaterialTheme.typography.labelSmall,
            color = MutedFog.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
        )

        if (showChapters) {
            ChapterSelectModal(
                onSelect = {
                    showChapters = false
                    onSelectChapter(it)
                },
                onClose = { showChapters = false },
            )
        }
    }
}

@Composable
private fun ChapterSelectModal(
    onSelect: (ChapterId) -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.85f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = StationSlate,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .border(1.dp, SodiumAmber.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("SELECT CHAPTER", style = MaterialTheme.typography.headlineSmall, color = SodiumAmber)
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_chapters_button")) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cd_close), tint = ParchmentWhite)
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(230.dp),
                ) {
                    items(ChapterId.entries) { ch ->
                        Surface(
                            onClick = { onSelect(ch) },
                            shape = RoundedCornerShape(10.dp),
                            color = CoachSteel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chapter_item_${ch.number}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "CH ${ch.number} — ${ch.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ParchmentWhite,
                                    )
                                    Text(
                                        text = "${ch.station.englishName} (${ch.station.code})  •  ${ch.timeLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedFog,
                                    )
                                }
                                Icon(Icons.Rounded.PlayArrow, null, tint = SodiumAmber, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlayingHudOverlay(
    state: GameUiState,
    onPause: () -> Unit,
    onDialogueTap: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val fullW = constraints.maxWidth.toFloat()
        val fullH = constraints.maxHeight.toFloat()

        // Atmospheric radial horror vignette
        if (state.horrorIntensity > 0.08f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                VoidBlack.copy(alpha = (0.35f + state.horrorIntensity * 0.48f).coerceAtMost(0.85f)),
                            )
                        )
                    ),
            )
        }

        // Vision blur / red tint during ghost climax
        if (state.visionBlurAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A060A).copy(alpha = state.visionBlurAlpha * 0.45f)),
            )
        }
        if (state.redTintAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SignalCrimson.copy(alpha = state.redTintAlpha * 0.36f)),
            )
        }

        // Projected 3D waypoint marker showing exact direction & distance
        state.markerProjection?.let { mk ->
            if (mk.visible && mk.inFront) {
                val px = (mk.screenX * fullW).roundToInt()
                val py = (mk.screenY * fullH).roundToInt()
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.offset { IntOffset(px - 44, py - 46) },
                ) {
                    Surface(
                        color = VoidBlack.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(1.dp, SodiumAmber.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Rounded.LocationOn, null, tint = SodiumAmber, modifier = Modifier.size(12.dp))
                            Text(
                                text = "${mk.label} ${mk.distanceMeters}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentWhite,
                            )
                        }
                    }
                }
            }
        }

        // Top HUD: authentic station/time badge + Hinglish mission objective + Pause button
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = VoidBlack.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.border(1.dp, IndianRailYellow.copy(alpha = 0.6f), RoundedCornerShape(8.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(if (state.horrorIntensity > 0.6f) SignalCrimsonBright else IndianRailYellow, CircleShape),
                        )
                        Text(
                            text = "${state.station.englishName}  •  ${state.station.code}  •  ${state.timeText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ParchmentWhite,
                        )
                    }
                }

                if (state.objectiveText.isNotEmpty() && state.cutscene == com.example.game.model.CutsceneType.NONE) {
                    Surface(
                        color = VoidBlack.copy(alpha = 0.66f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.widthIn(max = 420.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Bookmark, null, tint = SodiumAmber, modifier = Modifier.size(14.dp))
                            Text(
                                text = state.objectiveText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite.copy(alpha = 0.92f),
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onPause,
                modifier = Modifier
                    .background(VoidBlack.copy(alpha = 0.60f), CircleShape)
                    .border(1.dp, ParchmentWhite.copy(alpha = 0.25f), CircleShape)
                    .testTag("pause_button"),
            ) {
                Icon(Icons.Rounded.Pause, stringResource(R.string.cd_pause), tint = ParchmentWhite)
            }
        }

        // Empty shopping bag shock toast (Chapter 4 Prayagraj)
        AnimatedVisibility(
            visible = state.showBagEmptyToast,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp),
        ) {
            Surface(
                color = SignalCrimson.copy(alpha = 0.92f),
                shape = RoundedCornerShape(10.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Warning, null, tint = ParchmentWhite, modifier = Modifier.size(16.dp))
                    Text("BAG BILKUL KHAALI HAI — CHIPS AUR KURKURE GAYAB!", style = MaterialTheme.typography.labelMedium, color = ParchmentWhite)
                }
            }
        }

        // Chapter Title Card Banner
        AnimatedVisibility(
            visible = state.chapterBannerTitle != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 80.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.chapterBannerTitle.orEmpty(),
                    style = MaterialTheme.typography.displayMedium,
                    color = ParchmentWhite,
                )
                Text(
                    text = state.chapterBannerSub.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = SodiumAmber,
                )
            }
        }

        // Flashback supernatural caption (Chapter 7)
        if (state.flashbackCaption != null) {
            Text(
                text = state.flashbackCaption,
                style = MaterialTheme.typography.headlineSmall,
                color = SignalCrimsonBright,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 86.dp, start = 32.dp, end = 32.dp),
            )
        }

        // Bottom Dialogue Subtitle Box (tap to advance)
        state.activeDialogue?.let { line ->
            val speakerColor = when (line.speakerMood) {
                SpeakerMood.GHOST -> SignalCrimsonBright
                SpeakerMood.UNSETTLING -> TubeCyan
                SpeakerMood.PA_SYSTEM -> IndianRailYellow
                SpeakerMood.SOORAJ -> SodiumAmber
                else -> ParchmentWhite
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp, start = 156.dp, end = 156.dp)
                    .widthIn(max = 580.dp)
                    .clickable(onClick = onDialogueTap)
                    .testTag("dialogue_box"),
            ) {
                Surface(
                    color = VoidBlack.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = speakerColor.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = line.speaker,
                            style = MaterialTheme.typography.labelMedium,
                            color = speakerColor,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = ParchmentWhite,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        // Sudden lightning / horror flash
        if (state.flashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = state.flashAlpha * 0.75f)),
            )
        }

        // Smooth black fade transition / ending blackout
        if (state.blackFadeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = state.blackFadeAlpha.coerceIn(0f, 1f))),
            )
        }
    }
}

@Composable
fun PauseOverlay(
    soundEnabled: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onToggleSound: () -> Unit,
    onMainMenu: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.82f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = StationSlate,
            modifier = Modifier
                .width(340.dp)
                .border(1.dp, SodiumAmber.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.pause_title), style = MaterialTheme.typography.displayMedium, color = ParchmentWhite)
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = SodiumAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = VoidBlack)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_resume), style = MaterialTheme.typography.labelLarge, color = VoidBlack)
                }
                OutlinedButton(
                    onClick = onRestart,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restart_checkpoint_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, null, tint = ParchmentWhite, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_restart), style = MaterialTheme.typography.labelLarge, color = ParchmentWhite)
                }
                OutlinedButton(
                    onClick = onToggleSound,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("toggle_sound_button"),
                ) {
                    Icon(
                        if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        null,
                        tint = ParchmentWhite,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(if (soundEnabled) R.string.sound_on else R.string.sound_off),
                        style = MaterialTheme.typography.labelLarge,
                        color = ParchmentWhite,
                    )
                }
                OutlinedButton(
                    onClick = onMainMenu,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("main_menu_button"),
                ) {
                    Text(stringResource(R.string.btn_main_menu), style = MaterialTheme.typography.labelLarge, color = SignalCrimsonBright)
                }
            }
        }
    }
}

@Composable
fun EndingScreen(
    onPlayAgain: () -> Unit,
    onMainMenu: () -> Unit,
) {
    val previewEnd = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ending_bg_1798194848683)
    } else null

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = R.drawable.img_ending_bg_1798194848683,
            contentDescription = stringResource(R.string.cd_ending_bg),
            placeholder = previewEnd,
            error = previewEnd,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(1.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f)),
        )
        Column(
            modifier = Modifier.align(Alignment.Center).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.ending_title),
                style = MaterialTheme.typography.displayLarge,
                color = ParchmentWhite,
            )
            Text(
                text = stringResource(R.string.ending_tagline),
                style = MaterialTheme.typography.headlineSmall,
                fontStyle = FontStyle.Italic,
                color = SignalCrimsonBright,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(50.dp).testTag("play_again_button"),
                ) {
                    Text(stringResource(R.string.btn_play_again), style = MaterialTheme.typography.labelLarge, color = ParchmentWhite)
                }
                OutlinedButton(
                    onClick = onMainMenu,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(50.dp).testTag("ending_menu_button"),
                ) {
                    Text(stringResource(R.string.btn_main_menu), style = MaterialTheme.typography.labelLarge, color = ParchmentWhite)
                }
            }
        }
    }
}
