package com.mediaflow.downloader

import android.app.Application
import com.mediaflow.downloader.data.AppDatabase
import com.mediaflow.downloader.data.MediaEngineManager
import com.mediaflow.downloader.data.MediaStorageExporter
import com.mediaflow.downloader.service.MediaTaskQueueManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MediaFlowApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.create(this) }
    val engineManager: MediaEngineManager by lazy { MediaEngineManager(this) }
    val storageExporter: MediaStorageExporter by lazy { MediaStorageExporter(this) }
    val queueManager: MediaTaskQueueManager by lazy {
        MediaTaskQueueManager(
            appContext = this,
            taskDao = database.taskDao(),
            engineManager = engineManager,
            storageExporter = storageExporter
        )
    }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            engineManager.ensureInitialized()
            queueManager.resumePendingTasks()
        }
    }
}
