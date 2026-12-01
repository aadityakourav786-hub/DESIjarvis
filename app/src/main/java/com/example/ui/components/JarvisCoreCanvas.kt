package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.CoreAnimationState
import com.example.ui.theme.AmberGuard
import com.example.ui.theme.AzurePulse
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisCoreCanvas(
    state: CoreAnimationState,
    rmsLevel: Float,
    isOnline: Boolean,
    onCoreTap: () -> Unit,
    modifier: Modifier = Modifier,
    coreSize: Dp = 184.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_core")

    val slowRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slow_rotation"
    )

    val fastRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fast_rotation"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val smoothRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 400f),
        label = "rms_spring"
    )

    val primaryGlow = when (state) {
        CoreAnimationState.IDLE -> if (isOnline) ElectricCyan else AmberGuard
        CoreAnimationState.WAKE_STANDBY -> EmeraldOnline
        CoreAnimationState.LISTENING -> ElectricCyan
        CoreAnimationState.THINKING -> AzurePulse
        CoreAnimationState.SPEAKING -> CyanSoft
    }

    val secondaryAccent = when (state) {
        CoreAnimationState.THINKING -> ElectricCyan
        CoreAnimationState.LISTENING -> EmeraldOnline
        CoreAnimationState.WAKE_STANDBY -> ElectricCyan
        else -> AzurePulse
    }

    val statusLabel = when (state) {
        CoreAnimationState.IDLE -> if (isOnline) "CORE READY · TAP TO SPEAK" else "OFFLINE CORE READY"
        CoreAnimationState.WAKE_STANDBY -> "LISTENING: \"HELLO RADHE RADHE BHAI\""
        CoreAnimationState.LISTENING -> "VOICE LISTENING…"
        CoreAnimationState.THINKING -> "AI THINKING…"
        CoreAnimationState.SPEAKING -> "DESI JARVIS SPEAKING"
    }

    val coreCd = stringResource(R.string.cd_jarvis_core)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(coreSize)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCoreTap
                )
                .semantics { contentDescription = coreCd },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension / 2f

                // Outer radial halo
                val haloRadius = maxRadius * (0.85f + smoothRms * 0.15f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = if (state == CoreAnimationState.IDLE) 0.16f else 0.34f),
                            secondaryAccent.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = haloRadius
                    ),
                    radius = haloRadius,
                    center = center
                )

                // Outer segmented HUD ring
                val outerRingRadius = maxRadius * 0.86f
                val outerAngle = if (state == CoreAnimationState.THINKING) fastRotation else slowRotation
                val segmentCount = 12
                val sweep = 18f
                for (i in 0 until segmentCount) {
                    drawArc(
                        color = primaryGlow.copy(alpha = if (i % 2 == 0) 0.78f else 0.25f),
                        startAngle = outerAngle + i * (360f / segmentCount),
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(center.x - outerRingRadius, center.y - outerRingRadius),
                        size = Size(outerRingRadius * 2, outerRingRadius * 2),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Counter-rotating dual tech arcs
                val midRadius = maxRadius * 0.69f
                val midAngle = if (state == CoreAnimationState.THINKING) -fastRotation * 1.4f else fastRotation
                drawArc(
                    color = secondaryAccent.copy(alpha = 0.9f),
                    startAngle = midAngle,
                    sweepAngle = 115f,
                    useCenter = false,
                    topLeft = Offset(center.x - midRadius, center.y - midRadius),
                    size = Size(midRadius * 2, midRadius * 2),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = primaryGlow.copy(alpha = 0.85f),
                    startAngle = midAngle + 180f,
                    sweepAngle = 115f,
                    useCenter = false,
                    topLeft = Offset(center.x - midRadius, center.y - midRadius),
                    size = Size(midRadius * 2, midRadius * 2),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Reactive audio bars when listening or speaking
                if (state == CoreAnimationState.LISTENING || state == CoreAnimationState.SPEAKING) {
                    val bars = 24
                    val baseR = maxRadius * 0.54f
                    val amp = if (state == CoreAnimationState.LISTENING) {
                        (0.08f + smoothRms * 0.24f) * maxRadius
                    } else {
                        (0.08f + (pulseScale - 0.92f) * 0.9f) * maxRadius
                    }
                    for (i in 0 until bars) {
                        val theta = Math.toRadians((i * (360.0 / bars)) + slowRotation * 0.4)
                        val waveFactor = 0.55f + 0.45f * sin(i * 1.7 + pulseScale * 8f).toFloat()
                        val rStart = baseR
                        val rEnd = baseR + amp * waveFactor
                        drawLine(
                            color = primaryGlow.copy(alpha = 0.85f),
                            start = Offset(
                                center.x + (rStart * cos(theta)).toFloat(),
                                center.y + (rStart * sin(theta)).toFloat()
                            ),
                            end = Offset(
                                center.x + (rEnd * cos(theta)).toFloat(),
                                center.y + (rEnd * sin(theta)).toFloat()
                            ),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Inner pulsing core orb
                val innerRadius = maxRadius * 0.38f * when (state) {
                    CoreAnimationState.LISTENING -> 0.95f + smoothRms * 0.22f
                    CoreAnimationState.THINKING, CoreAnimationState.SPEAKING -> pulseScale
                    else -> 0.96f + (pulseScale - 0.92f) * 0.4f
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.88f),
                            primaryGlow.copy(alpha = 0.72f),
                            secondaryAccent.copy(alpha = 0.30f)
                        ),
                        center = center,
                        radius = innerRadius
                    ),
                    radius = innerRadius,
                    center = center
                )
                drawCircle(
                    color = primaryGlow,
                    radius = innerRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            Icon(
                imageVector = when (state) {
                    CoreAnimationState.LISTENING -> Icons.Rounded.GraphicEq
                    CoreAnimationState.THINKING -> Icons.Rounded.Psychology
                    CoreAnimationState.SPEAKING -> Icons.Rounded.GraphicEq
                    CoreAnimationState.WAKE_STANDBY -> Icons.Rounded.Hearing
                    CoreAnimationState.IDLE -> Icons.Rounded.Mic
                },
                contentDescription = null,
                tint = Color(0xFF041020),
                modifier = Modifier.size(30.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = statusLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = primaryGlow
        )
    }
}
