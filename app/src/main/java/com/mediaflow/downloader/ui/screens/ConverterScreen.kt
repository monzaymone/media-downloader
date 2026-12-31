package com.mediaflow.downloader.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediaflow.downloader.domain.AudioBitrate
import com.mediaflow.downloader.domain.OutputFormat
import com.mediaflow.downloader.domain.UrlAndFormatUtils
import com.mediaflow.downloader.ui.ConverterUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConverterScreen(
    state: ConverterUiState,
    onFilePicked: (Uri) -> Unit,
    onClearFile: () -> Unit,
    onFormatChange: (OutputFormat) -> Unit,
    onBitrateChange: (AudioBitrate) -> Unit,
    onOutputNameChange: (String) -> Unit,
    onStartConversion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Non-persistable URI grants remain readable for the current session
            }
            onFilePicked(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Picker card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Transform,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .padding(14.dp)
                            .fillMaxSize()
                    )
                }

                Text(
                    text = "Offline Local Media Converter",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Convert videos or audio files directly on your device using bundled FFmpeg — no upload needed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("video/*", "audio/*")) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (state.selectedFile == null) "Select Video or Audio File" else "Choose Another File")
                }

                if (state.isInspecting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Reading file metadata...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                AnimatedVisibility(visible = state.error != null) {
                    Text(
                        text = state.error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Selected file details
        AnimatedVisibility(visible = state.selectedFile != null) {
            state.selectedFile?.let { file ->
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = if (file.mimeType.startsWith("video/")) {
                                        Icons.Rounded.VideoFile
                                    } else {
                                        Icons.Rounded.AudioFile
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val durationText = if (file.durationMs > 0L) {
                                    " • ${UrlAndFormatUtils.formatDuration(file.durationMs / 1000L)}"
                                } else {
                                    ""
                                }
                                Text(
                                    text = "${UrlAndFormatUtils.formatBytes(file.sizeBytes)}$durationText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = onClearFile) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove file")
                            }
                        }

                        Text(
                            text = "Target Format",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                OutputFormat.MP3,
                                OutputFormat.M4A,
                                OutputFormat.WAV,
                                OutputFormat.MP4
                            ).forEach { format ->
                                val subtitle = when (format) {
                                    OutputFormat.MP3 -> "MP3 (Audio)"
                                    OutputFormat.M4A -> "M4A (AAC)"
                                    OutputFormat.WAV -> "WAV (PCM)"
                                    OutputFormat.MP4 -> "MP4 (H.264)"
                                }
                                FilterChip(
                                    selected = state.targetFormat == format,
                                    onClick = { onFormatChange(format) },
                                    label = { Text(subtitle) }
                                )
                            }
                        }

                        if (state.targetFormat.supportsBitrate) {
                            Text(
                                text = "Audio Bitrate",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AudioBitrate.entries.forEach { bitrate ->
                                    FilterChip(
                                        selected = state.targetBitrate == bitrate,
                                        onClick = { onBitrateChange(bitrate) },
                                        label = { Text(bitrate.label) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = state.customOutputName,
                            onValueChange = onOutputNameChange,
                            label = { Text("Output file name") },
                            suffix = { Text(".${state.targetFormat.extension}") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = onStartConversion,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Transform, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Convert to ${state.targetFormat.displayName} & Save")
                        }
                    }
                }
            }
        }

        // Format summary guide
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Codec Reference",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "• MP3: libmp3lame (universal audio compatibility)\n• M4A: AAC with faststart (smaller file, high quality)\n• WAV: 16-bit 44.1 kHz PCM (lossless editing format)\n• MP4: H.264 + AAC yuv420p (universal video playback)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
