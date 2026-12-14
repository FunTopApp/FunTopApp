package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

private data class Snowflake(
    val xFraction: Float,
    val yInitial: Float,
    val radiusDp: Float,
    val speedMultiplier: Float,
    val driftPhase: Float,
    val alpha: Float,
    val isGoldSparkle: Boolean
)

@Composable
fun NewYearSnowfallOverlay(
    modifier: Modifier = Modifier,
    flakeCount: Int = 18
) {
    val flakes = remember(flakeCount) {
        val rng = Random(2026)
        List(flakeCount) { index ->
            Snowflake(
                xFraction = rng.nextFloat(),
                yInitial = rng.nextFloat(),
                radiusDp = 1.4f + rng.nextFloat() * 2.2f,
                speedMultiplier = 0.8f + rng.nextFloat() * 0.9f,
                driftPhase = rng.nextFloat() * 6.28f,
                alpha = 0.30f + rng.nextFloat() * 0.40f,
                isGoldSparkle = index % 6 == 0
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "snowfall_loop")
    val timeLoop by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "snowfall_time"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                // Ensure GPU layer isolation to prevent invalidating underlying WebView
                clip = false
            }
    ) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val swayAmplitude = 12.dp.toPx()
        val timeSeconds = timeLoop * 24f

        flakes.forEach { flake ->
            val yProgress = (flake.yInitial + timeSeconds * (0.04f * flake.speedMultiplier)) % 1f
            val y = yProgress * height
            val sway = sin((timeSeconds * 1.2f + flake.driftPhase).toDouble()).toFloat() * swayAmplitude
            val x = ((flake.xFraction * width + sway) % width + width) % width

            val baseColor = if (flake.isGoldSparkle) {
                Color(0xFFFBBF24)
            } else {
                Color.White
            }

            drawCircle(
                color = baseColor.copy(alpha = flake.alpha),
                radius = flake.radiusDp.dp.toPx(),
                center = Offset(x = x, y = y)
            )
        }
    }
}
