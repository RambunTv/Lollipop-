package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class LinguaVidRepository(
    private val database: CapCusDatabase
) {
    private val projectDao = database.projectDao()
    private val voiceDao = database.voiceDao()

    fun observeProjects(): Flow<List<VideoProject>> = projectDao.getAllProjects()

    fun observeVoices(): Flow<List<VoiceProfile>> = voiceDao.getAllVoices()

    private fun VideoProject.sanitized(idOverride: String, createdAt: Long, updatedAt: Long): VideoProject =
        copy(
            id = idOverride,
            userId = "local",
            title = title.trim().ifBlank { "Proyek Baru" }.take(120),
            sourceLang = sourceLang.ifBlank { "Auto-detect" }.take(40),
            targetLang = targetLang.ifBlank { "English (US)" }.take(40),
            mode = TranslationMode.fromWire(mode).wireName,
            status = ProjectStatus.fromWire(status).wireName,
            durationSec = durationSec.coerceIn(0L, 7200L),
            originalVolume = originalVolume.coerceIn(0.0, 1.0),
            dubbingVolume = dubbingVolume.coerceIn(0.0, 1.0),
            bgMusicVolume = bgMusicVolume.coerceIn(0.0, 1.0),
            bgMusicName = bgMusicName.take(60),
            trimStartSec = trimStartSec.coerceIn(0L, 7200L),
            trimEndSec = trimEndSec.coerceIn(0L, 7200L),
            cropRatio = cropRatio.takeIf { it in LanguageCatalog.cropRatios }.orEmpty().ifBlank { "16:9" },
            subtitlePosition = SubtitlePosition.fromWire(subtitlePosition).wireName,
            subtitleColorHex = subtitleColorHex.ifBlank { "#FFFFFF" }.take(12),
            subtitleFontSize = subtitleFontSize.coerceIn(12L, 40L),
            subtitleBgOpacity = subtitleBgOpacity.coerceIn(0.0, 1.0),
            exportQuality = ExportQuality.fromWire(exportQuality).wireName,
            exportType = ExportType.fromWire(exportType).wireName,
            sourceUri = sourceUri.take(1000),
            sourceUrl = sourceUrl.take(1000),
            thumbnailKey = thumbnailKey.ifBlank { "keynote" }.take(40),
            sharedNote = sharedNote.take(500),
            segments = segments.take(60).map { seg ->
                seg.copy(
                    startSec = seg.startSec.coerceAtLeast(0.0),
                    endSec = seg.endSec.coerceAtLeast(seg.startSec + 0.5),
                    speaker = seg.speaker.ifBlank { "Speaker 1" }.take(40),
                    originalText = seg.originalText.take(600),
                    translatedText = seg.translatedText.take(600),
                    emotion = seg.emotion.ifBlank { "Neutral" }.take(30)
                )
            },
            chapters = chapters.take(30).map { ch ->
                ch.copy(
                    startSec = ch.startSec.coerceAtLeast(0L),
                    title = ch.title.ifBlank { "Babak" }.take(80)
                )
            },
            clips = clips.take(30).map { clip ->
                clip.copy(
                    startSec = clip.startSec.coerceAtLeast(0.0),
                    endSec = clip.endSec.coerceAtLeast(clip.startSec + 0.5),
                    label = clip.label.ifBlank { "Klip" }.take(40),
                    speed = clip.speed.coerceIn(0.25, 4.0)
                )
            },
            playbackSpeed = playbackSpeed.coerceIn(0.25, 4.0),
            rotationDeg = (rotationDeg % 360L + 360L) % 360L,
            cropZoom = cropZoom.coerceIn(1.0, 2.5),
            cropOffsetX = cropOffsetX.coerceIn(-1.0, 1.0),
            cropOffsetY = cropOffsetY.coerceIn(-1.0, 1.0),
            filterPreset = VideoFilterPreset.fromWire(filterPreset).wireName,
            brightness = brightness.coerceIn(-0.5, 0.5),
            contrast = contrast.coerceIn(0.5, 1.8),
            saturation = saturation.coerceIn(0.0, 2.0),
            transitionPreset = TransitionPreset.fromWire(transitionPreset).wireName,
            overlayText = overlayText.take(120),
            createdAtMs = createdAt,
            updatedAtMs = updatedAt
        )

    suspend fun createProject(project: VideoProject): Result<String> = try {
        val now = System.currentTimeMillis()
        val id = project.id.ifBlank { UUID.randomUUID().toString() }
        projectDao.upsertProject(project.sanitized(idOverride = id, createdAt = now, updatedAt = now))
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateProject(project: VideoProject): Result<Unit> = try {
        require(project.id.isNotBlank()) { "Project ID tidak boleh kosong." }
        val now = System.currentTimeMillis()
        val createdAt = if (project.createdAtMs > 0L) project.createdAtMs else now
        projectDao.upsertProject(project.sanitized(idOverride = project.id, createdAt = createdAt, updatedAt = now))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteProject(projectId: String): Result<Unit> = try {
        require(projectId.isNotBlank()) { "Project ID tidak boleh kosong." }
        projectDao.deleteProjectById(projectId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun createVoice(voice: VoiceProfile): Result<String> = try {
        val now = System.currentTimeMillis()
        val id = voice.id.ifBlank { UUID.randomUUID().toString() }
        val sanitized = voice.copy(
            id = id,
            userId = "local",
            name = voice.name.trim().ifBlank { "Suara Kustom" }.take(60),
            language = voice.language.ifBlank { "Bahasa Indonesia" }.take(40),
            tone = voice.tone.ifBlank { "Natural" }.take(40),
            gender = VoiceGender.fromWire(voice.gender).wireName,
            pitch = voice.pitch.coerceIn(0.5, 2.0),
            speed = voice.speed.coerceIn(0.5, 2.0),
            sampleText = voice.sampleText.take(300),
            createdAtMs = now,
            updatedAtMs = now
        )
        voiceDao.upsertVoice(sanitized)
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteVoice(voiceId: String): Result<Unit> = try {
        require(voiceId.isNotBlank()) { "Voice ID tidak boleh kosong." }
        voiceDao.deleteVoiceById(voiceId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
