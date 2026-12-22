package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class CapCusTypeConverters {

    @TypeConverter
    fun fromSubtitleSegments(value: List<SubtitleSegment>): String {
        val arr = JSONArray()
        value.forEach { seg ->
            val obj = JSONObject()
            obj.put("startSec", seg.startSec)
            obj.put("endSec", seg.endSec)
            obj.put("speaker", seg.speaker)
            obj.put("originalText", seg.originalText)
            obj.put("translatedText", seg.translatedText)
            obj.put("emotion", seg.emotion)
            arr.put(obj)
        }
        return arr.toString()
    }

    @TypeConverter
    fun toSubtitleSegments(raw: String): List<SubtitleSegment> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                SubtitleSegment(
                    startSec = obj.optDouble("startSec", 0.0),
                    endSec = obj.optDouble("endSec", 4.0),
                    speaker = obj.optString("speaker", "Speaker 1"),
                    originalText = obj.optString("originalText", ""),
                    translatedText = obj.optString("translatedText", ""),
                    emotion = obj.optString("emotion", "Neutral")
                )
            }
        }.getOrDefault(emptyList())
    }

    @TypeConverter
    fun fromVideoChapters(value: List<VideoChapter>): String {
        val arr = JSONArray()
        value.forEach { ch ->
            val obj = JSONObject()
            obj.put("startSec", ch.startSec)
            obj.put("title", ch.title)
            arr.put(obj)
        }
        return arr.toString()
    }

    @TypeConverter
    fun toVideoChapters(raw: String): List<VideoChapter> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                VideoChapter(
                    startSec = obj.optLong("startSec", 0L),
                    title = obj.optString("title", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    @TypeConverter
    fun fromVideoClips(value: List<VideoClip>): String {
        val arr = JSONArray()
        value.forEach { clip ->
            val obj = JSONObject()
            obj.put("startSec", clip.startSec)
            obj.put("endSec", clip.endSec)
            obj.put("label", clip.label)
            obj.put("speed", clip.speed)
            arr.put(obj)
        }
        return arr.toString()
    }

    @TypeConverter
    fun toVideoClips(raw: String): List<VideoClip> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                VideoClip(
                    startSec = obj.optDouble("startSec", 0.0),
                    endSec = obj.optDouble("endSec", 10.0),
                    label = obj.optString("label", "Klip 1"),
                    speed = obj.optDouble("speed", 1.0)
                )
            }
        }.getOrDefault(emptyList())
    }
}

@Dao
interface VideoProjectDao {
    @Query("SELECT * FROM video_projects ORDER BY updatedAtMs DESC")
    fun getAllProjects(): Flow<List<VideoProject>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: VideoProject)

    @Query("DELETE FROM video_projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Dao
interface VoiceProfileDao {
    @Query("SELECT * FROM voice_profiles ORDER BY updatedAtMs DESC")
    fun getAllVoices(): Flow<List<VoiceProfile>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVoice(voice: VoiceProfile)

    @Query("DELETE FROM voice_profiles WHERE id = :id")
    suspend fun deleteVoiceById(id: String)
}

@Database(
    entities = [VideoProject::class, VoiceProfile::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(CapCusTypeConverters::class)
abstract class CapCusDatabase : RoomDatabase() {
    abstract fun projectDao(): VideoProjectDao
    abstract fun voiceDao(): VoiceProfileDao

    companion object {
        @Volatile
        private var INSTANCE: CapCusDatabase? = null

        fun getInstance(context: Context): CapCusDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CapCusDatabase::class.java,
                    "capcus_local.db"
                ).build().also { INSTANCE = it }
            }
    }
}
