package com.example.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SodiumAmber
import com.example.ui.theme.TubeCyan
import com.example.ui.theme.VoidBlack
import kotlin.math.min
import kotlin.math.sqrt

@Composable
fun TouchControlsOverlay(
    interactPrompt: String?,
    showPhoneButton: Boolean,
    isRunning: Boolean,
    horrorIntensity: Float,
    onMoveChange: (Float, Float) -> Unit,
    onLookDelta: (Float, Float) -> Unit,
    onInteract: () -> Unit,
    onRunToggle: (Boolean) -> Unit,
    onPhoneClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (horrorIntensity > 0.65f) SignalCrimson else SodiumAmber

    Box(modifier = modifier.fillMaxSize()) {
        // Right half invisible camera look drag zone
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.56f)
                .fillMaxHeight()
                .testTag("camera_look_zone")
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onLookDelta(dragAmount.x, dragAmount.y)
                        }
                    )
                }
        )

        // Bottom control row with safe navigation bar padding
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            // Left virtual joystick
            VirtualJoystick(
                accentColor = accent,
                onMove = onMoveChange,
                modifier = Modifier.testTag("virtual_joystick"),
            )

            // Right action cluster (Phone, Run, Contextual Interact)
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedVisibility(
                    visible = showPhoneButton,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                ) {
                    Surface(
                        onClick = onPhoneClick,
                        shape = RoundedCornerShape(28.dp),
                        color = TubeCyan.copy(alpha = 0.22f),
                        modifier = Modifier
                            .height(52.dp)
                            .border(1.5.dp, TubeCyan.copy(alpha = 0.85f), RoundedCornerShape(28.dp))
                            .testTag("phone_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Smartphone,
                                contentDescription = stringResource(R.string.cd_phone),
                                tint = TubeCyan,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.btn_phone),
                                style = MaterialTheme.typography.labelLarge,
                                color = ParchmentWhite,
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // Contextual Interact button
                    AnimatedVisibility(
                        visible = interactPrompt != null,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut(),
                    ) {
                        Surface(
                            onClick = onInteract,
                            shape = RoundedCornerShape(30.dp),
                            color = accent.copy(alpha = 0.90f),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("interact_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TouchApp,
                                    contentDescription = interactPrompt ?: stringResource(R.string.btn_interact),
                                    tint = if (horrorIntensity > 0.65f) ParchmentWhite else VoidBlack,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = (interactPrompt ?: stringResource(R.string.btn_interact)).uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (horrorIntensity > 0.65f) ParchmentWhite else VoidBlack,
                                )
                            }
                        }
                    }

                    // Run hold/toggle button
                    Surface(
                        onClick = { onRunToggle(!isRunning) },
                        shape = CircleShape,
                        color = if (isRunning) accent.copy(alpha = 0.85f) else VoidBlack.copy(alpha = 0.56f),
                        modifier = Modifier
                            .size(56.dp)
                            .border(
                                width = 1.5.dp,
                                color = if (isRunning) ParchmentWhite else ParchmentWhite.copy(alpha = 0.35f),
                                shape = CircleShape,
                            )
                            .testTag("run_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.DirectionsRun,
                                contentDescription = stringResource(R.string.btn_run),
                                tint = if (isRunning && horrorIntensity <= 0.65f) VoidBlack else ParchmentWhite,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    accentColor: Color,
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizeDp = 120.dp
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        VoidBlack.copy(alpha = 0.42f),
                        VoidBlack.copy(alpha = 0.68f),
                    )
                )
            )
            .border(1.5.dp, ParchmentWhite.copy(alpha = 0.24f), CircleShape)
            .pointerInput(Unit) {
                val radius = size.width / 2f
                val maxKnob = radius * 0.62f
                detectDragGestures(
                    onDragStart = { start ->
                        val dx = start.x - radius
                        val dy = start.y - radius
                        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                        val clamped = min(dist, maxKnob)
                        val ox = dx / dist * clamped
                        val oy = dy / dist * clamped
                        knobOffset = Offset(ox, oy)
                        onMove(ox / maxKnob, -oy / maxKnob)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val dx = change.position.x - radius
                        val dy = change.position.y - radius
                        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                        val clamped = min(dist, maxKnob)
                        val ox = dx / dist * clamped
                        val oy = dy / dist * clamped
                        knobOffset = Offset(ox, oy)
                        onMove(ox / maxKnob, -oy / maxKnob)
                    },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    tryAwaitRelease()
                    knobOffset = Offset.Zero
                    onMove(0f, 0f)
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = accentColor.copy(alpha = 0.28f),
                radius = size.minDimension * 0.32f,
                center = center,
                style = Stroke(width = 2f),
            )
            // Subtle cardinal ticks
            val r = size.minDimension * 0.43f
            drawCircle(ParchmentWhite.copy(alpha = 0.35f), 3f, Offset(center.x, center.y - r))
            drawCircle(ParchmentWhite.copy(alpha = 0.35f), 3f, Offset(center.x, center.y + r))
            drawCircle(ParchmentWhite.copy(alpha = 0.35f), 3f, Offset(center.x - r, center.y))
            drawCircle(ParchmentWhite.copy(alpha = 0.35f), 3f, Offset(center.x + r, center.y))

            val knobPos = Offset(center.x + knobOffset.x, center.y + knobOffset.y)
            drawCircle(
                color = accentColor.copy(alpha = 0.85f),
                radius = size.minDimension * 0.19f,
                center = knobPos,
            )
            drawCircle(
                color = ParchmentWhite.copy(alpha = 0.9f),
                radius = size.minDimension * 0.09f,
                center = knobPos,
            )
        }
    }
}
