package com.example.data

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LinguaVidRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "Pengguna harus login dengan Google sebelum mengakses Cloud Studio." }
        return uid
    }

    fun observeProjects(userId: String): Flow<List<VideoProject>> = flow {
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VideoProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeVoices(userId: String): Flow<List<VoiceProfile>> = flow {
        val path = "users/$userId/voices"
        emitAll(
            db.collection("users").document(userId).collection("voices")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VoiceProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProject(project: VideoProject): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("projects").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to project.title.trim().ifBlank { "Proyek Baru" }.take(120),
                "sourceLang" to project.sourceLang.ifBlank { "Auto-detect" }.take(40),
                "targetLang" to project.targetLang.ifBlank { "English (US)" }.take(40),
                "mode" to TranslationMode.fromWire(project.mode).wireName,
                "status" to ProjectStatus.fromWire(project.status).wireName,
                "durationSec" to project.durationSec.coerceIn(0L, 7200L),
                "dubbingEnabled" to project.dubbingEnabled,
                "lipSyncEnabled" to project.lipSyncEnabled,
                "voiceCloneEnabled" to project.voiceCloneEnabled,
                "emotionPreserve" to project.emotionPreserve,
                "noiseRemoval" to project.noiseRemoval,
                "dualSubtitle" to project.dualSubtitle,
                "burnInSubtitle" to project.burnInSubtitle,
                "originalVolume" to project.originalVolume.coerceIn(0.0, 1.0),
                "dubbingVolume" to project.dubbingVolume.coerceIn(0.0, 1.0),
                "bgMusicVolume" to project.bgMusicVolume.coerceIn(0.0, 1.0),
                "bgMusicName" to project.bgMusicName.take(60),
                "trimStartSec" to project.trimStartSec.coerceIn(0L, 7200L),
                "trimEndSec" to project.trimEndSec.coerceIn(0L, 7200L),
                "cropRatio" to project.cropRatio.takeIf { it in LanguageCatalog.cropRatios }.orEmpty().ifBlank { "16:9" },
                "subtitlePosition" to SubtitlePosition.fromWire(project.subtitlePosition).wireName,
                "subtitleColorHex" to project.subtitleColorHex.ifBlank { "#FFFFFF" }.take(12),
                "subtitleFontSize" to project.subtitleFontSize.coerceIn(12L, 40L),
                "subtitleBgOpacity" to project.subtitleBgOpacity.coerceIn(0.0, 1.0),
                "exportQuality" to ExportQuality.fromWire(project.exportQuality).wireName,
                "exportType" to ExportType.fromWire(project.exportType).wireName,
                "sourceUri" to project.sourceUri.take(1000),
                "sourceUrl" to project.sourceUrl.take(1000),
                "thumbnailKey" to project.thumbnailKey.ifBlank { "keynote" }.take(40),
                "sharedNote" to project.sharedNote.take(500),
                "segments" to project.segments.take(60).map { it.toMap() },
                "chapters" to project.chapters.take(30).map { it.toMap() },
                "clips" to project.clips.take(30).map { it.toMap() },
                "playbackSpeed" to project.playbackSpeed.coerceIn(0.25, 4.0),
                "rotationDeg" to (project.rotationDeg % 360L + 360L) % 360L,
                "flipHorizontal" to project.flipHorizontal,
                "cropZoom" to project.cropZoom.coerceIn(1.0, 2.5),
                "cropOffsetX" to project.cropOffsetX.coerceIn(-1.0, 1.0),
                "cropOffsetY" to project.cropOffsetY.coerceIn(-1.0, 1.0),
                "filterPreset" to VideoFilterPreset.fromWire(project.filterPreset).wireName,
                "brightness" to project.brightness.coerceIn(-0.5, 0.5),
                "contrast" to project.contrast.coerceIn(0.5, 1.8),
                "saturation" to project.saturation.coerceIn(0.0, 2.0),
                "transitionPreset" to TransitionPreset.fromWire(project.transitionPreset).wireName,
                "overlayText" to project.overlayText.take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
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
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "Project ID tidak boleh kosong." }
            val docRef = db.collection("users").document(uid).collection("projects").document(project.id)
            docPath = docRef.path
            val payload = mapOf(
                "title" to project.title.trim().ifBlank { "Proyek Baru" }.take(120),
                "sourceLang" to project.sourceLang.ifBlank { "Auto-detect" }.take(40),
                "targetLang" to project.targetLang.ifBlank { "English (US)" }.take(40),
                "mode" to TranslationMode.fromWire(project.mode).wireName,
                "status" to ProjectStatus.fromWire(project.status).wireName,
                "durationSec" to project.durationSec.coerceIn(0L, 7200L),
                "dubbingEnabled" to project.dubbingEnabled,
                "lipSyncEnabled" to project.lipSyncEnabled,
                "voiceCloneEnabled" to project.voiceCloneEnabled,
                "emotionPreserve" to project.emotionPreserve,
                "noiseRemoval" to project.noiseRemoval,
                "dualSubtitle" to project.dualSubtitle,
                "burnInSubtitle" to project.burnInSubtitle,
                "originalVolume" to project.originalVolume.coerceIn(0.0, 1.0),
                "dubbingVolume" to project.dubbingVolume.coerceIn(0.0, 1.0),
                "bgMusicVolume" to project.bgMusicVolume.coerceIn(0.0, 1.0),
                "bgMusicName" to project.bgMusicName.take(60),
                "trimStartSec" to project.trimStartSec.coerceIn(0L, 7200L),
                "trimEndSec" to project.trimEndSec.coerceIn(0L, 7200L),
                "cropRatio" to project.cropRatio.takeIf { it in LanguageCatalog.cropRatios }.orEmpty().ifBlank { "16:9" },
                "subtitlePosition" to SubtitlePosition.fromWire(project.subtitlePosition).wireName,
                "subtitleColorHex" to project.subtitleColorHex.ifBlank { "#FFFFFF" }.take(12),
                "subtitleFontSize" to project.subtitleFontSize.coerceIn(12L, 40L),
                "subtitleBgOpacity" to project.subtitleBgOpacity.coerceIn(0.0, 1.0),
                "exportQuality" to ExportQuality.fromWire(project.exportQuality).wireName,
                "exportType" to ExportType.fromWire(project.exportType).wireName,
                "sourceUri" to project.sourceUri.take(1000),
                "sourceUrl" to project.sourceUrl.take(1000),
                "thumbnailKey" to project.thumbnailKey.ifBlank { "keynote" }.take(40),
                "sharedNote" to project.sharedNote.take(500),
                "segments" to project.segments.take(60).map { it.toMap() },
                "chapters" to project.chapters.take(30).map { it.toMap() },
                "clips" to project.clips.take(30).map { it.toMap() },
                "playbackSpeed" to project.playbackSpeed.coerceIn(0.25, 4.0),
                "rotationDeg" to (project.rotationDeg % 360L + 360L) % 360L,
                "flipHorizontal" to project.flipHorizontal,
                "cropZoom" to project.cropZoom.coerceIn(1.0, 2.5),
                "cropOffsetX" to project.cropOffsetX.coerceIn(-1.0, 1.0),
                "cropOffsetY" to project.cropOffsetY.coerceIn(-1.0, 1.0),
                "filterPreset" to VideoFilterPreset.fromWire(project.filterPreset).wireName,
                "brightness" to project.brightness.coerceIn(-0.5, 0.5),
                "contrast" to project.contrast.coerceIn(0.5, 1.8),
                "saturation" to project.saturation.coerceIn(0.0, 2.0),
                "transitionPreset" to TransitionPreset.fromWire(project.transitionPreset).wireName,
                "overlayText" to project.overlayText.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID tidak boleh kosong." }
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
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

    suspend fun createVoice(voice: VoiceProfile): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voices"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("voices").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to voice.name.trim().ifBlank { "Suara Kustom" }.take(60),
                "language" to voice.language.ifBlank { "Bahasa Indonesia" }.take(40),
                "tone" to voice.tone.ifBlank { "Natural" }.take(40),
                "gender" to VoiceGender.fromWire(voice.gender).wireName,
                "cloneEnabled" to voice.cloneEnabled,
                "pitch" to voice.pitch.coerceIn(0.5, 2.0),
                "speed" to voice.speed.coerceIn(0.5, 2.0),
                "sampleText" to voice.sampleText.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVoice(voiceId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voices/$voiceId"
        return try {
            val uid = requireUserId()
            require(voiceId.isNotBlank()) { "Voice ID tidak boleh kosong." }
            val docRef = db.collection("users").document(uid).collection("voices").document(voiceId)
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
