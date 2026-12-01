package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DimensionMode
import com.example.data.model.QuickPromptPresets
import com.example.data.model.RenderEngine
import com.example.data.model.VisualStyle
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ConstructEmerald
import com.example.ui.theme.MidnightObsidian
import kotlin.math.roundToInt

@Composable
fun StudioScreen(
    generationState: GenerationUiState,
    isThirdPartyKeyConfigured: Boolean,
    onGenerateClick: (
        prompt: String,
        dimension: DimensionMode,
        style: VisualStyle,
        engine: RenderEngine,
        autoDuration: Boolean,
        autoMusic: Boolean,
        targetDurationSec: Double
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var promptText by rememberSaveable {
        mutableStateOf(QuickPromptPresets.first().prompt)
    }
    var selectedDimension by rememberSaveable { mutableStateOf(DimensionMode.MODE_3D) }
    var selectedStyle by rememberSaveable { mutableStateOf(VisualStyle.AUTOCAD_CONSTRUCTION) }
    var selectedEngine by rememberSaveable { mutableStateOf(RenderEngine.GEMINI_LOCAL_MP4) }
    var autoDuration by rememberSaveable { mutableStateOf(true) }
    var autoMusic by rememberSaveable { mutableStateOf(true) }
    var targetDurationSec by rememberSaveable { mutableDoubleStateOf(18.0) }

    val isGenerating = generationState is GenerationUiState.Working

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Studio Banner
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, CadCyan.copy(alpha = 0.28f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF0E233F),
                                    Color(0xFF132E4A),
                                    Color(0xFF1B243D)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Architecture,
                                contentDescription = null,
                                tint = CadCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "AI Text-to-Video & AutoCAD Studio",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Ubah deskripsi teks menjadi video 2D/3D (Realistis, Anime, Lukisan) atau animasi konstruksi dari tanah kosong hingga bangunan jadi.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }

            // Quick Prompt Templates
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Template Cepat (AutoCAD & Gaya Visual)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 8.dp)
                ) {
                    items(QuickPromptPresets) { preset ->
                        SuggestionChip(
                            onClick = {
                                promptText = preset.prompt
                                selectedStyle = preset.style
                                selectedDimension = preset.dimension
                            },
                            label = {
                                Text(
                                    text = preset.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = CinemaAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            // Prompt Input
            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                label = { Text("Deskripsikan video atau rencana bangunan Anda") },
                placeholder = { Text("Contoh: Pembangunan villa modern 2 lantai dari tanah kosong dengan struktur baja AutoCAD...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CadCyan,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prompt_input")
            )

            // 2D vs 3D Dimension Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Dimensi Animasi",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DimensionMode.entries.forEach { mode ->
                        val selected = selectedDimension == mode
                        FilterChip(
                            selected = selected,
                            onClick = { selectedDimension = mode },
                            label = {
                                Text(
                                    text = mode.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (mode == DimensionMode.MODE_3D)
                                        Icons.Rounded.ViewInAr else Icons.Rounded.Layers,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CadCyan.copy(alpha = 0.2f),
                                selectedLabelColor = CadCyan,
                                selectedLeadingIconColor = CadCyan
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dimension_${mode.name}")
                        )
                    }
                }
            }

            // 4 Visual Styles Carousel / Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Gaya Visual & Konstruksi",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VisualStyle.entries.forEach { style ->
                        val isSelected = selectedStyle == style
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected)
                                    CadCyan.copy(alpha = 0.14f)
                                else
                                    MaterialTheme.colorScheme.surfaceContainer
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) CadCyan else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .width(178.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedStyle = style }
                                .testTag("style_${style.name}")
                        ) {
                            Column {
                                Box {
                                    Image(
                                        painter = painterResource(id = style.previewDrawableRes),
                                        contentDescription = style.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(104.dp)
                                    )
                                    if (isSelected) {
                                        Surface(
                                            shape = RoundedCornerShape(bottomEnd = 12.dp),
                                            color = CadCyan
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Dipilih",
                                                tint = MidnightObsidian,
                                                modifier = Modifier
                                                    .padding(6.dp)
                                                    .size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = style.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) CadCyan else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = style.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Render Engine + Third-Party API Card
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
                        Icon(
                            imageVector = Icons.Rounded.CloudQueue,
                            contentDescription = null,
                            tint = CinemaAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mesin Rendering & API Pihak Ketiga",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RenderEngine.entries.forEach { engine ->
                            val selected = selectedEngine == engine
                            FilterChip(
                                selected = selected,
                                onClick = { selectedEngine = engine },
                                label = {
                                    Text(
                                        text = if (engine == RenderEngine.GEMINI_LOCAL_MP4) "AI + MP4 Studio" else "Cloud API Pihak 3",
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            )
                        }
                    }

                    Text(
                        text = selectedEngine.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (selectedEngine == RenderEngine.THIRD_PARTY_CLOUD_API) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isThirdPartyKeyConfigured)
                                ConstructEmerald.copy(alpha = 0.15f)
                            else
                                CinemaAmber.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (isThirdPartyKeyConfigured) {
                                    "Status VIDEO_RENDER_API_KEY: Aktif melalui Secrets AI Studio."
                                } else {
                                    "Info: Tambahkan VIDEO_RENDER_API_KEY di panel Secrets AI Studio untuk mengaktifkan render Replicate Cloud. Saat belum diisi, mesin tetap menghasilkan MP4 AI secara otomatis."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isThirdPartyKeyConfigured) ConstructEmerald else CinemaAmber,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // Auto Duration & Background Music Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Speed, null, tint = CadCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Sesuaikan Durasi Otomatis", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "Target: ${targetDurationSec.roundToInt()} detik (sinkron beat)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(checked = autoDuration, onCheckedChange = { autoDuration = it })
                    }

                    AnimatedVisibility(visible = autoDuration) {
                        Slider(
                            value = targetDurationSec.toFloat(),
                            onValueChange = { targetDurationSec = it.toDouble() },
                            valueRange = 8f..45f,
                            colors = SliderDefaults.colors(
                                thumbColor = CadCyan,
                                activeTrackColor = CadCyan
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MusicNote, null, tint = CinemaAmber, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Musik Latar Otomatis AI", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "Pilih musik sesuai suasana gaya & adegan",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(checked = autoMusic, onCheckedChange = { autoMusic = it })
                    }
                }
            }

            // Live Generation Progress / Error Banner
            when (generationState) {
                is GenerationUiState.Working -> {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CadCyan.copy(alpha = 0.12f)),
                        border = BorderStroke(1.dp, CadCyan)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = generationState.stepLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CadCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(generationState.progress * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CadCyan
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { generationState.progress.coerceIn(0f, 1f) },
                                color = CadCyan,
                                trackColor = MaterialTheme.colorScheme.outline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
                is GenerationUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = generationState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                else -> Unit
            }

            // Generate CTA Button
            Button(
                onClick = {
                    onGenerateClick(
                        promptText,
                        selectedDimension,
                        selectedStyle,
                        selectedEngine,
                        autoDuration,
                        autoMusic,
                        targetDurationSec
                    )
                },
                enabled = !isGenerating,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CadCyan,
                    contentColor = MidnightObsidian
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("generate_video_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieFilter,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isGenerating) "Sedang Membuat Video AI..." else "Buat & Render Video Otomatis",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
