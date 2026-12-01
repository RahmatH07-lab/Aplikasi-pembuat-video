package com.example.ui

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.DimensionMode
import com.example.data.model.MusicCatalog
import com.example.data.model.RenderEngine
import com.example.data.model.RenderStatus
import com.example.data.model.TransitionStyle
import com.example.data.model.VideoProject
import com.example.data.model.VisualStyle
import com.example.data.remote.ThirdPartyRenderRepository
import com.example.data.remote.ThirdPartyRenderResult
import com.example.data.repository.AiVideoDirectorRepository
import com.example.data.repository.VideoProjectRepository
import com.example.media.Mp4VideoExportEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "StudioViewModel"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Working(
        val progress: Float,
        val stepLabel: String,
        val completedFrames: Int = 0,
        val totalFrames: Int = 0
    ) : GenerationUiState
    data class Success(val message: String) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progress: Float, val message: String) : ExportUiState
    data class Ready(val mp4Path: String, val message: String) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

class StudioViewModel(
    private val projectRepository: VideoProjectRepository,
    private val aiDirector: AiVideoDirectorRepository,
    private val thirdPartyRender: ThirdPartyRenderRepository,
    private val mp4Exporter: Mp4VideoExportEngine,
    private val currentUserId: String
) : ViewModel() {

    val projectsState: StateFlow<UiState<List<VideoProject>>> = projectRepository
        .observeProjects(currentUserId)
        .map<List<VideoProject>, UiState<List<VideoProject>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud projects", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat proyek cloud."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _activeProject = MutableStateFlow<VideoProject?>(null)
    val activeProject: StateFlow<VideoProject?> = _activeProject.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun isThirdPartyKeyConfigured(): Boolean = thirdPartyRender.isApiKeyConfigured()

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun clearGenerationStatus() {
        _generationState.value = GenerationUiState.Idle
    }

    fun selectProject(project: VideoProject) {
        _activeProject.value = project
        _exportState.value = if (!project.localVideoPath.isNullOrBlank()) {
            ExportUiState.Ready(project.localVideoPath, "MP4 tersedia")
        } else {
            ExportUiState.Idle
        }
    }

    fun generateVideoFromPrompt(
        prompt: String,
        dimension: DimensionMode,
        style: VisualStyle,
        renderEngine: RenderEngine,
        autoDuration: Boolean,
        autoMusic: Boolean,
        targetDurationSec: Double,
        onNavigateToEditor: () -> Unit
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.length < 3) {
            _generationState.value = GenerationUiState.Error("Masukkan deskripsi video minimal 3 karakter.")
            return
        }

        viewModelScope.launch {
            _generationState.value = GenerationUiState.Working(
                progress = 0.08f,
                stepLabel = "AI sedang merancang skenario & struktur ${style.title}..."
            )

            // Step 1: Plan storyboard + AutoCAD structural stages using Gemini 3.8 Flash
            val planResult = aiDirector.planStoryboard(cleanPrompt, style, dimension)
            val plan = planResult.getOrElse { err ->
                _generationState.value = GenerationUiState.Error(
                    err.localizedMessage ?: "Gagal menyusun skenario AI."
                )
                return@launch
            }

            val projectId = "proj_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            var project = VideoProject(
                id = projectId,
                userId = currentUserId,
                title = plan.title,
                prompt = cleanPrompt,
                dimensionMode = dimension.name,
                visualStyle = style.name,
                renderEngine = renderEngine.name,
                renderStatus = RenderStatus.RENDERING.name,
                totalDurationSec = plan.scenes.sumOf { it.durationSec }.coerceIn(3.0, 120.0),
                autoDurationEnabled = autoDuration,
                autoMusicEnabled = autoMusic,
                musicTrackId = if (autoMusic) plan.recommendedMusicId else style.defaultMusicId,
                musicVolume = 0.75,
                transitionStyle = plan.recommendedTransition.name,
                cadOverlayEnabled = style == VisualStyle.AUTOCAD_CONSTRUCTION,
                structuralSummary = plan.structuralSummary,
                scenes = plan.scenes
            )

            if (autoDuration) {
                project = aiDirector.autoOptimizeTimeline(project, targetDurationSec)
            }
            _activeProject.value = project

            // Persist initial project to Firestore
            projectRepository.createProject(project, fixedId = projectId).onFailure { err ->
                Log.w(TAG, "Initial Firestore create warning: ${err.message}")
            }

            // Step 2: Generate keyframe images via Gemini Nano Banana 2.1
            val totalScenes = project.scenes.size
            val updatedScenes = project.scenes.toMutableList()
            for (i in updatedScenes.indices) {
                val scene = updatedScenes[i]
                _generationState.value = GenerationUiState.Working(
                    progress = 0.15f + 0.55f * (i.toFloat() / totalScenes.coerceAtLeast(1)),
                    stepLabel = "Merender frame AI ${i + 1}/$totalScenes: ${scene.phaseLabel}...",
                    completedFrames = i,
                    totalFrames = totalScenes
                )

                val frameResult = aiDirector.generateSceneKeyframe(projectId, scene, style, dimension)
                val framePath = frameResult.getOrElse { err ->
                    val failedProject = project.copy(renderStatus = RenderStatus.FAILED.name)
                    _activeProject.value = failedProject
                    projectRepository.updateProject(failedProject)
                    _generationState.value = GenerationUiState.Error(
                        err.localizedMessage ?: "Gagal merender gambar adegan ${i + 1}."
                    )
                    return@launch
                }
                updatedScenes[i] = scene.copy(localImagePath = framePath)
                project = project.copy(scenes = updatedScenes.toList())
                _activeProject.value = project
            }

            // Step 3: Optional Third-Party Cloud Rendering API dispatch
            var cloudUrl: String? = null
            var thirdPartyJobId: String? = null
            var noticeSuffix = ""

            if (renderEngine == RenderEngine.THIRD_PARTY_CLOUD_API) {
                _generationState.value = GenerationUiState.Working(
                    progress = 0.74f,
                    stepLabel = "Menghubungkan Cloud API rendering pihak ketiga...",
                    completedFrames = totalScenes,
                    totalFrames = totalScenes
                )
                val enhancedPrompt = "${style.title} (${dimension.badge}): $cleanPrompt"
                when (val cloudRes = thirdPartyRender.renderCloudVideo(enhancedPrompt) { statusMsg ->
                    _generationState.value = GenerationUiState.Working(
                        progress = 0.78f,
                        stepLabel = statusMsg,
                        completedFrames = totalScenes,
                        totalFrames = totalScenes
                    )
                }) {
                    is ThirdPartyRenderResult.Success -> {
                        cloudUrl = cloudRes.cloudVideoUrl
                        thirdPartyJobId = cloudRes.jobId
                    }
                    is ThirdPartyRenderResult.KeyNotConfigured -> {
                        noticeSuffix = " (API Pihak Ketiga belum diisi di Secrets; MP4 lokal tetap dibuat)"
                    }
                    is ThirdPartyRenderResult.Error -> {
                        noticeSuffix = " (Cloud API: ${cloudRes.message}; MP4 lokal tetap dibuat)"
                    }
                }
            }

            // Step 4: Synthesize real playable MP4 with MediaCodec + MusicSynthEngine
            _generationState.value = GenerationUiState.Working(
                progress = 0.82f,
                stepLabel = "Menggabungkan animasi ${dimension.badge} & musik latar menjadi MP4...",
                completedFrames = totalScenes,
                totalFrames = totalScenes
            )

            val mp4Res = mp4Exporter.exportProjectToMp4(project) { pct, msg ->
                _generationState.value = GenerationUiState.Working(
                    progress = 0.82f + 0.16f * pct,
                    stepLabel = msg,
                    completedFrames = totalScenes,
                    totalFrames = totalScenes
                )
            }

            val localMp4Path = mp4Res.getOrNull()
            val finalProject = project.copy(
                renderStatus = RenderStatus.COMPLETED.name,
                cloudVideoUrl = cloudUrl,
                thirdPartyJobId = thirdPartyJobId,
                localVideoPath = localMp4Path
            )
            _activeProject.value = finalProject
            if (localMp4Path != null) {
                _exportState.value = ExportUiState.Ready(localMp4Path, "Video MP4 siap diputar & dibagikan")
            }

            projectRepository.updateProject(finalProject).onFailure { err ->
                _snackbarMessage.value = "Sinkronisasi cloud gagal: ${err.localizedMessage}"
            }

            _generationState.value = GenerationUiState.Success(
                "Video \"${finalProject.title}\" selesai dirender!$noticeSuffix"
            )
            onNavigateToEditor()
        }
    }

    fun autoOptimizeActiveProject(targetTotalSec: Double) {
        val current = _activeProject.value ?: return
        val optimized = aiDirector.autoOptimizeTimeline(
            current.copy(autoDurationEnabled = true),
            targetTotalSec
        )
        _activeProject.value = optimized
        persistActiveProject(optimized, "Durasi (${optimized.totalDurationSec}d) & musik disesuaikan otomatis!")
    }

    fun updateSceneDuration(sceneIndex: Int, durationSec: Double) {
        val current = _activeProject.value ?: return
        if (sceneIndex !in current.scenes.indices) return
        val updatedScenes = current.scenes.toMutableList()
        val clamped = kotlin.math.round(durationSec.coerceIn(1.5, 12.0) * 10.0) / 10.0
        updatedScenes[sceneIndex] = updatedScenes[sceneIndex].copy(durationSec = clamped)
        val total = kotlin.math.round(updatedScenes.sumOf { it.durationSec } * 10.0) / 10.0
        val updated = current.copy(
            scenes = updatedScenes,
            totalDurationSec = total.coerceIn(3.0, 120.0),
            autoDurationEnabled = false
        )
        _activeProject.value = updated
        persistActiveProject(updated)
    }

    fun updateMusicSettings(trackId: String, volume: Float, autoMusic: Boolean) {
        val current = _activeProject.value ?: return
        val resolvedTrack = if (autoMusic) current.styleEnum().defaultMusicId else trackId
        val updated = current.copy(
            musicTrackId = resolvedTrack,
            musicVolume = volume.toDouble().coerceIn(0.0, 1.0),
            autoMusicEnabled = autoMusic
        )
        _activeProject.value = updated
        persistActiveProject(updated)
    }

    fun updateVisualControls(
        transitionStyle: TransitionStyle,
        cadOverlayEnabled: Boolean,
        dimensionMode: DimensionMode
    ) {
        val current = _activeProject.value ?: return
        val updated = current.copy(
            transitionStyle = transitionStyle.name,
            cadOverlayEnabled = cadOverlayEnabled,
            dimensionMode = dimensionMode.name
        )
        _activeProject.value = updated
        persistActiveProject(updated)
    }

    fun regenerateSceneFrame(sceneIndex: Int) {
        val current = _activeProject.value ?: return
        if (sceneIndex !in current.scenes.indices) return
        val scene = current.scenes[sceneIndex]

        viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(0.3f, "Merender ulang adegan ${scene.sceneNumber} dengan AI...")
            val result = aiDirector.generateSceneKeyframe(
                projectId = current.id.ifBlank { "draft" },
                scene = scene,
                style = current.styleEnum(),
                dimension = current.dimensionEnum()
            )
            result.onSuccess { path ->
                val list = current.scenes.toMutableList()
                list[sceneIndex] = scene.copy(localImagePath = path)
                val updated = current.copy(scenes = list)
                _activeProject.value = updated
                _exportState.value = ExportUiState.Idle
                persistActiveProject(updated, "Frame adegan ${scene.sceneNumber} diperbarui.")
            }.onFailure { err ->
                _exportState.value = ExportUiState.Error(err.localizedMessage ?: "Gagal merender ulang frame.")
            }
        }
    }

    fun exportCurrentProjectToMp4() {
        val current = _activeProject.value ?: return
        viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(0.05f, "Memulai ekspor MP4...")
            val result = mp4Exporter.exportProjectToMp4(current) { pct, msg ->
                _exportState.value = ExportUiState.Exporting(pct, msg)
            }
            result.onSuccess { mp4Path ->
                val updated = current.copy(
                    localVideoPath = mp4Path,
                    renderStatus = RenderStatus.COMPLETED.name
                )
                _activeProject.value = updated
                _exportState.value = ExportUiState.Ready(mp4Path, "Render MP4 & musik selesai!")
                persistActiveProject(updated, "Hasil render & pengaturan tersimpan ke Cloud.")
            }.onFailure { err ->
                _exportState.value = ExportUiState.Error(err.localizedMessage ?: "Ekspor MP4 gagal.")
            }
        }
    }

    fun saveToGallery() {
        val path = _activeProject.value?.localVideoPath
        val title = _activeProject.value?.title ?: "CineCAD_Video"
        if (path.isNullOrBlank()) {
            _snackbarMessage.value = "Render MP4 terlebih dahulu sebelum menyimpan ke galeri."
            return
        }
        viewModelScope.launch {
            mp4Exporter.saveToMoviesGallery(path, title)
                .onSuccess {
                    _snackbarMessage.value = "Video MP4 disimpan ke Galeri (Movies/CineCAD)!"
                }
                .onFailure { err ->
                    _snackbarMessage.value = "Gagal menyimpan ke galeri: ${err.localizedMessage}"
                }
        }
    }

    fun buildShareIntent(): Intent? {
        val path = _activeProject.value?.localVideoPath ?: return null
        return mp4Exporter.buildShareIntent(path)
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.deleteProject(projectId)
                .onSuccess {
                    if (_activeProject.value?.id == projectId) {
                        _activeProject.value = null
                    }
                    _snackbarMessage.value = "Proyek dihapus dari Cloud."
                }
                .onFailure { err ->
                    _snackbarMessage.value = "Gagal menghapus: ${err.localizedMessage}"
                }
        }
    }

    private fun persistActiveProject(project: VideoProject, toastMessage: String? = null) {
        if (project.id.isBlank()) return
        viewModelScope.launch {
            projectRepository.updateProject(project)
                .onSuccess {
                    if (toastMessage != null) _snackbarMessage.value = toastMessage
                }
                .onFailure { err ->
                    _snackbarMessage.value = "Gagal menyimpan ke Cloud: ${err.localizedMessage}"
                }
        }
    }

    companion object {
        fun provideFactory(
            projectRepository: VideoProjectRepository,
            aiDirector: AiVideoDirectorRepository,
            thirdPartyRender: ThirdPartyRenderRepository,
            mp4Exporter: Mp4VideoExportEngine,
            currentUserId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                StudioViewModel(
                    projectRepository = projectRepository,
                    aiDirector = aiDirector,
                    thirdPartyRender = thirdPartyRender,
                    mp4Exporter = mp4Exporter,
                    currentUserId = currentUserId
                )
            }
        }
    }
}
