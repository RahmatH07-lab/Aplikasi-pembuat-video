package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DimensionMode
import com.example.data.model.MusicCatalog
import com.example.data.model.TransitionStyle
import com.example.data.model.VideoProject
import com.example.data.model.VisualStyle
import com.example.media.MusicSynthEngine
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ConstructEmerald
import com.example.ui.theme.MidnightObsidian
import kotlinx.coroutines.isActive
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun AnimatedVideoPreview(
    project: VideoProject,
    modifier: Modifier = Modifier
) {
    val scenes = project.scenes
    val totalDurationSec = scenes.sumOf { it.durationSec }.toFloat().coerceAtLeast(3f)

    var isPlaying by remember(project.id) { mutableStateOf(false) }
    var elapsedSec by remember(project.id) { mutableFloatStateOf(0f) }

    val musicEngine = remember { MusicSynthEngine() }
    val scope = rememberCoroutineScope()

    // Sync volume changes in real time
    LaunchedEffect(project.musicVolume) {
        musicEngine.updateVolume(project.musicVolume.toFloat())
    }

    // Start/stop synchronized synthesized background music
    LaunchedEffect(isPlaying, project.musicTrackId) {
        if (isPlaying) {
            musicEngine.startLivePlayback(
                scope = scope,
                trackId = project.musicTrackId,
                volume = project.musicVolume.toFloat()
            )
        } else {
            musicEngine.stopLivePlayback()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            musicEngine.stopLivePlayback()
        }
    }

    // Smooth 60fps animation clock
    LaunchedEffect(isPlaying, totalDurationSec) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (isActive && isPlaying) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = (frameNanos - lastNanos) / 1_000_000_000f
                    val next = elapsedSec + dt
                    elapsedSec = if (next >= totalDurationSec) 0f else next
                }
                lastNanos = frameNanos
            }
        }
    }

    // Determine active scene and transition state
    val (activeIdx, localProgress) = remember(elapsedSec, scenes) {
        if (scenes.isEmpty()) {
            0 to 0f
        } else {
            var acc = 0f
            var foundIdx = 0
            var foundProg = 0f
            for (i in scenes.indices) {
                val dur = scenes[i].durationSec.toFloat().coerceAtLeast(1f)
                if (elapsedSec <= acc + dur || i == scenes.lastIndex) {
                    foundIdx = i
                    foundProg = ((elapsedSec - acc) / dur).coerceIn(0f, 1f)
                    break
                }
                acc += dur
            }
            foundIdx to foundProg
        }
    }

    val currentScene = scenes.getOrNull(activeIdx)
    val nextScene = scenes.getOrNull(activeIdx + 1)

    // Decode scene bitmaps cached by file path
    val currentBitmap: ImageBitmap? = remember(currentScene?.localImagePath) {
        loadBitmapSafely(currentScene?.localImagePath)
    }
    val nextBitmap: ImageBitmap? = remember(nextScene?.localImagePath) {
        loadBitmapSafely(nextScene?.localImagePath)
    }

    val is3D = project.dimensionEnum() == DimensionMode.MODE_3D
    val style = project.styleEnum()
    val transition = project.transitionEnum()

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(18.dp))
                .background(MidnightObsidian)
                .border(
                    width = 1.5.dp,
                    color = if (project.cadOverlayEnabled) CadCyan.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(18.dp)
                )
        ) {
            if (currentScene != null) {
                val scale = when (currentScene.cameraMotion) {
                    "ZOOM_IN" -> 1.0f + (if (is3D) 0.16f else 0.08f) * localProgress
                    "ZOOM_OUT" -> (if (is3D) 1.16f else 1.08f) - (if (is3D) 0.16f else 0.08f) * localProgress
                    else -> if (is3D) 1.08f else 1.03f
                }
                val panX = when (currentScene.cameraMotion) {
                    "PAN_LEFT" -> (0.5f - localProgress) * 48f
                    "PAN_RIGHT" -> (localProgress - 0.5f) * 48f
                    "ORBIT_3D" -> sin(localProgress * PI).toFloat() * 34f
                    else -> 0f
                }
                val tiltY = if (is3D) {
                    when (currentScene.cameraMotion) {
                        "ORBIT_3D" -> (localProgress - 0.5f) * 8f
                        "PAN_RIGHT" -> 3f * (localProgress - 0.5f)
                        "PAN_LEFT" -> -3f * (localProgress - 0.5f)
                        else -> 0f
                    }
                } else 0f

                val drawModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = panX
                        rotationY = tiltY
                        cameraDistance = 16f * density
                    }

                if (currentBitmap != null) {
                    Image(
                        bitmap = currentBitmap,
                        contentDescription = currentScene.phaseLabel,
                        contentScale = ContentScale.Crop,
                        modifier = drawModifier
                    )
                } else {
                    Image(
                        painter = painterResource(id = style.previewDrawableRes),
                        contentDescription = style.title,
                        contentScale = ContentScale.Crop,
                        modifier = drawModifier
                    )
                }

                // Smooth transition into next scene during final 20%
                if (nextScene != null && localProgress > 0.80f) {
                    val t = ((localProgress - 0.80f) / 0.20f).coerceIn(0f, 1f)
                    val overlayMod = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            when (transition) {
                                TransitionStyle.SLIDE -> translationX = size.width * (1f - t)
                                TransitionStyle.CAD_BLUEPRINT_WIPE -> alpha = t
                                TransitionStyle.PARALLAX_3D -> {
                                    alpha = t
                                    scaleX = 1.12f - 0.12f * t
                                    scaleY = 1.12f - 0.12f * t
                                }
                                TransitionStyle.CROSSFADE -> alpha = t
                            }
                        }
                    if (nextBitmap != null) {
                        Image(
                            bitmap = nextBitmap,
                            contentDescription = nextScene.phaseLabel,
                            contentScale = ContentScale.Crop,
                            modifier = overlayMod
                        )
                    }
                }
            }

            // Live AutoCAD Blueprint Grid & Wipe Laser Overlay
            if (project.cadOverlayEnabled || style == VisualStyle.AUTOCAD_CONSTRUCTION) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 36.dp.toPx()
                    var x = 0f
                    while (x < size.width) {
                        drawLine(
                            color = CadCyan.copy(alpha = 0.18f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1f
                        )
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(
                            color = CadCyan.copy(alpha = 0.18f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f
                        )
                        y += step
                    }
                    if (transition == TransitionStyle.CAD_BLUEPRINT_WIPE && localProgress > 0.80f) {
                        val t = ((localProgress - 0.80f) / 0.20f).coerceIn(0f, 1f)
                        val scanX = size.width * t
                        drawLine(
                            color = CadCyan,
                            start = Offset(scanX, 0f),
                            end = Offset(scanX, size.height),
                            strokeWidth = 3.dp.toPx()
                        )
                    }
                }
            }

            // Top HUD telemetry pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MidnightObsidian.copy(alpha = 0.82f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (project.cadOverlayEnabled) {
                            Icon(
                                imageVector = Icons.Rounded.GridOn,
                                contentDescription = null,
                                tint = CadCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text(
                            text = "${project.dimensionEnum().badge} • ${currentScene?.cadProgressPercent ?: 0}% • ${currentScene?.phaseLabel ?: ""}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CadCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MidnightObsidian.copy(alpha = 0.82f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = CinemaAmber,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = MusicCatalog.findById(project.musicTrackId).title,
                            style = MaterialTheme.typography.labelSmall,
                            color = CinemaAmber
                        )
                    }
                }
            }

            // Bottom narration caption gradient
            if (!currentScene?.narration.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MidnightObsidian.copy(alpha = 0.88f))
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = currentScene.narration,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Playback controls & Scrubber
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = CadCyan,
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = { isPlaying = !isPlaying },
                    modifier = Modifier.testTag("preview_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Jeda Preview" else "Putar Preview",
                        tint = MidnightObsidian
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = {
                    elapsedSec = 0f
                    isPlaying = true
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Replay,
                    contentDescription = "Ulangi dari awal",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Slider(
                    value = elapsedSec.coerceIn(0f, totalDurationSec),
                    onValueChange = { newVal ->
                        isPlaying = false
                        elapsedSec = newVal
                    },
                    valueRange = 0f..totalDurationSec,
                    colors = SliderDefaults.colors(
                        thumbColor = CadCyan,
                        activeTrackColor = CadCyan,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = String.format("%.1fs / %.1fs", elapsedSec, totalDurationSec),
                style = MaterialTheme.typography.labelMedium,
                color = ConstructEmerald,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun loadBitmapSafely(path: String?): ImageBitmap? {
    if (path.isNullOrBlank()) return null
    val file = File(path)
    if (!file.exists()) return null
    return try {
        BitmapFactory.decodeFile(path)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
