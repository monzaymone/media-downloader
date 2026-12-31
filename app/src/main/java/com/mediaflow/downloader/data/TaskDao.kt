package com.mediaflow.downloader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mediaflow.downloader.domain.TaskStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM media_tasks ORDER BY createdAt DESC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM media_tasks WHERE status = 'QUEUED' ORDER BY createdAt ASC")
    suspend fun getQueuedTasks(): List<TaskEntity>

    @Query("SELECT * FROM media_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: String): TaskEntity?

    @Query("SELECT COUNT(*) FROM media_tasks WHERE status IN ('QUEUED', 'RUNNING')")
    suspend fun countActiveTasks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Query(
        """
        UPDATE media_tasks
        SET status = :status, progress = :progress, etaSeconds = :etaSeconds, statusLine = :statusLine, errorMessage = NULL
        WHERE id = :taskId
        """
    )
    suspend fun updateProgress(
        taskId: String,
        status: TaskStatus,
        progress: Float,
        etaSeconds: Long,
        statusLine: String
    )

    @Query(
        """
        UPDATE media_tasks
        SET status = 'COMPLETED',
            title = :title,
            progress = 100,
            etaSeconds = 0,
            statusLine = 'Saved to Downloads/MediaFlow',
            outputUri = :outputUri,
            outputDisplayPath = :outputDisplayPath,
            fileSizeBytes = :fileSizeBytes,
            errorMessage = NULL,
            completedAt = :completedAt
        WHERE id = :taskId
        """
    )
    suspend fun markCompleted(
        taskId: String,
        title: String,
        outputUri: String,
        outputDisplayPath: String,
        fileSizeBytes: Long,
        completedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE media_tasks
        SET status = 'FAILED',
            etaSeconds = 0,
            statusLine = 'Failed',
            errorMessage = :errorMessage,
            completedAt = :completedAt
        WHERE id = :taskId
        """
    )
    suspend fun markFailed(
        taskId: String,
        errorMessage: String,
        completedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE media_tasks
        SET status = 'CANCELED',
            etaSeconds = 0,
            statusLine = 'Canceled',
            errorMessage = NULL,
            completedAt = :completedAt
        WHERE id = :taskId
        """
    )
    suspend fun markCanceled(
        taskId: String,
        completedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE media_tasks
        SET status = 'QUEUED',
            progress = 0,
            etaSeconds = 0,
            statusLine = 'Waiting in queue',
            errorMessage = NULL,
            completedAt = NULL
        WHERE id = :taskId
        """
    )
    suspend fun resetForRetry(taskId: String)

    @Query(
        """
        UPDATE media_tasks
        SET status = 'QUEUED',
            etaSeconds = 0,
            statusLine = 'Resuming after restart'
        WHERE status = 'RUNNING'
        """
    )
    suspend fun resetStaleRunningTasksToQueued()

    @Query("DELETE FROM media_tasks WHERE id = :taskId")
    suspend fun deleteTask(taskId: String)

    @Query("DELETE FROM media_tasks WHERE status IN ('COMPLETED', 'FAILED', 'CANCELED')")
    suspend fun clearFinishedTasks()
}
