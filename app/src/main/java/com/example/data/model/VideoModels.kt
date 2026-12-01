package com.example.data.model

import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class DimensionMode(val label: String, val badge: String) {
    MODE_2D("Animasi 2D", "2D"),
    MODE_3D("Animasi 3D", "3D")
}

enum class VisualStyle(
    val title: String,
    val subtitle: String,
    val previewDrawableRes: Int,
    val defaultTransition: TransitionStyle,
    val defaultMusicId: String
) {
    AUTOCAD_CONSTRUCTION(
        title = "AutoCAD Konstruksi",
        subtitle = "Tanah kosong → Pondasi → Struktur CAD → Bangunan Jadi",
        previewDrawableRes = R.drawable.img_style_autocad,
        defaultTransition = TransitionStyle.CAD_BLUEPRINT_WIPE,
        defaultMusicId = "arch_pulse"
    ),
    REALISTIC(
        title = "Realistis Dunia Nyata",
        subtitle = "Pencahayaan sinematik 8K, tekstur PBR & refleksi nyata",
        previewDrawableRes = R.drawable.img_style_realistic,
        defaultTransition = TransitionStyle.PARALLAX_3D,
        defaultMusicId = "cinematic_horizon"
    ),
    ANIME(
        title = "Animasi Anime",
        subtitle = "Cel-shading tajam, langit dramatis & dinamika 2D/3D",
        previewDrawableRes = R.drawable.img_style_anime,
        defaultTransition = TransitionStyle.SLIDE,
        defaultMusicId = "sakura_breeze"
    ),
    PAINTING(
        title = "Gaya Lukisan",
        subtitle = "Sapuan kuas impasto cat minyak & atmosfer kanvas",
        previewDrawableRes = R.drawable.img_style_painting,
        defaultTransition = TransitionStyle.CROSSFADE,
        defaultMusicId = "warm_canvas"
    )
}

enum class RenderEngine(val title: String, val description: String) {
    GEMINI_LOCAL_MP4(
        title = "Gemini AI + MP4 Studio",
        description = "Storyboard & keyframe AI via Firebase + synthesizer MP4 & musik di perangkat"
    ),
    THIRD_PARTY_CLOUD_API(
        title = "Cloud API Pihak Ketiga",
        description = "Render cloud eksternal (Replicate/Runway) dengan fallback AI MP4 otomatis"
    )
}

enum class RenderStatus(val label: String) {
    DRAFT("Draf"),
    PLANNING("Menyusun Adegan"),
    RENDERING("Merender Video"),
    COMPLETED("Selesai"),
    FAILED("Gagal")
}

enum class TransitionStyle(val label: String) {
    CROSSFADE("Crossfade Halus"),
    CAD_BLUEPRINT_WIPE("Sapuan Blueprint CAD"),
    PARALLAX_3D("Zoom Paralaks 3D"),
    SLIDE("Geser Sinematik")
}

data class MusicTrack(
    val id: String,
    val title: String,
    val mood: String,
    val bpm: Int,
    val rootFreqHz: Double,
    val chordOffsets: List<Double>
)

object MusicCatalog {
    val tracks: List<MusicTrack> = listOf(
        MusicTrack(
            id = "arch_pulse",
            title = "Blueprint Pulse",
            mood = "Arsitektur Modern & Presisi",
            bpm = 110,
            rootFreqHz = 220.0,
            chordOffsets = listOf(1.0, 1.25, 1.5, 1.875)
        ),
        MusicTrack(
            id = "cinematic_horizon",
            title = "Cinematic Horizon",
            mood = "Realistis & Epik",
            bpm = 92,
            rootFreqHz = 196.0,
            chordOffsets = listOf(1.0, 1.2, 1.5, 2.0)
        ),
        MusicTrack(
            id = "sakura_breeze",
            title = "Sakura Breeze",
            mood = "Anime Emosional & Lo-Fi",
            bpm = 124,
            rootFreqHz = 261.63,
            chordOffsets = listOf(1.0, 1.25, 1.5, 1.875)
        ),
        MusicTrack(
            id = "warm_canvas",
            title = "Warm Canvas",
            mood = "Akustik & Lukisan Klasik",
            bpm = 84,
            rootFreqHz = 174.61,
            chordOffsets = listOf(1.0, 1.25, 1.5, 1.75)
        ),
        MusicTrack(
            id = "neon_grid",
            title = "Neon CAD Grid",
            mood = "Futuristik 3D & Synthwave",
            bpm = 128,
            rootFreqHz = 246.94,
            chordOffsets = listOf(1.0, 1.189, 1.498, 1.782)
        )
    )

    fun findById(id: String): MusicTrack = tracks.firstOrNull { it.id == id } ?: tracks.first()
}

data class PromptPreset(
    val title: String,
    val prompt: String,
    val style: VisualStyle,
    val dimension: DimensionMode
)

val QuickPromptPresets = listOf(
    PromptPreset(
        title = "Rumah Tropis 2 Lantai (AutoCAD)",
        prompt = "Pembangunan rumah tinggal modern tropis 2 lantai dari tanah kosong berumput, penggalian pondasi footplat, struktur kolom balok beton CAD wireframe, pemasangan dinding bata ringan, atap datar dak beton, hingga fasad kaca dan taman selesai.",
        style = VisualStyle.AUTOCAD_CONSTRUCTION,
        dimension = DimensionMode.MODE_3D
    ),
    PromptPreset(
        title = "Menara Komersial Baja (CAD 3D)",
        prompt = "Visualisasi konstruksi gedung perkantoran 5 lantai struktur baja dari lahan kosong, pengeboran tiang pancang, perakitan rangka baja H-beam seperti gambar teknik AutoCAD, curtain wall kaca biru reflektif hingga gedung beroperasi malam hari.",
        style = VisualStyle.AUTOCAD_CONSTRUCTION,
        dimension = DimensionMode.MODE_3D
    ),
    PromptPreset(
        title = "Vila Tebing Bali (Realistis)",
        prompt = "Video sinematik kamera drone mengelilingi vila kaca mewah di tebing Uluwatu Bali saat matahari terbenam keemasan dengan kolam renang infinity dan deburan ombak realistis.",
        style = VisualStyle.REALISTIC,
        dimension = DimensionMode.MODE_3D
    ),
    PromptPreset(
        title = "Stasiun Langit Senja (Anime 2D)",
        prompt = "Animasi anime stasiun kereta layang di atas kota pesisir saat langit senja berwarna jingga keunguan, angin meniup kelopak sakura, kereta melintas memantulkan cahaya matahari.",
        style = VisualStyle.ANIME,
        dimension = DimensionMode.MODE_2D
    ),
    PromptPreset(
        title = "Mercusuar Badai (Lukisan)",
        prompt = "Lukisan cat minyak impasto hidup tentang mercusuar batu kuno di karang terjal saat ombak badai biru tua menerjang dan cahaya lentera hangat bersinar menembus kabut.",
        style = VisualStyle.PAINTING,
        dimension = DimensionMode.MODE_2D
    )
)

@Keep
@IgnoreExtraProperties
data class VideoScene(
    val sceneNumber: Int = 1,
    val phaseLabel: String = "",
    val visualPrompt: String = "",
    val narration: String = "",
    val durationSec: Double = 3.0,
    val cameraMotion: String = "ZOOM_IN",
    val cadProgressPercent: Int = 0,
    val localImagePath: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "sceneNumber" to sceneNumber,
        "phaseLabel" to phaseLabel.take(120),
        "visualPrompt" to visualPrompt.take(1000),
        "narration" to narration.take(400),
        "durationSec" to durationSec.coerceIn(1.0, 20.0),
        "cameraMotion" to cameraMotion.take(40),
        "cadProgressPercent" to cadProgressPercent.coerceIn(0, 100),
        "localImagePath" to localImagePath.take(400)
    )
}

@Keep
@IgnoreExtraProperties
data class VideoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val prompt: String = "",
    val dimensionMode: String = DimensionMode.MODE_3D.name,
    val visualStyle: String = VisualStyle.AUTOCAD_CONSTRUCTION.name,
    val renderEngine: String = RenderEngine.GEMINI_LOCAL_MP4.name,
    val renderStatus: String = RenderStatus.DRAFT.name,
    val totalDurationSec: Double = 15.0,
    val autoDurationEnabled: Boolean = true,
    val autoMusicEnabled: Boolean = true,
    val musicTrackId: String = "arch_pulse",
    val musicVolume: Double = 0.75,
    val transitionStyle: String = TransitionStyle.CAD_BLUEPRINT_WIPE.name,
    val cadOverlayEnabled: Boolean = true,
    val structuralSummary: String? = null,
    val cloudVideoUrl: String? = null,
    val thirdPartyJobId: String? = null,
    val localVideoPath: String? = null,
    val scenes: List<VideoScene> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun styleEnum(): VisualStyle = safeEnum(visualStyle, VisualStyle.AUTOCAD_CONSTRUCTION)
    fun dimensionEnum(): DimensionMode = safeEnum(dimensionMode, DimensionMode.MODE_3D)
    fun engineEnum(): RenderEngine = safeEnum(renderEngine, RenderEngine.GEMINI_LOCAL_MP4)
    fun statusEnum(): RenderStatus = safeEnum(renderStatus, RenderStatus.DRAFT)
    fun transitionEnum(): TransitionStyle = safeEnum(transitionStyle, TransitionStyle.CROSSFADE)

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "title" to title.trim().ifBlank { "Proyek Video AI" }.take(120),
            "prompt" to prompt.trim().take(1500),
            "dimensionMode" to dimensionEnum().name,
            "visualStyle" to styleEnum().name,
            "renderEngine" to engineEnum().name,
            "renderStatus" to statusEnum().name,
            "totalDurationSec" to totalDurationSec.coerceIn(3.0, 120.0),
            "autoDurationEnabled" to autoDurationEnabled,
            "autoMusicEnabled" to autoMusicEnabled,
            "musicTrackId" to musicTrackId.ifBlank { "arch_pulse" }.take(60),
            "musicVolume" to musicVolume.coerceIn(0.0, 1.0),
            "transitionStyle" to transitionEnum().name,
            "cadOverlayEnabled" to cadOverlayEnabled,
            "structuralSummary" to structuralSummary?.take(1500),
            "cloudVideoUrl" to cloudVideoUrl?.take(1000),
            "thirdPartyJobId" to thirdPartyJobId?.take(200),
            "localVideoPath" to localVideoPath?.take(500),
            "scenes" to scenes.take(12).map { it.toMap() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

inline fun <reified T : Enum<T>> safeEnum(raw: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: default
