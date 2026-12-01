package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.DimensionMode
import com.example.data.model.MusicCatalog
import com.example.data.model.RenderEngine
import com.example.data.model.RenderStatus
import com.example.data.model.TransitionStyle
import com.example.data.model.VideoProject
import com.example.data.model.VideoScene
import com.example.data.model.VisualStyle
import com.example.data.repository.AiVideoDirectorRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches CineCAD AI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("CineCAD AI", appName)
    }

    @Test
    fun `toCreateMap excludes DocumentId id and nulls`() {
        val project = VideoProject(
            id = "proj_local_id",
            userId = "user_1",
            title = "Rumah Modern AutoCAD",
            prompt = "Pembangunan rumah 2 lantai dari tanah kosong",
            dimensionMode = DimensionMode.MODE_3D.name,
            visualStyle = VisualStyle.AUTOCAD_CONSTRUCTION.name,
            renderEngine = RenderEngine.GEMINI_LOCAL_MP4.name,
            renderStatus = RenderStatus.COMPLETED.name,
            totalDurationSec = 18.0,
            structuralSummary = null,
            scenes = listOf(VideoScene(sceneNumber = 1, phaseLabel = "Tanah Kosong"))
        )
        val map = project.toCreateMap("user_1")
        assertFalse(map.containsKey("id"))
        assertFalse(map.containsKey("structuralSummary"))
        assertEquals("user_1", map["userId"])
        assertEquals("AUTOCAD_CONSTRUCTION", map["visualStyle"])
    }

    @Test
    fun `autoOptimizeTimeline rebalances scenes and selects matching track`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val director = AiVideoDirectorRepository(context)
        val project = VideoProject(
            id = "p1",
            userId = "u1",
            title = "Vila Bali",
            prompt = "Vila realistis di tepi tebing",
            visualStyle = VisualStyle.REALISTIC.name,
            autoMusicEnabled = true,
            scenes = listOf(
                VideoScene(sceneNumber = 1, durationSec = 5.0),
                VideoScene(sceneNumber = 2, durationSec = 5.0),
                VideoScene(sceneNumber = 3, durationSec = 5.0),
                VideoScene(sceneNumber = 4, durationSec = 5.0)
            )
        )
        val optimized = director.autoOptimizeTimeline(project, targetTotalSec = 16.0)
        assertEquals(VisualStyle.REALISTIC.defaultMusicId, optimized.musicTrackId)
        assertTrue(optimized.totalDurationSec in 12.0..20.0)
        assertEquals(4, optimized.scenes.size)
        assertTrue(MusicCatalog.tracks.any { it.id == optimized.musicTrackId })
    }
}
