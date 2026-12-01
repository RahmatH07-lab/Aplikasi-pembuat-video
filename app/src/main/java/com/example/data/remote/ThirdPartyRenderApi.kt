package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

private const val TAG = "ThirdPartyRenderApi"
private const val REPLICATE_BASE_URL = "https://api.replicate.com/v1/"
private const val PLACEHOLDER_KEY = "MY_VIDEO_RENDER_API_KEY"

// Public Replicate video generation model version placeholder (e.g., MiniMax / Luma / Wan video-01)
private const val DEFAULT_VIDEO_MODEL_VERSION =
    "minimax/video-01"

@JsonClass(generateAdapter = true)
data class PredictionRequest(
    val version: String,
    val input: PredictionInput
)

@JsonClass(generateAdapter = true)
data class PredictionInput(
    val prompt: String,
    @Json(name = "prompt_optimizer") val promptOptimizer: Boolean = true
)

@JsonClass(generateAdapter = true)
data class PredictionResponse(
    val id: String = "",
    val status: String = "",
    val output: Any? = null,
    val error: String? = null
)

interface ReplicateRenderService {
    @POST("predictions")
    suspend fun createPrediction(@Body request: PredictionRequest): Response<PredictionResponse>

    @GET("predictions/{id}")
    suspend fun getPrediction(@Path("id") predictionId: String): Response<PredictionResponse>
}

sealed interface ThirdPartyRenderResult {
    data class Success(val jobId: String, val cloudVideoUrl: String) : ThirdPartyRenderResult
    data class KeyNotConfigured(val message: String) : ThirdPartyRenderResult
    data class Error(val message: String) : ThirdPartyRenderResult
}

class ThirdPartyRenderRepository {
    fun isApiKeyConfigured(): Boolean {
        val key = BuildConfig.VIDEO_RENDER_API_KEY
        return key.isNotBlank() && key != PLACEHOLDER_KEY
    }

    private val service: ReplicateRenderService by lazy {
        val authInterceptor = Interceptor { chain ->
            val request = chain.request().newBuilder()
                .addHeader("Authorization", "Bearer ${BuildConfig.VIDEO_RENDER_API_KEY}")
                .addHeader("Content-Type", "application/json")
                .build()
            chain.proceed(request)
        }

        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }

        val okHttp = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        Retrofit.Builder()
            .baseUrl(REPLICATE_BASE_URL)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ReplicateRenderService::class.java)
    }

    suspend fun renderCloudVideo(
        enhancedPrompt: String,
        onProgressMessage: (String) -> Unit
    ): ThirdPartyRenderResult {
        if (!isApiKeyConfigured()) {
            return ThirdPartyRenderResult.KeyNotConfigured(
                "Kunci API rendering pihak ketiga (VIDEO_RENDER_API_KEY) belum diatur di panel Secrets AI Studio. " +
                    "Melanjutkan dengan mesin AI Keyframe + Local MP4 Studio."
            )
        }

        return try {
            onProgressMessage("Mengirim tugas render ke Cloud API pihak ketiga...")
            val createResp = service.createPrediction(
                PredictionRequest(
                    version = DEFAULT_VIDEO_MODEL_VERSION,
                    input = PredictionInput(prompt = enhancedPrompt, promptOptimizer = true)
                )
            )

            if (!createResp.isSuccessful || createResp.body() == null) {
                val errBody = createResp.errorBody()?.string().orEmpty()
                return ThirdPartyRenderResult.Error(
                    "Cloud Render API HTTP ${createResp.code()}: ${errBody.take(180)}"
                )
            }

            var job = createResp.body()!!
            val jobId = job.id
            var attempts = 0
            while (job.status in listOf("starting", "processing") && attempts < 24) {
                attempts++
                onProgressMessage("Merender di Cloud API (${job.status}, langkah $attempts/24)...")
                delay(3000L)
                val pollResp = service.getPrediction(jobId)
                if (pollResp.isSuccessful && pollResp.body() != null) {
                    job = pollResp.body()!!
                }
            }

            if (job.status == "succeeded") {
                val url = when (val out = job.output) {
                    is String -> out
                    is List<*> -> out.firstOrNull()?.toString().orEmpty()
                    else -> ""
                }
                if (url.isNotBlank()) {
                    ThirdPartyRenderResult.Success(jobId = jobId, cloudVideoUrl = url)
                } else {
                    ThirdPartyRenderResult.Error("Cloud API selesai namun URL video kosong.")
                }
            } else {
                ThirdPartyRenderResult.Error(
                    job.error ?: "Status render cloud: ${job.status}"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Third-party cloud render failed", e)
            ThirdPartyRenderResult.Error(e.localizedMessage ?: "Gagal menghubungi Cloud Render API.")
        }
    }
}
