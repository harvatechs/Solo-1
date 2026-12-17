package com.solostudio.enhancer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solostudio.enhancer.model.AudioSession
import com.solostudio.enhancer.model.BatchQueueItem
import com.solostudio.enhancer.model.BatchStatus
import com.solostudio.enhancer.model.EnhancementParams
import com.solostudio.enhancer.model.ProcessingProgress
import com.solostudio.enhancer.ui.components.VoiceWaveProgressCard
import java.util.Locale

@Composable
fun BatchScreen(
    params: EnhancementParams,
    queue: List<BatchQueueItem>,
    progress: ProcessingProgress,
    onAddFiles: () -> Unit,
    onRunQueue: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onExportSession: (AudioSession) -> Unit,
    modifier: Modifier = Modifier
) {
    val queuedCount = queue.count { it.status == BatchStatus.QUEUED || it.status == BatchStatus.ERROR }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Batch Enhancement Queue", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Active chain: ${params.variant.label} · ${params.profile.label} · ${params.channelMode.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onAddFiles,
                            enabled = !progress.active,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Files")
                        }
                        Button(
                            onClick = onRunQueue,
                            enabled = !progress.active && queuedCount > 0,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Process ($queuedCount)")
                        }
                    }
                }
            }
        }

        if (progress.active) {
            item {
                VoiceWaveProgressCard(progress = progress)
            }
        }

        if (queue.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        "Tap Add Files to queue multiple WAV, MP3, M4A, or OGG recordings for on-device Solo-1 enhancement.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(queue, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.filename,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val detail = buildString {
                                append(item.status.name)
                                item.session?.let { s ->
                                    append(String.format(Locale.US, " · %.1f LUFS · %.1fx RT", s.outputLufs, s.realtimeFactor))
                                }
                                item.error?.let { err -> append(" · $err") }
                            }
                            Text(
                                detail,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = if (item.status == BatchStatus.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (item.session != null) {
                            IconButton(onClick = { onExportSession(item.session) }) {
                                Icon(Icons.Rounded.Download, contentDescription = "Export ${item.filename}")
                            }
                        }
                        IconButton(
                            onClick = { onRemoveItem(item.id) },
                            enabled = item.status != BatchStatus.PROCESSING
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove ${item.filename}")
                        }
                    }
                }
            }
        }
    }
}
