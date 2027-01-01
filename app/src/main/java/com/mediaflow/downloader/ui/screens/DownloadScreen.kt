package com.mediaflow.downloader.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mediaflow.downloader.domain.AudioBitrate
import com.mediaflow.downloader.domain.MediaMode
import com.mediaflow.downloader.domain.MediaPreview
import com.mediaflow.downloader.domain.OutputFormat
import com.mediaflow.downloader.domain.UrlAndFormatUtils
import com.mediaflow.downloader.domain.VideoQuality
import com.mediaflow.downloader.ui.DownloadUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DownloadScreen(
    state: DownloadUiState,
    onUrlChange: (String) -> Unit,
    onClearUrl: () -> Unit,
    onFetchPreview: () -> Unit,
    onModeChange: (MediaMode) -> Unit,
    onVideoQualityChange: (VideoQuality) -> Unit,
    onAudioFormatChange: (OutputFormat) -> Unit,
    onAudioBitrateChange: (AudioBitrate) -> Unit,
    onEnqueueDownload: () -> Unit,
    onOpenBatchSheet: () -> Unit,
    onDismissBatchSheet: () -> Unit,
    onBatchInputChange: (String) -> Unit,
    onBatchModeChange: (MediaMode) -> Unit,
    onBatchVideoQualityChange: (VideoQuality) -> Unit,
    onBatchAudioFormatChange: (OutputFormat) -> Unit,
    onBatchAudioBitrateChange: (AudioBitrate) -> Unit,
    onSubmitBatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header banner
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Paste Media Link",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Supports YouTube, social clips & direct web videos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenBatchSheet,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Batch")
                    }
                }

                OutlinedTextField(
                    value = state.urlInput,
                    onValueChange = onUrlChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("https://...") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.urlInput.isNotEmpty()) {
                                IconButton(onClick = onClearUrl) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear URL")
                                }
                            } else {
                                IconButton(onClick = {
                                    readClipboardText(context)?.let { clip ->
                                        val extracted = UrlAndFormatUtils.extractFirstUrl(clip) ?: clip
                                        onUrlChange(extracted)
                                    }
                                }) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste URL")
                                }
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onFetchPreview,
                        enabled = !state.isFetchingPreview && state.urlInput.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (state.isFetchingPreview) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Inspecting...")
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Preview Link")
                        }
                    }

                    OutlinedButton(
                        onClick = onEnqueueDownload,
                        enabled = state.urlInput.isNotBlank() && !state.isFetchingPreview,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Quick")
                    }
                }

                AnimatedVisibility(visible = state.previewError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.previewError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // URL Preview card
        AnimatedVisibility(visible = state.preview != null) {
            state.preview?.let { preview ->
                MediaPreviewCard(preview = preview)
            }
        }

        // Format & Quality selector card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Output Settings",
                    style = MaterialTheme.typography.titleMedium
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MediaMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index, MediaMode.entries.size),
                            selected = state.mode == mode,
                            onClick = { onModeChange(mode) },
                            icon = {
                                Icon(
                                    imageVector = if (mode == MediaMode.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Audiotrack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        ) {
                            Text(if (mode == MediaMode.VIDEO) "Video (MP4)" else "Audio Only")
                        }
                    }
                }

                if (state.mode == MediaMode.VIDEO) {
                    Text(
                        text = "Video Quality",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoQuality.entries.forEach { quality ->
                            val estimatedBytes = quality.maxHeight?.let {
                                state.preview?.estimatedSizesByHeight?.get(it)
                            }
                            val chipLabel = if (estimatedBytes != null && estimatedBytes > 0L) {
                                "${quality.shortLabel} • ~${UrlAndFormatUtils.formatBytes(estimatedBytes)}"
                            } else {
                                quality.label
                            }
                            FilterChip(
                                selected = state.videoQuality == quality,
                                onClick = { onVideoQualityChange(quality) },
                                label = { Text(chipLabel, maxLines = 1) }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Audio Format",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(OutputFormat.MP3, OutputFormat.M4A, OutputFormat.WAV).forEach { format ->
                            FilterChip(
                                selected = state.audioFormat == format,
                                onClick = { onAudioFormatChange(format) },
                                label = { Text(format.displayName) }
                            )
                        }
                    }

                    if (state.audioFormat.supportsBitrate) {
                        Text(
                            text = "Bitrate",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioBitrate.entries.forEach { bitrate ->
                                FilterChip(
                                    selected = state.audioBitrate == bitrate,
                                    onClick = { onAudioBitrateChange(bitrate) },
                                    label = { Text(bitrate.label) }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "WAV exports uncompressed 16-bit 44.1 kHz stereo PCM audio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    state.preview?.bestAudioSizeBytes?.let { sizeBytes ->
                        Text(
                            text = "Source audio stream size: ~${UrlAndFormatUtils.formatBytes(sizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Button(
                    onClick = onEnqueueDownload,
                    enabled = state.urlInput.isNotBlank() && !state.isFetchingPreview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.mode == MediaMode.VIDEO) {
                            "Add ${state.videoQuality.shortLabel} MP4 to Queue"
                        } else {
                            "Add ${state.audioFormat.displayName} Audio to Queue"
                        }
                    )
                }
            }
        }

        // Tip card
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Tip: Share any video link directly from YouTube or your browser to MediaFlow using the Android Share menu.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (state.showBatchSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val detectedUrls = UrlAndFormatUtils.extractBatchUrls(state.batchInput)

        ModalBottomSheet(
            onDismissRequest = onDismissBatchSheet,
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Batch Download Queue",
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(onClick = {
                        readClipboardText(context)?.let { clip ->
                            val merged = if (state.batchInput.isBlank()) clip else "${state.batchInput}\n$clip"
                            onBatchInputChange(merged)
                        }
                    }) {
                        Text("Paste")
                    }
                }

                Text(
                    text = "Paste multiple links (one per line). Valid URLs detected: ${detectedUrls.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = state.batchInput,
                    onValueChange = onBatchInputChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    placeholder = { Text("https://example.com/video1\nhttps://example.com/video2") },
                    shape = RoundedCornerShape(14.dp)
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MediaMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index, MediaMode.entries.size),
                            selected = state.batchMode == mode,
                            onClick = { onBatchModeChange(mode) }
                        ) {
                            Text(if (mode == MediaMode.VIDEO) "Video MP4" else "Audio Only")
                        }
                    }
                }

                if (state.batchMode == MediaMode.VIDEO) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoQuality.entries.forEach { q ->
                            FilterChip(
                                selected = state.batchVideoQuality == q,
                                onClick = { onBatchVideoQualityChange(q) },
                                label = { Text(q.shortLabel) }
                            )
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(OutputFormat.MP3, OutputFormat.M4A, OutputFormat.WAV).forEach { fmt ->
                            FilterChip(
                                selected = state.batchAudioFormat == fmt,
                                onClick = { onBatchAudioFormatChange(fmt) },
                                label = { Text(fmt.displayName) }
                            )
                        }
                    }
                    if (state.batchAudioFormat.supportsBitrate) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioBitrate.entries.forEach { br ->
                                FilterChip(
                                    selected = state.batchAudioBitrate == br,
                                    onClick = { onBatchAudioBitrateChange(br) },
                                    label = { Text(br.label) }
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onSubmitBatch,
                    enabled = detectedUrls.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Queue ${detectedUrls.size} Link${if (detectedUrls.size == 1) "" else "s"}")
                }
            }
        }
    }
}

@Composable
private fun MediaPreviewCard(preview: MediaPreview) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (!preview.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = preview.thumbnailUrl,
                        contentDescription = preview.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Extractor badge
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = preview.extractor,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Duration chip
                if (preview.durationSeconds > 0) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = UrlAndFormatUtils.formatDuration(preview.durationSeconds.toLong()),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = preview.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = preview.uploader,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (preview.availableHeights.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Max ${preview.availableHeights.first()}p",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return null
    val clip: ClipData = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
}
