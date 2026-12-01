package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.VideoProject
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VideoProjectRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Anda harus masuk dengan Google terlebih dahulu.")
    }

    fun observeProjects(userId: String): Flow<List<VideoProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID pengguna tidak cocok." }
        val path = "users/$uid/video_projects"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("video_projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VideoProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProject(project: VideoProject, fixedId: String? = null): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/video_projects"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("video_projects")
            val docRef = if (!fixedId.isNullOrBlank()) colRef.document(fixedId) else colRef.document()
            docPath = docRef.path
            val payload = project.toCreateMap(uid)
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(project: VideoProject): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/video_projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "ID proyek tidak boleh kosong saat pembaruan." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("video_projects")
                .document(project.id)
            docPath = docRef.path

            val rawUpdates = mutableMapOf<String, Any?>(
                "title" to project.title.trim().ifBlank { "Proyek Video AI" }.take(120),
                "prompt" to project.prompt.trim().take(1500),
                "dimensionMode" to project.dimensionEnum().name,
                "visualStyle" to project.styleEnum().name,
                "renderEngine" to project.engineEnum().name,
                "renderStatus" to project.statusEnum().name,
                "totalDurationSec" to project.totalDurationSec.coerceIn(3.0, 120.0),
                "autoDurationEnabled" to project.autoDurationEnabled,
                "autoMusicEnabled" to project.autoMusicEnabled,
                "musicTrackId" to project.musicTrackId.ifBlank { "arch_pulse" }.take(60),
                "musicVolume" to project.musicVolume.coerceIn(0.0, 1.0),
                "transitionStyle" to project.transitionEnum().name,
                "cadOverlayEnabled" to project.cadOverlayEnabled,
                "structuralSummary" to project.structuralSummary?.take(1500),
                "cloudVideoUrl" to project.cloudVideoUrl?.take(1000),
                "thirdPartyJobId" to project.thirdPartyJobId?.take(200),
                "localVideoPath" to project.localVideoPath?.take(500),
                "scenes" to project.scenes.take(12).map { it.toMap() },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val updates = rawUpdates.filterValues { it != null } as Map<String, Any>
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/video_projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "ID proyek tidak boleh kosong." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("video_projects")
                .document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
