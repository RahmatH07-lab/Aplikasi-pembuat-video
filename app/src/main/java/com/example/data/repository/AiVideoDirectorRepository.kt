package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.DimensionMode
import com.example.data.model.MusicCatalog
import com.example.data.model.TransitionStyle
import com.example.data.model.VideoProject
import com.example.data.model.VideoScene
import com.example.data.model.VisualStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "AiVideoDirector"

data class PlannedStoryboard(
    val title: String,
    val structuralSummary: String,
    val recommendedMusicId: String,
    val recommendedTransition: TransitionStyle,
    val scenes: List<VideoScene>
)

class AiVideoDirectorRepository(private val appContext: Context) {

    private val directorSchema by lazy {
        val sceneItemSchema = Schema.obj(
            properties = mapOf(
                "sceneNumber" to Schema.integer("Sequential 1-based scene or construction stage number"),
                "phaseLabel" to Schema.string("Short Indonesian title for this scene or AutoCAD construction stage"),
                "visualPrompt" to Schema.string("Detailed English image generation prompt describing exact visual style, lighting, 2D/3D camera angle, and construction progress if applicable"),
                "narration" to Schema.string("Concise Indonesian subtitle narration for this scene"),
                "durationSec" to Schema.double("Recommended duration in seconds between 2.0 and 6.0"),
                "cameraMotion" to Schema.enumeration(
                    values = listOf("ZOOM_IN", "ZOOM_OUT", "PAN_LEFT", "PAN_RIGHT", "ORBIT_3D"),
                    description = "Camera movement directive"
                ),
                "cadProgressPercent" to Schema.integer("Construction completion percentage 0..100 for AutoCAD mode, or story progression percentage")
            )
        )

        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Concise, vivid Indonesian title for the video project (max 60 chars)"),
                "structuralSummary" to Schema.string("For AutoCAD mode: detailed structural engineering summary (area, foundation, column grid, stages, materials). For other styles: cinematography & visual direction summary in Indonesian."),
                "recommendedMusicId" to Schema.enumeration(
                    values = MusicCatalog.tracks.map { it.id },
                    description = "Best matching background music track ID"
                ),
                "recommendedTransition" to Schema.enumeration(
                    values = TransitionStyle.entries.map { it.name },
                    description = "Best matching scene transition style"
                ),
                "scenes" to Schema.array(
                    items = sceneItemSchema,
                    description = "4 to 6 chronological scenes (for AutoCAD construction: strictly progress from 0% empty land -> foundation -> CAD structural frame -> walls & roof -> facade & MEP -> 100% completed building)"
                )
            )
        )
    }

    private val directorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = directorSchema
                temperature = 0.7f
            }
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    suspend fun planStoryboard(
        userPrompt: String,
        style: VisualStyle,
        dimension: DimensionMode
    ): Result<PlannedStoryboard> = try {
        val styleDirective = when (style) {
            VisualStyle.AUTOCAD_CONSTRUCTION -> """
                STYLE: AutoCAD Architectural Construction Timelapse (${dimension.label}).
                CRITICAL REQUIREMENT: Generate EXACTLY 5 or 6 chronological engineering stages starting from:
                - Stage 1 (0-10%): Tanah kosong (empty land plot with surveying stakes & CAD grid lines on ground).
                - Stage 2 (25%): Galian tanah & pondasi (excavation, rebar footing, foundation slab).
                - Stage 3 (50%): Struktur kolom, balok & pelat lantai (AutoCAD cyan wireframe overlay blended with concrete/steel frame).
                - Stage 4 (75%): Dinding, struktur atap & instalasi MEP (walls, roof framing, architectural elevation).
                - Stage 5 (100%): Bangunan selesai sempurna (completed photorealistic building with landscaping and dramatic architectural lighting).
                In structuralSummary, provide AI-accelerated structural engineering specs (estimated footprint, foundation system, column grid spacing, structural material, and timeline).
            """.trimIndent()

            VisualStyle.REALISTIC -> """
                STYLE: Photorealistic Real-World Cinema (${dimension.label}).
                CRITICAL REQUIREMENT: Every visualPrompt must specify ultra-realistic real-world photography/cinema lighting, physically-based materials, natural atmosphere, real camera lens depth of field, and cohesive visual continuity across 4-5 scenes.
            """.trimIndent()

            VisualStyle.ANIME -> """
                STYLE: High-Budget Japanese Anime Animation (${dimension.label}).
                CRITICAL REQUIREMENT: Every visualPrompt must specify vibrant anime cel-shading, expressive lighting, Makoto Shinkai / Studio Ghibli style skies and environment detail, crisp linework, and consistent characters/setting across 4-5 scenes.
            """.trimIndent()

            VisualStyle.PAINTING -> """
                STYLE: Fine Art Expressive Painting (${dimension.label}).
                CRITICAL REQUIREMENT: Every visualPrompt must specify rich impasto oil & watercolor brushwork, visible textured canvas, chiaroscuro lighting, and painterly color harmony across 4-5 scenes.
            """.trimIndent()
        }

        val dimensionDirective = if (dimension == DimensionMode.MODE_3D) {
            "DIMENSION: 3D depth, volumetric lighting, perspective parallax, and dynamic 3D camera angles."
        } else {
            "DIMENSION: 2D layered illustration / orthographic CAD elevation / flat cel-animated camera pans."
        }

        val prompt = """
            You are an expert AI Film Director and Structural Architectural Visualizer.
            Create a cohesive video storyboard in JSON based on the user's request:
            USER PROMPT: "$userPrompt"
            $styleDirective
            $dimensionDirective

            Ensure all phaseLabel, title, structuralSummary, and narration fields are in clear, natural Indonesian.
            Ensure every visualPrompt is written in detailed English optimized for image generation, with NO text/watermarks inside the image.
        """.trimIndent()

        val response = withTimeout(60_000L) {
            directorModel.generateContent(prompt)
        }

        val jsonText = response.text ?: throw IllegalStateException("Model AI mengembalikan respons kosong.")
        val json = JSONObject(jsonText)
        val title = json.optString("title", "Proyek CineCAD AI").take(120)
        val structuralSummary = json.optString("structuralSummary", "").take(1500)
        val recommendedMusicId = json.optString("recommendedMusicId", style.defaultMusicId)
            .let { id -> if (MusicCatalog.tracks.any { it.id == id }) id else style.defaultMusicId }
        val transitionStr = json.optString("recommendedTransition", style.defaultTransition.name)
        val recommendedTransition = TransitionStyle.entries.firstOrNull { it.name == transitionStr }
            ?: style.defaultTransition

        val scenesArray = json.getJSONArray("scenes")
        val scenes = (0 until scenesArray.length()).map { idx ->
            val obj = scenesArray.getJSONObject(idx)
            VideoScene(
                sceneNumber = obj.optInt("sceneNumber", idx + 1),
                phaseLabel = obj.optString("phaseLabel", "Adegan ${idx + 1}"),
                visualPrompt = obj.optString("visualPrompt", userPrompt),
                narration = obj.optString("narration", ""),
                durationSec = obj.optDouble("durationSec", 3.5).coerceIn(1.5, 10.0),
                cameraMotion = obj.optString("cameraMotion", "ZOOM_IN"),
                cadProgressPercent = obj.optInt("cadProgressPercent", ((idx + 1) * 100) / scenesArray.length().coerceAtLeast(1))
                    .coerceIn(0, 100),
                localImagePath = ""
            )
        }

        if (scenes.isEmpty()) {
            throw IllegalStateException("Daftar adegan AI kosong.")
        }

        Result.success(
            PlannedStoryboard(
                title = title,
                structuralSummary = structuralSummary,
                recommendedMusicId = recommendedMusicId,
                recommendedTransition = recommendedTransition,
                scenes = scenes
            )
        )
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Storyboard planning timed out", e)
        Result.failure(Exception("Perencanaan adegan AI melewati batas waktu 60 detik. Silakan coba lagi."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Storyboard planning failed", e)
        Result.failure(Exception(e.localizedMessage ?: "Gagal menyusun storyboard AI."))
    }

    suspend fun generateSceneKeyframe(
        projectId: String,
        scene: VideoScene,
        style: VisualStyle,
        dimension: DimensionMode
    ): Result<String> = try {
        val stylePrefix = when (style) {
            VisualStyle.AUTOCAD_CONSTRUCTION ->
                if (dimension == DimensionMode.MODE_3D)
                    "3D architectural CAD blueprint and photorealistic construction visualization, cyan engineering wireframe gridlines integrated into site, ${scene.cadProgressPercent}% construction completion,"
                else
                    "2D architectural AutoCAD technical blueprint and elevation illustration, crisp cyan drafting gridlines on dark slate and site terrain, ${scene.cadProgressPercent}% construction stage,"
            VisualStyle.REALISTIC ->
                if (dimension == DimensionMode.MODE_3D)
                    "Photorealistic 3D cinematic still frame, real-world natural lighting, volumetric depth, ultra-detailed textures, 35mm lens,"
                else
                    "Photorealistic editorial 2D wide-angle still photography, true-to-life lighting and materials,"
            VisualStyle.ANIME ->
                if (dimension == DimensionMode.MODE_3D)
                    "High-budget 3D hybrid anime film frame, luminous atmospheric skies, crisp cel-shaded characters and architecture, dramatic perspective,"
                else
                    "Hand-drawn 2D Japanese anime key visual frame, vibrant cel shading, clean ink lines, luminous colors,"
            VisualStyle.PAINTING ->
                if (dimension == DimensionMode.MODE_3D)
                    "Rich volumetric oil painting illustration with sculptural 3D depth, visible impasto brushstrokes, warm dramatic chiaroscuro,"
                else
                    "Expressive 2D oil and watercolor painting on textured canvas, bold artistic brushstrokes, harmonious palette,"
        }

        val fullPrompt = "$stylePrefix ${scene.visualPrompt}. No text overlays, no watermarks, 16:9 widescreen composition."

        val response = withTimeout(60_000L) {
            imageModel.generateContent(fullPrompt)
        }

        val bitmap: Bitmap? = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()?.image

        if (bitmap == null) {
            Result.failure(Exception("Model gambar AI tidak mengembalikan frame untuk adegan ${scene.sceneNumber}."))
        } else {
            val savedPath = saveKeyframeBitmap(projectId, scene.sceneNumber, bitmap)
            Result.success(savedPath)
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Keyframe generation timed out for scene ${scene.sceneNumber}", e)
        Result.failure(Exception("Generasi gambar adegan ${scene.sceneNumber} timeout (>60 detik)."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Keyframe generation failed for scene ${scene.sceneNumber}", e)
        Result.failure(Exception(e.localizedMessage ?: "Gagal menghasilkan gambar AI adegan ${scene.sceneNumber}."))
    }

    private suspend fun saveKeyframeBitmap(
        projectId: String,
        sceneNumber: Int,
        bitmap: Bitmap
    ): String = withContext(Dispatchers.IO) {
        val dir = File(appContext.filesDir, "keyframes/$projectId")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "scene_${sceneNumber}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        file.absolutePath
    }

    fun autoOptimizeTimeline(project: VideoProject, targetTotalSec: Double): VideoProject {
        val scenes = project.scenes
        if (scenes.isEmpty()) return project

        val track = if (project.autoMusicEnabled) {
            MusicCatalog.findById(project.styleEnum().defaultMusicId)
        } else {
            MusicCatalog.findById(project.musicTrackId)
        }

        // Beat-quantized duration weighting: climax / final scene gets slightly longer hold
        val beatSec = 60.0 / track.bpm.toDouble()
        val rawWeights = scenes.mapIndexed { idx, _ ->
            when {
                idx == 0 -> 0.9
                idx == scenes.lastIndex -> 1.35
                else -> 1.0
            }
        }
        val weightSum = rawWeights.sum().coerceAtLeast(1.0)
        val updatedScenes = scenes.mapIndexed { idx, scene ->
            val rawSec = targetTotalSec * (rawWeights[idx] / weightSum)
            // Snap gently to musical bar/beat multiple (2-beat step)
            val twoBeat = beatSec * 2.0
            val snapped = ((rawSec / twoBeat).let { kotlin.math.round(it) } * twoBeat)
                .coerceIn(1.5, 12.0)
            val rounded = kotlin.math.round(snapped * 10.0) / 10.0
            scene.copy(durationSec = rounded)
        }
        val actualTotal = kotlin.math.round(updatedScenes.sumOf { it.durationSec } * 10.0) / 10.0
        return project.copy(
            scenes = updatedScenes,
            totalDurationSec = actualTotal.coerceIn(3.0, 120.0),
            musicTrackId = track.id,
            transitionStyle = if (project.styleEnum() == VisualStyle.AUTOCAD_CONSTRUCTION) {
                TransitionStyle.CAD_BLUEPRINT_WIPE.name
            } else {
                project.transitionStyle
            }
        )
    }
}
