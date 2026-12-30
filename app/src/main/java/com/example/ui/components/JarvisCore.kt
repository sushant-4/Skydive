package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.CoreState
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSpeaking
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisCoreOrb(
    coreState: CoreState,
    audioLevel: Float = 0f,
    reducedMotion: Boolean = false,
    size: Dp = 188.dp,
    modifier: Modifier = Modifier
) {
    val primaryAccent = MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary

    val targetColor = when (coreState) {
        CoreState.IDLE -> primaryAccent
        CoreState.LISTENING -> StatusInfo
        CoreState.THINKING -> secondaryAccent
        CoreState.SPEAKING -> StatusSpeaking
        CoreState.EXECUTING -> StatusWarning
        CoreState.SUCCESS -> StatusSuccess
        CoreState.ERROR -> StatusError
    }

    val coreColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 320),
        label = "core_color"
    )

    val transition = rememberInfiniteTransition(label = "jarvis_core_motion")
    val rotationSlow by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (reducedMotion) 0f else 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rot_slow"
    )
    val rotationFast by transition.animateFloat(
        initialValue = 360f,
        targetValue = if (reducedMotion) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (coreState) {
                    CoreState.THINKING, CoreState.EXECUTING -> 4200
                    CoreState.LISTENING, CoreState.SPEAKING -> 6000
                    else -> 11000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "rot_fast"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = if (reducedMotion) 0.96f else 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (coreState) {
                    CoreState.LISTENING, CoreState.SPEAKING -> 700
                    CoreState.THINKING -> 1000
                    else -> 2200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val audioBoost = audioLevel.coerceIn(0f, 1f) * 0.16f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "JARVIS X Core: ${coreState.label}" }
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f
            val effPulse = (pulse + audioBoost).coerceIn(0.8f, 1.25f)

            // Soft radial ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.30f),
                        secondaryAccent.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * effPulse.coerceAtMost(1.0f)
                ),
                radius = maxR,
                center = center
            )

            // Outer calibrated tick ring
            rotate(degrees = rotationSlow, pivot = center) {
                val tickRadius = maxR * 0.84f
                for (i in 0 until 24) {
                    val angle = Math.toRadians((i * 15).toDouble())
                    val isMajor = i % 3 == 0
                    val inner = tickRadius - if (isMajor) 10.dp.toPx() else 5.dp.toPx()
                    val start = Offset(
                        center.x + (cos(angle) * inner).toFloat(),
                        center.y + (sin(angle) * inner).toFloat()
                    )
                    val end = Offset(
                        center.x + (cos(angle) * tickRadius).toFloat(),
                        center.y + (sin(angle) * tickRadius).toFloat()
                    )
                    drawLine(
                        color = coreColor.copy(alpha = if (isMajor) 0.55f else 0.22f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Segmented orbital arcs
            rotate(degrees = rotationFast, pivot = center) {
                val arcR = maxR * 0.70f
                val arcSize = Size(arcR * 2f, arcR * 2f)
                val topLeft = Offset(center.x - arcR, center.y - arcR)
                drawArc(
                    color = coreColor.copy(alpha = 0.85f),
                    startAngle = 0f,
                    sweepAngle = 92f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = secondaryAccent.copy(alpha = 0.65f),
                    startAngle = 140f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = coreColor.copy(alpha = 0.55f),
                    startAngle = 250f,
                    sweepAngle = 68f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Inner precision ring
            drawCircle(
                color = coreColor.copy(alpha = 0.35f),
                radius = maxR * 0.54f,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )

            // Reactive energy nucleus
            val nucleusR = maxR * 0.36f * effPulse.coerceAtMost(1.12f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.85f),
                        coreColor.copy(alpha = 0.75f),
                        secondaryAccent.copy(alpha = 0.25f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = nucleusR * 1.4f
                ),
                radius = nucleusR * 1.3f,
                center = center
            )

            drawCircle(
                color = coreColor.copy(alpha = 0.90f),
                radius = maxR * 0.20f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(size * 0.02f))
            Text(
                text = "JX",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.92f)
            )
        }
    }
}
