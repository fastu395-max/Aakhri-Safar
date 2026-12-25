package com.example.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.MutedFog
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import com.example.ui.theme.SodiumAmber
import com.example.ui.theme.StationSlate
import com.example.ui.theme.VoidBlack

@Composable
fun PhoneYouTubeOverlay(
    transcript: String,
    progress: Float,
    onClose: () -> Unit,
) {
    val previewThumb = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_youtube_thumbnail_1798194822557)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.86f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Smartphone bezel frame (landscape)
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0E0E10),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .border(3.dp, Color(0xFF2D333C), RoundedCornerShape(28.dp)),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                // App top bar mimicking realistic video app
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(24.dp, 17.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(SignalCrimsonBright),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            text = "YouTube",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = "•  10:08 PM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedFog,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("close_youtube_button"),
                    ) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cd_close), tint = Color.White)
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    // Video player thumbnail with live documentary progress bar
                    Box(
                        modifier = Modifier
                            .weight(1.25f)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black),
                    ) {
                        AsyncImage(
                            model = R.drawable.img_youtube_thumbnail_1798194822557,
                            contentDescription = stringResource(R.string.cd_youtube_thumb),
                            placeholder = previewThumb,
                            error = previewThumb,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                                        startY = 80f,
                                    )
                                ),
                        )
                        // Red LIVE / mystery badge
                        Surface(
                            color = SignalCrimson.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp),
                        ) {
                            Text(
                                text = "PARANORMAL DOC",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        // Narrator caption overlay inside video frame
                        Text(
                            text = transcript,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ParchmentWhite,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 10.dp, end = 10.dp, bottom = 14.dp),
                        )
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            color = SignalCrimsonBright,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(3.dp),
                        )
                    }

                    // Video metadata & recommendation column
                    Column(
                        modifier = Modifier.weight(0.95f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "THE HAUNTED RAILWAY STATION – REAL STORY?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Visibility, null, tint = MutedFog, modifier = Modifier.size(14.dp))
                            Text(
                                text = "1.4M views  •  3 years ago",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedFog,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(StationSlate),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("R", style = MaterialTheme.typography.labelSmall, color = SodiumAmber)
                            }
                            Text(
                                text = "Raat Ke Raaz • 890K subs",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedFog,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ThumbUp, null, tint = MutedFog, modifier = Modifier.size(16.dp))
                            Text("64K", style = MaterialTheme.typography.labelSmall, color = MutedFog)
                        }
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = onClose,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("finish_youtube_button"),
                        ) {
                            Text("PHONE BAND KARO", style = MaterialTheme.typography.labelLarge, color = ParchmentWhite)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewspaperOverlay(
    onCloseAndReveal: () -> Unit,
) {
    val previewPaper = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_newspaper_clipping_1798194821985)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.90f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF17130F),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .border(1.5.dp, SodiumAmber.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = R.drawable.img_newspaper_clipping_1798194821985,
                    contentDescription = stringResource(R.string.cd_newspaper),
                    placeholder = previewPaper,
                    error = previewPaper,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .weight(1.1f)
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "ARCHIVAL CLIPPING • 1971",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCrimsonBright,
                    )
                    Text(
                        text = "PATNA EXPRESS — 2:17 AM MYSTERY",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ParchmentWhite,
                    )
                    Text(
                        text = "12 October 1971 ko Coach S-3 mein safar kar rahe ek bujurg dampati ki laash Patna Junction se pehle 2:17 AM par rahasyamayi tareeke se gayab ho gayi thi. Us din ke baad se jo bhi unke saamne baithkar chai peeta hai...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParchmentWhite.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onCloseAndReveal,
                        colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("close_newspaper_button"),
                    ) {
                        Text("PEECHE DEKHO...", style = MaterialTheme.typography.labelLarge, color = ParchmentWhite)
                    }
                }
            }
        }
    }
}
