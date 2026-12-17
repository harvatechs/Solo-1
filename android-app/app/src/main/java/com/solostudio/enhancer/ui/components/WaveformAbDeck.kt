package com.solostudio.enhancer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solostudio.enhancer.model.AudioSession
import java.util.Locale

private fun formatMs(ms: Int): String {
    val sec = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaveformAbDeck(
    session: AudioSession,
    isPlaying: Boolean,
    mode: String,
    positionMs: Int,
    durationMs: Int,
    onTogglePlay: () -> Unit,
    onSwitchMode: (String) -> Unit,
    onSeekMs: (Int) -> Unit,
    onExport: (AudioSession) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play"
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
                        text = "${formatMs(positionMs)} / ${formatMs(durationMs)} · 48 kHz · ${if (session.outputChannels == 2) "Stereo" else "Mono"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(onClick = { onExport(session) }) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Export", modifier = Modifier.padding(start = 6.dp))
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = mode == "original",
                    onClick = { onSwitchMode("original") },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Original")
                }
                SegmentedButton(
                    selected = mode == "enhanced",
                    onClick = { onSwitchMode("enhanced") },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Enhanced")
                }
            }

            val peaks = if (mode == "enhanced") session.outputPeaks else session.inputPeaks
            val activeColor = if (mode == "enhanced") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            val mutedColor = MaterialTheme.colorScheme.outlineVariant
            val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .pointerInput(session.id, durationMs) {
                        detectTapGestures { offset ->
                            if (durationMs > 0 && size.width > 0) {
                                val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                                onSeekMs((ratio * durationMs).toInt())
                            }
                        }
                    }
            ) {
                val n = peaks.size.coerceAtLeast(1)
                val slotW = size.width / n
                val barW = (slotW * 0.60f).coerceAtLeast(2f)
                for (i in 0 until n) {
                    val amp = peaks.getOrElse(i) { 0.08f }.coerceAtLeast(0.08f)
                    val barH = amp * size.height * 0.9f
                    val x = i * slotW + (slotW - barW) / 2f
                    val y = (size.height - barH) / 2f
                    drawRoundRect(
                        color = if (i.toFloat() / n <= progress) activeColor else mutedColor,
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryChip(
                    label = "LUFS",
                    value = String.format(Locale.US, "%.1f → %.1f", session.inputLufs, session.outputLufs),
                    modifier = Modifier.weight(1f)
                )
                TelemetryChip(
                    label = "True Peak",
                    value = String.format(Locale.US, "%.1f dBFS", session.outputTruePeakDbfs),
                    modifier = Modifier.weight(1f)
                )
                TelemetryChip(
                    label = "Speed",
                    value = String.format(Locale.US, "%.1fx RT", session.realtimeFactor),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
