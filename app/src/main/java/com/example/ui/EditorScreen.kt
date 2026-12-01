package com.example.ui

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.data.model.DimensionMode
import com.example.data.model.MusicCatalog
import com.example.data.model.TransitionStyle
import com.example.data.model.VideoProject
import com.example.ui.components.AnimatedVideoPreview
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ConstructEmerald
import com.example.ui.theme.MidnightObsidian
import java.io.File

@Composable
fun EditorScreen(
    project: VideoProject?,
    exportState: ExportUiState,
    onAutoOptimizeDuration: (Double) -> Unit,
    onSceneDurationChange: (Int, Double) -> Unit,
    onMusicSettingsChange: (String, Float, Boolean) -> Unit,
    onVisualControlsChange: (TransitionStyle, Boolean, DimensionMode) -> Unit,
    onRegenerateScene: (Int) -> Unit,
    onExportMp4: () -> Unit,
    onSaveToGallery: () -> Unit,
    onShareMp4: () -> Unit,
    onNavigateToStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    if (project == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieCreation,
                    contentDescription = null,
                    tint = CadCyan,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Belum Ada Video di Editor",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Buat video baru dari teks di tab Studio AI atau buka proyek tersimpan di tab Cloud.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onNavigateToStudio,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CadCyan,
                        contentColor = MidnightObsidian
                    )
                ) {
                    Text("Buka Studio AI", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Title & Cloud Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${project.styleEnum().title} • ${project.dimensionEnum().label} • ${project.scenes.size} Adegan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ConstructEmerald.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = ConstructEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Cloud Sync",
                            style = MaterialTheme.typography.labelMedium,
                            color = ConstructEmerald
                        )
                    }
                }
            }

            // Live Interactive Video & Audio Player
            AnimatedVideoPreview(project = project)

            // Third-party Cloud URL link if available
            if (!project.cloudVideoUrl.isNullOrBlank()) {
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, project.cloudVideoUrl.toUri())
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Buka Video Cloud API Pihak Ketiga")
                }
            }

            // Export Progress / Actions Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (exportState is ExportUiState.Exporting) {
                        Text(
                            text = exportState.message,
                            style = MaterialTheme.typography.labelLarge,
                            color = CadCyan
                        )
                        LinearProgressIndicator(
                            progress = { exportState.progress.coerceIn(0f, 1f) },
                            color = CadCyan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    } else if (exportState is ExportUiState.Error) {
                        Text(
                            text = exportState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onExportMp4,
                            enabled = exportState !is ExportUiState.Exporting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CadCyan,
                                contentColor = MidnightObsidian
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_mp4_button")
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Render MP4", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onSaveToGallery,
                            enabled = !project.localVideoPath.isNullOrBlank() && exportState !is ExportUiState.Exporting,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("save_gallery_button")
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Galeri")
                        }

                        OutlinedButton(
                            onClick = onShareMp4,
                            enabled = !project.localVideoPath.isNullOrBlank() && exportState !is ExportUiState.Exporting,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("share_mp4_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Bagikan MP4", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Auto-Duration & Transition & CAD Overlay Editing
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Timer, null, tint = CadCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sesuaikan Durasi & Transisi Otomatis",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Text(
                        text = "Klik durasi target untuk menyelaraskan panjang tiap adegan dengan ketukan musik:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(10.0, 15.0, 24.0, 36.0).forEach { sec ->
                            FilterChip(
                                selected = kotlin.math.abs(project.totalDurationSec - sec) < 1.5,
                                onClick = { onAutoOptimizeDuration(sec) },
                                label = { Text("${sec.toInt()}d") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auto_duration_${sec.toInt()}s")
                            )
                        }
                    }

                    Text(
                        text = "Transisi & Mode 2D/3D",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TransitionStyle.entries.forEach { tStyle ->
                            FilterChip(
                                selected = project.transitionEnum() == tStyle,
                                onClick = {
                                    onVisualControlsChange(
                                        tStyle,
                                        project.cadOverlayEnabled,
                                        project.dimensionEnum()
                                    )
                                },
                                label = { Text(tStyle.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.GridOn, null, tint = CadCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Grid & HUD AutoCAD Blueprint", style = MaterialTheme.typography.labelLarge)
                        }
                        Switch(
                            checked = project.cadOverlayEnabled,
                            onCheckedChange = { enabled ->
                                onVisualControlsChange(
                                    project.transitionEnum(),
                                    enabled,
                                    project.dimensionEnum()
                                )
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DimensionMode.entries.forEach { dim ->
                            FilterChip(
                                selected = project.dimensionEnum() == dim,
                                onClick = {
                                    onVisualControlsChange(
                                        project.transitionEnum(),
                                        project.cadOverlayEnabled,
                                        dim
                                    )
                                },
                                label = { Text(dim.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Background Music Selector & Mixer
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MusicNote, null, tint = CinemaAmber, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Musik Latar Otomatis", style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(
                            checked = project.autoMusicEnabled,
                            onCheckedChange = { auto ->
                                onMusicSettingsChange(
                                    project.musicTrackId,
                                    project.musicVolume.toFloat(),
                                    auto
                                )
                            }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MusicCatalog.tracks.forEach { track ->
                            val selected = project.musicTrackId == track.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onMusicSettingsChange(
                                        track.id,
                                        project.musicVolume.toFloat(),
                                        false
                                    )
                                },
                                label = { Text("${track.title} (${track.bpm} BPM)") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Volume Musik",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Slider(
                            value = project.musicVolume.toFloat().coerceIn(0f, 1f),
                            onValueChange = { vol ->
                                onMusicSettingsChange(
                                    project.musicTrackId,
                                    vol,
                                    project.autoMusicEnabled
                                )
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = CinemaAmber,
                                activeTrackColor = CinemaAmber
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${(project.musicVolume * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // AI Structural Engineering Analysis Card
            if (!project.structuralSummary.isNullOrBlank()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CadCyan.copy(alpha = 0.08f)),
                    border = BorderStroke(1.dp, CadCyan.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Architecture, null, tint = CadCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Analisis Struktur & Sinematografi AI",
                                style = MaterialTheme.typography.titleMedium,
                                color = CadCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = project.structuralSummary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Per-Scene Timeline Cards
            Text(
                text = "Timeline Adegan & Konstruksi (${project.scenes.size})",
                style = MaterialTheme.typography.titleMedium
            )

            project.scenes.forEachIndexed { idx, scene ->
                val bmp = remember(scene.localImagePath) {
                    if (scene.localImagePath.isNotBlank() && File(scene.localImagePath).exists()) {
                        BitmapFactory.decodeFile(scene.localImagePath)?.asImageBitmap()
                    } else null
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = scene.phaseLabel,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 104.dp, height = 62.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = project.styleEnum().previewDrawableRes),
                                    contentDescription = scene.phaseLabel,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 104.dp, height = 62.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${scene.sceneNumber}. ${scene.phaseLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Progres: ${scene.cadProgressPercent}% • ${scene.cameraMotion}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CadCyan
                                )
                                Text(
                                    text = scene.narration,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { onRegenerateScene(idx) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("regen_scene_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Render ulang frame AI adegan ${scene.sceneNumber}",
                                    tint = CinemaAmber
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Durasi: ${String.format("%.1fs", scene.durationSec)}",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.width(92.dp)
                            )
                            Slider(
                                value = scene.durationSec.toFloat().coerceIn(1.5f, 12f),
                                onValueChange = { onSceneDurationChange(idx, it.toDouble()) },
                                valueRange = 1.5f..12f,
                                colors = SliderDefaults.colors(
                                    thumbColor = CadCyan,
                                    activeTrackColor = CadCyan
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
