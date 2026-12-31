package com.mediaflow.downloader.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.MediaFlowApp
import com.mediaflow.downloader.data.EngineState
import com.mediaflow.downloader.data.TaskEntity
import com.mediaflow.downloader.domain.AudioBitrate
import com.mediaflow.downloader.domain.LocalFileDetails
import com.mediaflow.downloader.domain.MediaMode
import com.mediaflow.downloader.domain.MediaPreview
import com.mediaflow.downloader.domain.OutputFormat
import com.mediaflow.downloader.domain.QueueFilter
import com.mediaflow.downloader.domain.TaskStatus
import com.mediaflow.downloader.domain.UrlAndFormatUtils
import com.mediaflow.downloader.domain.VideoQuality
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    DOWNLOAD("Download"),
    CONVERTER("Converter"),
    QUEUE("Queue")
}

data class DownloadUiState(
    val urlInput: String = "",
    val isFetchingPreview: Boolean = false,
    val preview: MediaPreview? = null,
    val previewError: String? = null,
    val mode: MediaMode = MediaMode.VIDEO,
    val videoQuality: VideoQuality = VideoQuality.Q720P,
    val audioFormat: OutputFormat = OutputFormat.MP3,
    val audioBitrate: AudioBitrate = AudioBitrate.B192,
    val showBatchSheet: Boolean = false,
    val batchInput: String = "",
    val batchMode: MediaMode = MediaMode.VIDEO,
    val batchVideoQuality: VideoQuality = VideoQuality.Q720P,
    val batchAudioFormat: OutputFormat = OutputFormat.MP3,
    val batchAudioBitrate: AudioBitrate = AudioBitrate.B192
)

data class ConverterUiState(
    val isInspecting: Boolean = false,
    val selectedFile: LocalFileDetails? = null,
    val targetFormat: OutputFormat = OutputFormat.MP3,
    val targetBitrate: AudioBitrate = AudioBitrate.B192,
    val customOutputName: String = "",
    val error: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MediaFlowApp
    private val taskDao = app.database.taskDao()
    private val engineManager = app.engineManager
    private val queueManager = app.queueManager

    private val _selectedTab = MutableStateFlow(MainTab.DOWNLOAD)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _downloadState = MutableStateFlow(DownloadUiState())
    val downloadState: StateFlow<DownloadUiState> = _downloadState.asStateFlow()

    private val _converterState = MutableStateFlow(ConverterUiState())
    val converterState: StateFlow<ConverterUiState> = _converterState.asStateFlow()

    private val _queueFilter = MutableStateFlow(QueueFilter.ALL)
    val queueFilter: StateFlow<QueueFilter> = _queueFilter.asStateFlow()

    private val _showEngineSheet = MutableStateFlow(false)
    val showEngineSheet: StateFlow<Boolean> = _showEngineSheet.asStateFlow()

    private val _isUpdatingEngine = MutableStateFlow(false)
    val isUpdatingEngine: StateFlow<Boolean> = _isUpdatingEngine.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val engineState: StateFlow<EngineState> = engineManager.engineState

    val allTasks: StateFlow<List<TaskEntity>> = taskDao.observeAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredTasks: StateFlow<List<TaskEntity>> = combine(allTasks, _queueFilter) { tasks, filter ->
        when (filter) {
            QueueFilter.ALL -> tasks
            QueueFilter.ACTIVE -> tasks.filter {
                it.status == TaskStatus.QUEUED || it.status == TaskStatus.RUNNING
            }
            QueueFilter.COMPLETED -> tasks.filter { it.status == TaskStatus.COMPLETED }
            QueueFilter.FAILED -> tasks.filter {
                it.status == TaskStatus.FAILED || it.status == TaskStatus.CANCELED
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTaskCount: StateFlow<Int> = allTasks
        .map { tasks ->
            tasks.count { it.status == TaskStatus.QUEUED || it.status == TaskStatus.RUNNING }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun setShowEngineSheet(show: Boolean) {
        _showEngineSheet.value = show
    }

    fun updateUrlInput(value: String) {
        _downloadState.update { it.copy(urlInput = value, previewError = null) }
    }

    fun clearUrlInput() {
        _downloadState.update {
            it.copy(urlInput = "", preview = null, previewError = null, isFetchingPreview = false)
        }
    }

    fun setMediaMode(mode: MediaMode) {
        _downloadState.update { it.copy(mode = mode) }
    }

    fun setVideoQuality(quality: VideoQuality) {
        _downloadState.update { it.copy(videoQuality = quality) }
    }

    fun setAudioFormat(format: OutputFormat) {
        _downloadState.update { it.copy(audioFormat = format) }
    }

    fun setAudioBitrate(bitrate: AudioBitrate) {
        _downloadState.update { it.copy(audioBitrate = bitrate) }
    }

    fun onSharedTextReceived(sharedText: String?) {
        val extracted = UrlAndFormatUtils.extractFirstUrl(sharedText) ?: return
        _selectedTab.value = MainTab.DOWNLOAD
        _downloadState.update {
            it.copy(urlInput = extracted, preview = null, previewError = null)
        }
        fetchPreview()
    }

    fun fetchPreview() {
        val url = UrlAndFormatUtils.extractFirstUrl(_downloadState.value.urlInput)
            ?: _downloadState.value.urlInput.trim()

        if (!UrlAndFormatUtils.isValidHttpUrl(url)) {
            _downloadState.update {
                it.copy(previewError = "Enter a valid http:// or https:// media link.")
            }
            return
        }

        _downloadState.update {
            it.copy(urlInput = url, isFetchingPreview = true, previewError = null, preview = null)
        }

        viewModelScope.launch {
            val result = engineManager.fetchUrlPreview(url)
            result.fold(
                onSuccess = { preview ->
                    _downloadState.update {
                        it.copy(isFetchingPreview = false, preview = preview, previewError = null)
                    }
                },
                onFailure = { err ->
                    _downloadState.update {
                        it.copy(
                            isFetchingPreview = false,
                            preview = null,
                            previewError = err.message ?: "Could not load link preview."
                        )
                    }
                }
            )
        }
    }

    fun enqueueCurrentDownload(switchToQueue: Boolean = true) {
        val state = _downloadState.value
        val url = state.preview?.url ?: UrlAndFormatUtils.extractFirstUrl(state.urlInput) ?: state.urlInput.trim()

        if (!UrlAndFormatUtils.isValidHttpUrl(url)) {
            _downloadState.update { it.copy(previewError = "Enter a valid URL before downloading.") }
            return
        }

        val outputFormat = if (state.mode == MediaMode.VIDEO) OutputFormat.MP4 else state.audioFormat
        val title = state.preview?.title ?: url.substringAfter("://").take(64)
        val thumb = state.preview?.thumbnailUrl

        viewModelScope.launch {
            queueManager.enqueueUrlDownload(
                url = url,
                title = title,
                thumbnailUrl = thumb,
                outputFormat = outputFormat,
                videoQuality = state.videoQuality,
                audioBitrate = state.audioBitrate
            )
            _messages.tryEmit("Added to download queue")
            if (switchToQueue) {
                _selectedTab.value = MainTab.QUEUE
            }
        }
    }

    fun setShowBatchSheet(show: Boolean) {
        _downloadState.update { it.copy(showBatchSheet = show) }
    }

    fun updateBatchInput(text: String) {
        _downloadState.update { it.copy(batchInput = text) }
    }

    fun setBatchMode(mode: MediaMode) {
        _downloadState.update { it.copy(batchMode = mode) }
    }

    fun setBatchVideoQuality(quality: VideoQuality) {
        _downloadState.update { it.copy(batchVideoQuality = quality) }
    }

    fun setBatchAudioFormat(format: OutputFormat) {
        _downloadState.update { it.copy(batchAudioFormat = format) }
    }

    fun setBatchAudioBitrate(bitrate: AudioBitrate) {
        _downloadState.update { it.copy(batchAudioBitrate = bitrate) }
    }

    fun enqueueBatch() {
        val state = _downloadState.value
        val urls = UrlAndFormatUtils.extractBatchUrls(state.batchInput)
        if (urls.isEmpty()) {
            _messages.tryEmit("No valid URLs found in batch list")
            return
        }
        val outputFormat = if (state.batchMode == MediaMode.VIDEO) OutputFormat.MP4 else state.batchAudioFormat
        viewModelScope.launch {
            val count = queueManager.enqueueBatchUrls(
                urls = urls,
                outputFormat = outputFormat,
                videoQuality = state.batchVideoQuality,
                audioBitrate = state.batchAudioBitrate
            )
            _downloadState.update { it.copy(showBatchSheet = false, batchInput = "") }
            _selectedTab.value = MainTab.QUEUE
            _messages.tryEmit("Queued $count link${if (count == 1) "" else "s"}")
        }
    }

    fun onLocalFilePicked(uri: Uri) {
        _converterState.update { it.copy(isInspecting = true, error = null) }
        viewModelScope.launch {
            engineManager.inspectLocalFile(uri).fold(
                onSuccess = { details ->
                    val suggestedStem = UrlAndFormatUtils.sanitizeFileName(
                        UrlAndFormatUtils.stripFileExtension(details.displayName)
                    )
                    val defaultFormat = if (details.mimeType.startsWith("audio/", ignoreCase = true)) {
                        OutputFormat.MP3
                    } else {
                        OutputFormat.MP3
                    }
                    _converterState.update {
                        it.copy(
                            isInspecting = false,
                            selectedFile = details,
                            customOutputName = suggestedStem,
                            targetFormat = defaultFormat,
                            error = null
                        )
                    }
                },
                onFailure = { err ->
                    _converterState.update {
                        it.copy(
                            isInspecting = false,
                            selectedFile = null,
                            error = err.message ?: "Failed to inspect selected file."
                        )
                    }
                }
            )
        }
    }

    fun setConverterFormat(format: OutputFormat) {
        _converterState.update { it.copy(targetFormat = format) }
    }

    fun setConverterBitrate(bitrate: AudioBitrate) {
        _converterState.update { it.copy(targetBitrate = bitrate) }
    }

    fun updateConverterOutputName(name: String) {
        _converterState.update { it.copy(customOutputName = name) }
    }

    fun clearSelectedLocalFile() {
        _converterState.update { ConverterUiState() }
    }

    fun startLocalConversion() {
        val state = _converterState.value
        val file = state.selectedFile ?: run {
            _converterState.update { it.copy(error = "Pick a video or audio file first.") }
            return
        }
        val stem = state.customOutputName.ifBlank {
            UrlAndFormatUtils.stripFileExtension(file.displayName)
        }

        viewModelScope.launch {
            queueManager.enqueueLocalConversion(
                sourceUriString = file.uriString,
                outputTitleStem = stem,
                outputFormat = state.targetFormat,
                audioBitrate = state.targetBitrate
            )
            _messages.tryEmit("Conversion added to queue")
            _selectedTab.value = MainTab.QUEUE
        }
    }

    fun setQueueFilter(filter: QueueFilter) {
        _queueFilter.value = filter
    }

    fun cancelTask(taskId: String) {
        queueManager.cancelTask(taskId)
    }

    fun retryTask(taskId: String) {
        queueManager.retryTask(taskId)
        _messages.tryEmit("Task re-queued")
    }

    fun deleteTask(taskId: String) {
        queueManager.deleteTask(taskId)
    }

    fun clearFinishedTasks() {
        queueManager.clearFinishedTasks()
        _messages.tryEmit("Cleared finished items")
    }

    fun updateYtDlpEngine() {
        if (_isUpdatingEngine.value) return
        _isUpdatingEngine.value = true
        viewModelScope.launch {
            engineManager.updateYtDlp().fold(
                onSuccess = { msg -> _messages.tryEmit(msg) },
                onFailure = { err -> _messages.tryEmit(err.message ?: "Update failed") }
            )
            _isUpdatingEngine.value = false
        }
    }

    fun retryEngineInit() {
        viewModelScope.launch {
            engineManager.ensureInitialized().fold(
                onSuccess = { _messages.tryEmit("Media engine ready") },
                onFailure = { err -> _messages.tryEmit(err.message ?: "Initialization failed") }
            )
        }
    }
}
