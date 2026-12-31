package com.mediaflow.downloader.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.mediaflow.downloader.MainActivity
import com.mediaflow.downloader.MediaFlowApp
import com.mediaflow.downloader.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MediaProcessingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as MediaFlowApp
        val initialSnapshot = app.queueManager.queueSnapshot.value
        val notification = buildNotification(initialSnapshot)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)

        if (observerJob == null) {
            observerJob = serviceScope.launch {
                app.queueManager.queueSnapshot.collectLatest { snapshot ->
                    val manager = getSystemService(NotificationManager::class.java)
                    if (snapshot.activeCount == 0 && snapshot.queuedCount == 0) {
                        delay(1500L)
                        val refreshed = app.queueManager.queueSnapshot.value
                        if (refreshed.activeCount == 0 && refreshed.queuedCount == 0) {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        }
                    } else {
                        manager?.notify(NOTIFICATION_ID, buildNotification(snapshot))
                    }
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(snapshot: QueueSnapshot): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val total = snapshot.activeCount + snapshot.queuedCount
        val title = if (total > 0) {
            "MediaFlow • Processing $total item${if (total == 1) "" else "s"}"
        } else {
            "MediaFlow • Finishing queue"
        }
        val text = when {
            snapshot.latestTitle.isNotBlank() && snapshot.queuedCount > 0 ->
                "${snapshot.latestTitle} (+${snapshot.queuedCount} queued)"
            snapshot.latestTitle.isNotBlank() -> snapshot.latestTitle
            else -> "Preparing media task..."
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, snapshot.averageProgress, snapshot.averageProgress == 0)
            .build()
    }

    companion object {
        const val ACTION_START_OR_UPDATE = "com.mediaflow.downloader.ACTION_START_OR_UPDATE"
        const val CHANNEL_ID = "mediaflow_tasks"
        const val NOTIFICATION_ID = 1042
    }
}
