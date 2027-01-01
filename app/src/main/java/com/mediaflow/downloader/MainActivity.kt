package com.mediaflow.downloader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mediaflow.downloader.ui.MainTab
import com.mediaflow.downloader.ui.MainViewModel
import com.mediaflow.downloader.ui.components.MediaFlowLogoBadge
import com.mediaflow.downloader.ui.components.MediaFlowWordmark
import com.mediaflow.downloader.ui.screens.ConverterScreen
import com.mediaflow.downloader.ui.screens.DownloadScreen
import com.mediaflow.downloader.ui.screens.EngineInfoSheet
import com.mediaflow.downloader.ui.screens.QueueHistoryScreen
import com.mediaflow.downloader.ui.theme.MediaFlowTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* App functions with or without notification permission */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        if (savedInstanceState == null) {
            handleShareIntent(intent)
        }

        addOnNewIntentListener { newIntent ->
            handleShareIntent(newIntent)
        }

        setContent {
            MediaFlowTheme {
                MediaFlowRoot(viewModel = viewModel)
            }
        }
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            viewModel.onSharedTextReceived(sharedText)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaFlowRoot(viewModel: MainViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val converterState by viewModel.converterState.collectAsStateWithLifecycle()
    val allTasks by viewModel.allTasks.collectAsStateWithLifecycle()
    val filteredTasks by viewModel.filteredTasks.collectAsStateWithLifecycle()
    val queueFilter by viewModel.queueFilter.collectAsStateWithLifecycle()
    val activeTaskCount by viewModel.activeTaskCount.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val showEngineSheet by viewModel.showEngineSheet.collectAsStateWithLifecycle()
    val isUpdatingEngine by viewModel.isUpdatingEngine.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    if (selectedTab == MainTab.DOWNLOAD) {
                        MediaFlowWordmark(badgeSize = 32.dp)
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MediaFlowLogoBadge(size = 28.dp)
                            Text(
                                text = when (selectedTab) {
                                    MainTab.DOWNLOAD -> "MediaFlow"
                                    MainTab.CONVERTER -> "Converter"
                                    MainTab.QUEUE -> "Queue & History"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.setShowEngineSheet(true) }) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Engine settings"
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                MainTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        MainTab.DOWNLOAD -> Icons.Rounded.Download
                        MainTab.CONVERTER -> Icons.Rounded.Transform
                        MainTab.QUEUE -> Icons.AutoMirrored.Rounded.QueueMusic
                    }
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        label = { Text(tab.label) },
                        icon = {
                            if (tab == MainTab.QUEUE && activeTaskCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge { Text(activeTaskCount.toString()) }
                                    }
                                ) {
                                    Icon(imageVector = icon, contentDescription = tab.label)
                                }
                            } else {
                                Icon(imageVector = icon, contentDescription = tab.label)
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                MainTab.DOWNLOAD -> DownloadScreen(
                    state = downloadState,
                    onUrlChange = viewModel::updateUrlInput,
                    onClearUrl = viewModel::clearUrlInput,
                    onFetchPreview = viewModel::fetchPreview,
                    onModeChange = viewModel::setMediaMode,
                    onVideoQualityChange = viewModel::setVideoQuality,
                    onAudioFormatChange = viewModel::setAudioFormat,
                    onAudioBitrateChange = viewModel::setAudioBitrate,
                    onEnqueueDownload = { viewModel.enqueueCurrentDownload() },
                    onOpenBatchSheet = { viewModel.setShowBatchSheet(true) },
                    onDismissBatchSheet = { viewModel.setShowBatchSheet(false) },
                    onBatchInputChange = viewModel::updateBatchInput,
                    onBatchModeChange = viewModel::setBatchMode,
                    onBatchVideoQualityChange = viewModel::setBatchVideoQuality,
                    onBatchAudioFormatChange = viewModel::setBatchAudioFormat,
                    onBatchAudioBitrateChange = viewModel::setBatchAudioBitrate,
                    onSubmitBatch = viewModel::enqueueBatch
                )

                MainTab.CONVERTER -> ConverterScreen(
                    state = converterState,
                    onFilePicked = viewModel::onLocalFilePicked,
                    onClearFile = viewModel::clearSelectedLocalFile,
                    onFormatChange = viewModel::setConverterFormat,
                    onBitrateChange = viewModel::setConverterBitrate,
                    onOutputNameChange = viewModel::updateConverterOutputName,
                    onStartConversion = viewModel::startLocalConversion
                )

                MainTab.QUEUE -> QueueHistoryScreen(
                    allTasks = allTasks,
                    filteredTasks = filteredTasks,
                    selectedFilter = queueFilter,
                    onFilterSelected = viewModel::setQueueFilter,
                    onCancelTask = viewModel::cancelTask,
                    onRetryTask = viewModel::retryTask,
                    onDeleteTask = viewModel::deleteTask,
                    onClearFinished = viewModel::clearFinishedTasks
                )
            }
        }
    }

    if (showEngineSheet) {
        EngineInfoSheet(
            engineState = engineState,
            isUpdating = isUpdatingEngine,
            onUpdateYtDlp = viewModel::updateYtDlpEngine,
            onRetryInit = viewModel::retryEngineInit,
            onDismiss = { viewModel.setShowEngineSheet(false) }
        )
    }
}
