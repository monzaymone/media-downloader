package com.mediaflow.downloader.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mediaflow.downloader.domain.AudioBitrate
import com.mediaflow.downloader.domain.OutputFormat
import com.mediaflow.downloader.domain.TaskSourceType
import com.mediaflow.downloader.domain.TaskStatus
import com.mediaflow.downloader.domain.VideoQuality

@Entity(tableName = "media_tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val sourceType: TaskSourceType,
    val sourceRef: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val outputFormat: OutputFormat,
    val videoQuality: VideoQuality? = null,
    val audioBitrate: AudioBitrate? = null,
    val qualitySummary: String,
    val status: TaskStatus = TaskStatus.QUEUED,
    val progress: Float = 0f,
    val etaSeconds: Long = 0L,
    val statusLine: String = "Waiting in queue",
    val outputUri: String? = null,
    val outputDisplayPath: String? = null,
    val fileSizeBytes: Long = 0L,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
