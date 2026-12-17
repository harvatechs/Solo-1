package com.solostudio.enhancer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solostudio.enhancer.model.AudioSession
import com.solostudio.enhancer.model.ChannelMode
import com.solostudio.enhancer.model.EnhancementParams
import com.solostudio.enhancer.model.EnhancementVariant
import com.solostudio.enhancer.model.MasteringProfile
import com.solostudio.enhancer.model.ProcessingProgress
import com.solostudio.enhancer.ui.components.VoiceWaveProgressCard
import com.solostudio.enhancer.ui.components.WaveformAbDeck
import com.solostudio.enhancer.ui.theme.LocalSoloExtendedColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    params: EnhancementParams,
    onParamsChange: (EnhancementParams) -> Unit,
    pendingFileName: String?,
    onPickFile: () -> Unit,
    isRecording: Boolean,
    micLevel: Float,
    micElapsedSec: Int,
    onToggleRecord: () -> Unit,
    onRunEnhancement: () -> Unit,
    progress: ProcessingProgress,
    sessions: List<AudioSession>,
    activeSession: AudioSession?,
    isPlaying: Boolean,
    abMode: String,
    positionMs: Int,
    durationMs: Int,
    onSelectSession: (AudioSession) -> Unit,
    onTogglePlay: () -> Unit,
    onSwitchAbMode: (String) -> Unit,
    onSeekMs: (Int) -> Unit,
    onToggleSessionActive: (String) -> Unit,
    onExportSession: (AudioSession) -> Unit,
    onDeleteSession: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalSoloExtendedColors.current
    val avgRtf = if (sessions.isEmpty()) "—" else String.format(Locale.US, "%.1fx", sessions.map { it.realtimeFactor }.average())
    val targetLabel = when (params.profile) {
        MasteringProfile.INTIMATE -> "-16.0 LUFS"
        MasteringProfile.PRESENCE -> "-14.0 LUFS"
        MasteringProfile.CINEMA -> "-23.0 LUFS"
        MasteringProfile.CUSTOM -> String.format(Locale.US, "%.1f LUFS", params.customLufs)
        MasteringProfile.DISABLED -> "Bypass"
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Studio Banner
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Studio-clean speech, processed on device.",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "48 kHz TFLite XNNPACK enhancement with ITU-R BS.1770-4 loudness mastering and zero cloud upload.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onPickFile,
                            enabled = !progress.active && !isRecording
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload Audio")
                        }
                        if (!isRecording) {
                            FilledTonalButton(
                                onClick = onToggleRecord,
                                enabled = !progress.active
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Record Mic")
                            }
                        } else {
                            Button(
                                onClick = onToggleRecord,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Stop (${micElapsedSec}s)")
                            }
                        }
                    }
                    if (isRecording) {
                        LinearProgressIndicator(
                            progress = { micLevel },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MaterialTheme.colorScheme.error,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    }
                }
            }
        }

        // Bold 2x2 Color-Blocked Overview Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Overview",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OverviewTile(
                        title = avgRtf,
                        caption = "Avg Speed",
                        icon = Icons.Rounded.Speed,
                        bg = ext.amberBg,
                        fg = ext.amberFg,
                        modifier = Modifier.weight(1f)
                    )
                    OverviewTile(
                        title = targetLabel,
                        caption = "Target LUFS",
                        icon = Icons.Rounded.VolumeUp,
                        bg = ext.primaryTileBg,
                        fg = ext.primaryTileFg,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OverviewTile(
                        title = String.format(Locale.US, "%.1f dBFS", params.truePeakDbfs),
                        caption = "Peak Ceiling",
                        icon = Icons.Rounded.GraphicEq,
                        bg = ext.coralBg,
                        fg = ext.coralFg,
                        modifier = Modifier.weight(1f)
                    )
                    OverviewTile(
                        title = sessions.size.toString(),
                        caption = "Sessions",
                        icon = Icons.Rounded.AutoAwesome,
                        bg = ext.lavenderBg,
                        fg = ext.lavenderFg,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Voice-Wave Progress Bar while enhancing
        if (progress.active) {
            item {
                VoiceWaveProgressCard(progress = progress)
            }
        }

        // Active A/B Waveform Deck
        if (activeSession != null) {
            item {
                WaveformAbDeck(
                    session = activeSession,
                    isPlaying = isPlaying,
                    mode = abMode,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    onTogglePlay = onTogglePlay,
                    onSwitchMode = onSwitchAbMode,
                    onSeekMs = onSeekMs,
                    onExport = onExportSession
                )
            }
        }

        // Processing Chain Controls
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Processing Chain", style = MaterialTheme.typography.titleMedium)

                    if (pendingFileName != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Text(
                                text = "Selected: $pendingFileName",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text("Acoustic Model", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        EnhancementVariant.entries.forEachIndexed { idx, variant ->
                            SegmentedButton(
                                selected = params.variant == variant,
                                onClick = { onParamsChange(params.copy(variant = variant)) },
                                shape = SegmentedButtonDefaults.itemShape(idx, EnhancementVariant.entries.size)
                            ) {
                                Text(variant.label)
                            }
                        }
                    }

                    Text("Mastering Profile", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MasteringProfile.entries.forEach { prof ->
                            FilterChip(
                                selected = params.profile == prof,
                                onClick = { onParamsChange(params.copy(profile = prof)) },
                                label = { Text(prof.label) }
                            )
                        }
                    }

                    if (params.profile == MasteringProfile.CUSTOM) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Custom Loudness", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    String.format(Locale.US, "%.1f LUFS", params.customLufs),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace)
                                )
                            }
                            Slider(
                                value = params.customLufs,
                                onValueChange = { onParamsChange(params.copy(customLufs = it)) },
                                valueRange = -30f..-8f
                            )
                        }
                    }

                    if (params.profile != MasteringProfile.DISABLED) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("True-Peak Ceiling", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    String.format(Locale.US, "%.1f dBFS", params.truePeakDbfs),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace)
                                )
                            }
                            Slider(
                                value = params.truePeakDbfs,
                                onValueChange = { onParamsChange(params.copy(truePeakDbfs = it)) },
                                valueRange = -3.0f..-0.1f
                            )
                        }
                    }

                    Text("Channel Mode", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ChannelMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = params.channelMode == mode,
                                onClick = { onParamsChange(params.copy(channelMode = mode)) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ChannelMode.entries.size)
                            ) {
                                Text(mode.label)
                            }
                        }
                    }

                    Button(
                        onClick = onRunEnhancement,
                        enabled = pendingFileName != null && !progress.active && !isRecording,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (progress.active) "Enhancing Audio..."
                            else if (pendingFileName != null) "Run Solo-1 Enhancement"
                            else "Select or Record Audio First"
                        )
                    }
                }
            }
        }

        // Recent Sessions
        item {
            Text(
                text = "Recent Sessions",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (sessions.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        text = "No enhanced sessions yet. Upload an audio file or record from your microphone above.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(sessions, key = { it.id }) { session ->
                val selected = activeSession?.id == session.id
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSession(session) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (session.variant == EnhancementVariant.DIRECT) ext.amberBg
                                    else MaterialTheme.colorScheme.primaryContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = session.variant.label.take(3).uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (session.variant == EnhancementVariant.DIRECT) ext.amberFg
                                else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.filename,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.1fs · %.1f LUFS · %.1fx RT",
                                    session.durationSec,
                                    session.outputLufs,
                                    session.realtimeFactor
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = session.active,
                            onCheckedChange = { onToggleSessionActive(session.id) }
                        )

                        IconButton(onClick = { onExportSession(session) }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Export ${session.filename}")
                        }
                        IconButton(onClick = { onDeleteSession(session.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${session.filename}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewTile(
    title: String,
    caption: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = fg.copy(alpha = 0.88f),
                    maxLines = 1
                )
            }
        }
    }
}
