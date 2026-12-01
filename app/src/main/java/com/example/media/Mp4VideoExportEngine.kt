package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.model.DimensionMode
import com.example.data.model.MusicCatalog
import com.example.data.model.TransitionStyle
import com.example.data.model.VideoProject
import com.example.data.model.VideoScene
import com.example.data.model.VisualStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.math.min

private const val TAG = "Mp4VideoExportEngine"
private const val VIDEO_WIDTH = 960
private const val VIDEO_HEIGHT = 540
private const val FPS = 24
private const val BIT_RATE = 2_400_000
private const val I_FRAME_INTERVAL = 1

class Mp4VideoExportEngine(private val context: Context) {

    suspend fun exportProjectToMp4(
        project: VideoProject,
        onProgress: (Float, String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val outDir = File(context.filesDir, "videos").apply { if (!exists()) mkdirs() }
        val fileName = "cinecad_${project.id.ifBlank { System.currentTimeMillis().toString() }}.mp4"
        val outputFile = File(outDir, fileName)
        if (outputFile.exists()) outputFile.delete()

        val scenes = project.scenes
        if (scenes.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Tidak ada adegan untuk dirender."))
        }

        val bitmaps = scenes.map { scene ->
            loadScaledBitmap(scene.localImagePath) ?: createPlaceholderSceneBitmap(scene, project.styleEnum())
        }

        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            onProgress(0.05f, "Menyiapkan encoder H.264 & audio AAC...")
            val videoFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                VIDEO_WIDTH,
                VIDEO_HEIGHT
            ).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, I_FRAME_INTERVAL)
            }

            videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val track = MusicCatalog.findById(project.musicTrackId)
            val totalDurationSec = scenes.sumOf { it.durationSec }.coerceAtLeast(3.0)
            val pcmSamples = MusicSynthEngine().generatePcmSamples(
                track = track,
                durationSec = totalDurationSec,
                volume = project.musicVolume.toFloat()
            )

            val audioFormat = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                MusicSynthEngine.SAMPLE_RATE,
                1
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }

            audioEncoder = try {
                MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                    configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }
            } catch (e: Exception) {
                Log.w(TAG, "AAC encoder unavailable, exporting video track only", e)
                null
            }

            var videoTrackIndex = -1
            var audioTrackIndex = -1
            val videoBufferInfo = MediaCodec.BufferInfo()
            val audioBufferInfo = MediaCodec.BufferInfo()

            val totalFrames = (totalDurationSec * FPS).toInt().coerceAtLeast(FPS)
            var frameIndex = 0

            val sceneStartFrames = mutableListOf<Int>()
            var accumFrame = 0
            scenes.forEach { scene ->
                sceneStartFrames.add(accumFrame)
                accumFrame += (scene.durationSec * FPS).toInt().coerceAtLeast(FPS)
            }

            // Audio feeding cursor
            var pcmCursor = 0
            var audioEosSent = false
            var audioEosDone = audioEncoder == null
            var videoEosDone = false

            fun drainVideo(endOfStream: Boolean) {
                if (endOfStream) {
                    videoEncoder.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = videoEncoder.dequeueOutputBuffer(videoBufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (videoTrackIndex == -1) {
                                videoTrackIndex = muxer.addTrack(videoEncoder.outputFormat)
                                if (videoTrackIndex != -1 && (audioEncoder == null || audioTrackIndex != -1) && !muxerStarted) {
                                    muxer.start()
                                    muxerStarted = true
                                }
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = videoEncoder.getOutputBuffer(outIdx)
                            if (encoded != null && videoBufferInfo.size > 0 &&
                                (videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                                muxerStarted
                            ) {
                                encoded.position(videoBufferInfo.offset)
                                encoded.limit(videoBufferInfo.offset + videoBufferInfo.size)
                                muxer.writeSampleData(videoTrackIndex, encoded, videoBufferInfo)
                            }
                            videoEncoder.releaseOutputBuffer(outIdx, false)
                            if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                videoEosDone = true
                                break
                            }
                        }
                    }
                }
            }

            fun pumpAudio(endOfStream: Boolean) {
                val aEnc = audioEncoder ?: return
                if (!audioEosSent) {
                    val inIdx = aEnc.dequeueInputBuffer(0L)
                    if (inIdx >= 0) {
                        val buf = aEnc.getInputBuffer(inIdx)
                        if (pcmCursor >= pcmSamples.size || endOfStream) {
                            aEnc.queueInputBuffer(
                                inIdx,
                                0,
                                0,
                                (pcmCursor * 1_000_000L) / MusicSynthEngine.SAMPLE_RATE,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            audioEosSent = true
                        } else if (buf != null) {
                            buf.clear()
                            val maxShorts = buf.remaining() / 2
                            val count = min(maxShorts, pcmSamples.size - pcmCursor)
                            val ptsUs = (pcmCursor * 1_000_000L) / MusicSynthEngine.SAMPLE_RATE
                            for (s in 0 until count) {
                                val sample = pcmSamples[pcmCursor + s]
                                buf.put((sample.toInt() and 0xFF).toByte())
                                buf.put(((sample.toInt() shr 8) and 0xFF).toByte())
                            }
                            pcmCursor += count
                            aEnc.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                        }
                    }
                }

                while (true) {
                    val outIdx = aEnc.dequeueOutputBuffer(audioBufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream || audioEosDone) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (audioTrackIndex == -1) {
                                audioTrackIndex = muxer.addTrack(aEnc.outputFormat)
                                if (videoTrackIndex != -1 && audioTrackIndex != -1 && !muxerStarted) {
                                    muxer.start()
                                    muxerStarted = true
                                }
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = aEnc.getOutputBuffer(outIdx)
                            if (encoded != null && audioBufferInfo.size > 0 &&
                                (audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                                muxerStarted
                            ) {
                                encoded.position(audioBufferInfo.offset)
                                encoded.limit(audioBufferInfo.offset + audioBufferInfo.size)
                                muxer.writeSampleData(audioTrackIndex, encoded, audioBufferInfo)
                            }
                            aEnc.releaseOutputBuffer(outIdx, false)
                            if ((audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                audioEosDone = true
                                break
                            }
                        }
                    }
                }
            }

            // Render frames into Surface
            while (frameIndex < totalFrames) {
                var activeIdx = 0
                for (i in sceneStartFrames.indices) {
                    if (frameIndex >= sceneStartFrames[i]) activeIdx = i
                }
                val startF = sceneStartFrames[activeIdx]
                val endF = if (activeIdx < sceneStartFrames.lastIndex) sceneStartFrames[activeIdx + 1] else totalFrames
                val sceneLen = (endF - startF).coerceAtLeast(1)
                val localProgress = ((frameIndex - startF).toFloat() / sceneLen.toFloat()).coerceIn(0f, 1f)

                val nextBmp = if (activeIdx < bitmaps.lastIndex) bitmaps[activeIdx + 1] else null

                val canvas = inputSurface.lockCanvas(null)
                try {
                    drawAnimatedFrame(
                        canvas = canvas,
                        width = VIDEO_WIDTH,
                        height = VIDEO_HEIGHT,
                        currentBmp = bitmaps[activeIdx],
                        nextBmp = nextBmp,
                        scene = scenes[activeIdx],
                        localProgress = localProgress,
                        dimensionMode = project.dimensionEnum(),
                        style = project.styleEnum(),
                        transition = project.transitionEnum(),
                        cadOverlay = project.cadOverlayEnabled
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainVideo(endOfStream = false)
                pumpAudio(endOfStream = false)

                frameIndex++
                if (frameIndex % 12 == 0 || frameIndex == totalFrames) {
                    val pct = 0.1f + 0.85f * (frameIndex.toFloat() / totalFrames.toFloat())
                    onProgress(pct, "Menyintesis frame MP4 ($frameIndex / $totalFrames)...")
                }
            }

            drainVideo(endOfStream = true)
            while (!audioEosDone) {
                pumpAudio(endOfStream = true)
            }

            onProgress(1f, "Video MP4 selesai dirender!")
            Result.success(outputFile.absolutePath)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "MP4 export failed", e)
            Result.failure(Exception("Gagal mengekspor MP4: ${e.localizedMessage}"))
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
            try { videoEncoder?.stop(); videoEncoder?.release() } catch (_: Exception) {}
            try { audioEncoder?.stop(); audioEncoder?.release() } catch (_: Exception) {}
            try { if (muxerStarted) muxer?.stop(); muxer?.release() } catch (_: Exception) {}
        }
    }

    private fun loadScaledBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val raw = BitmapFactory.decodeFile(path) ?: return null
            Bitmap.createScaledBitmap(raw, VIDEO_WIDTH, VIDEO_HEIGHT, true).also {
                if (it !== raw) raw.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun createPlaceholderSceneBitmap(scene: VideoScene, style: VisualStyle): Bitmap {
        val bmp = Bitmap.createBitmap(VIDEO_WIDTH, VIDEO_HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(),
                Color.parseColor("#0A1628"),
                Color.parseColor("#162E4D"),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(), bgPaint)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#22D3EE")
            textSize = 32f
        }
        c.drawText("${style.title} • ${scene.phaseLabel}", 48f, VIDEO_HEIGHT / 2f, labelPaint)
        return bmp
    }

    private fun drawAnimatedFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        currentBmp: Bitmap,
        nextBmp: Bitmap?,
        scene: VideoScene,
        localProgress: Float,
        dimensionMode: DimensionMode,
        style: VisualStyle,
        transition: TransitionStyle,
        cadOverlay: Boolean
    ) {
        canvas.drawColor(Color.parseColor("#080D1A"))

        val is3D = dimensionMode == DimensionMode.MODE_3D
        val motionScale = when (scene.cameraMotion) {
            "ZOOM_IN" -> 1.0f + (if (is3D) 0.16f else 0.08f) * localProgress
            "ZOOM_OUT" -> (if (is3D) 1.16f else 1.08f) - (if (is3D) 0.16f else 0.08f) * localProgress
            else -> if (is3D) 1.10f else 1.04f
        }
        val panX = when (scene.cameraMotion) {
            "PAN_LEFT" -> (0.5f - localProgress) * width * 0.08f
            "PAN_RIGHT" -> (localProgress - 0.5f) * width * 0.08f
            "ORBIT_3D" -> kotlin.math.sin(localProgress * Math.PI) .toFloat() * width * 0.05f
            else -> 0f
        }

        val matrix = Matrix().apply {
            val sx = (width.toFloat() / currentBmp.width) * motionScale
            val sy = (height.toFloat() / currentBmp.height) * motionScale
            postScale(sx, sy)
            val dx = (width - currentBmp.width * sx) / 2f + panX
            val dy = (height - currentBmp.height * sy) / 2f
            postTranslate(dx, dy)
        }

        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(currentBmp, matrix, bmpPaint)

        // Transition into next scene in final 20% of scene duration
        if (nextBmp != null && localProgress > 0.80f) {
            val t = ((localProgress - 0.80f) / 0.20f).coerceIn(0f, 1f)
            when (transition) {
                TransitionStyle.CAD_BLUEPRINT_WIPE -> {
                    val splitX = width * t
                    canvas.save()
                    canvas.clipRect(0f, 0f, splitX, height.toFloat())
                    canvas.drawBitmap(nextBmp, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), bmpPaint)
                    canvas.restore()
                    val scanPaint = Paint().apply {
                        color = Color.parseColor("#22D3EE")
                        strokeWidth = 4f
                    }
                    canvas.drawLine(splitX, 0f, splitX, height.toFloat(), scanPaint)
                }
                TransitionStyle.SLIDE -> {
                    val offsetX = width * (1f - t)
                    canvas.save()
                    canvas.translate(offsetX, 0f)
                    canvas.drawBitmap(nextBmp, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), bmpPaint)
                    canvas.restore()
                }
                else -> {
                    bmpPaint.alpha = (t * 255).toInt()
                    canvas.drawBitmap(nextBmp, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), bmpPaint)
                    bmpPaint.alpha = 255
                }
            }
        }

        // AutoCAD Blueprint Grid & Progress HUD overlay
        if (cadOverlay || style == VisualStyle.AUTOCAD_CONSTRUCTION) {
            val gridPaint = Paint().apply {
                color = Color.argb(42, 34, 211, 238)
                strokeWidth = 1.2f
            }
            val step = 60f
            var x = 0f
            while (x < width) {
                canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
                x += step
            }
            var y = 0f
            while (y < height) {
                canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
                y += step
            }

            // CAD telemetry badge top-left
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(185, 8, 13, 26)
            }
            canvas.drawRoundRect(RectF(24f, 20f, 430f, 68f), 12f, 12f, pillPaint)
            val hudTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#22D3EE")
                textSize = 20f
                isFakeBoldText = true
            }
            canvas.drawText(
                "CAD ${dimensionMode.badge} • ${scene.cadProgressPercent}% • ${scene.phaseLabel.take(26)}",
                38f,
                51f,
                hudTextPaint
            )
        }

        // Bottom cinema subtitle bar
        if (scene.narration.isNotBlank()) {
            val barPaint = Paint().apply {
                shader = LinearGradient(
                    0f, height - 110f, 0f, height.toFloat(),
                    Color.TRANSPARENT, Color.argb(215, 8, 13, 26),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, height - 110f, width.toFloat(), height.toFloat(), barPaint)
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 22f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(scene.narration.take(78), width / 2f, height - 32f, subPaint)
        }
    }

    suspend fun saveToMoviesGallery(localMp4Path: String, title: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            try {
                val srcFile = File(localMp4Path)
                if (!srcFile.exists()) {
                    return@withContext Result.failure(IllegalStateException("File MP4 belum tersedia."))
                }
                val cleanTitle = title.replace(Regex("[^a-zA-Z0-9_\\- ]"), "").trim().ifBlank { "CineCAD_Video" }
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, "${cleanTitle}_${System.currentTimeMillis()}.mp4")
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/CineCAD")
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Gagal membuat entri MediaStore."))

                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(srcFile).use { input ->
                        input.copyTo(out)
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                Result.success(uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Save to Movies failed", e)
                Result.failure(e)
            }
        }

    fun buildShareIntent(localMp4Path: String): Intent? {
        val file = File(localMp4Path)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
