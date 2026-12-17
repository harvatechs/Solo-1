package com.solostudio.enhancer.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solostudio.enhancer.model.ProcessingProgress
import com.solostudio.enhancer.ui.theme.LocalSoloExtendedColors
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val BASE_WAVE_PATTERN = floatArrayOf(
    0.28f, 0.48f, 0.72f, 0.44f, 0.86f, 0.96f, 0.60f, 0.76f,
    0.92f, 0.50f, 0.66f, 0.98f, 0.78f, 0.54f, 0.88f, 0.68f,
    0.42f, 0.74f, 0.94f, 0.62f, 0.46f, 0.82f, 0.92f, 0.58f,
    0.72f, 0.88f, 0.52f, 0.68f, 0.84f, 0.46f, 0.62f, 0.34f
)

@Composable
fun VoiceWaveProgressCard(
    progress: ProcessingProgress,
    modifier: Modifier = Modifier
) {
    val ext = LocalSoloExtendedColors.current
    val transition = rememberInfiniteTransition(label = "voice_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enhancing ${progress.filename}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = progress.stage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.84f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${(progress.fraction * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            val activeColor = MaterialTheme.colorScheme.primary
            val headColor = ext.coralBg
            val trackColor = MaterialTheme.colorScheme.outlineVariant

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                val n = BASE_WAVE_PATTERN.size
                val slotW = size.width / n
                val barW = (slotW * 0.58f).coerceAtLeast(3f)
                val activeCount = (progress.fraction * n).roundToInt().coerceIn(1, n)

                for (i in 0 until n) {
                    val pulse = 0.78f + 0.22f * sin(phase + i * 0.45f)
                    val hFrac = (BASE_WAVE_PATTERN[i] * pulse).coerceIn(0.14f, 1f)
                    val barH = size.height * hFrac
                    val x = i * slotW + (slotW - barW) / 2f
                    val y = (size.height - barH) / 2f

                    val color = when {
                        i == activeCount - 1 -> headColor
                        i < activeCount -> activeColor
                        else -> trackColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
        }
    }
}
