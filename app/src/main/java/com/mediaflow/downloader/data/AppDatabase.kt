package com.mediaflow.downloader.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.mediaflow.downloader.domain.AudioBitrate
import com.mediaflow.downloader.domain.OutputFormat
import com.mediaflow.downloader.domain.TaskSourceType
import com.mediaflow.downloader.domain.TaskStatus
import com.mediaflow.downloader.domain.VideoQuality

class MediaFlowConverters {
    @TypeConverter
    fun fromSourceType(value: TaskSourceType): String = value.name

    @TypeConverter
    fun toSourceType(value: String): TaskSourceType = TaskSourceType.valueOf(value)

    @TypeConverter
    fun fromOutputFormat(value: OutputFormat): String = value.name

    @TypeConverter
    fun toOutputFormat(value: String): OutputFormat = OutputFormat.valueOf(value)

    @TypeConverter
    fun fromVideoQuality(value: VideoQuality?): String? = value?.name

    @TypeConverter
    fun toVideoQuality(value: String?): VideoQuality? = value?.let { VideoQuality.valueOf(it) }

    @TypeConverter
    fun fromAudioBitrate(value: AudioBitrate?): String? = value?.name

    @TypeConverter
    fun toAudioBitrate(value: String?): AudioBitrate? = value?.let { AudioBitrate.valueOf(it) }

    @TypeConverter
    fun fromTaskStatus(value: TaskStatus): String = value.name

    @TypeConverter
    fun toTaskStatus(value: String): TaskStatus = TaskStatus.valueOf(value)
}

@Database(
    entities = [TaskEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(MediaFlowConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao

    companion object {
        private const val DB_NAME = "mediaflow.db"

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
