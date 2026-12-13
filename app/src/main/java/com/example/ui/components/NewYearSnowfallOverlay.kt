package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

private data class Snowflake(
    val xFraction: Float,
    val yInitial: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val driftPhase: Float,
    val alpha: Float,
    val isGoldSparkle: Boolean
)

@Composable
fun NewYearSnowfallOverlay(
    modifier: Modifier = Modifier,
    flakeCount: Int = 34
) {
    val flakes = remember(flakeCount) {
        val rng = Random(2026)
        List(flakeCount) { index ->
            Snowflake(
                xFraction = rng.nextFloat(),
                yInitial = rng.nextFloat(),
                radiusDp = 1.6f + rng.nextFloat() * 2.6f,
                speedFactor = 0.032f + rng.nextFloat() * 0.055f,
                driftPhase = rng.nextFloat() * 6.28f,
                alpha = 0.35f + rng.nextFloat() * 0.45f,
                isGoldSparkle = index % 7 == 0
            )
        }
    }

    var elapsedSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                elapsedSeconds = (frameNanos - startNanos) / 1_000_000_000f
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val swayAmplitude = 14.dp.toPx()
        flakes.forEach { flake ->
            val yProgress = (flake.yInitial + elapsedSeconds * flake.speedFactor) % 1f
            val y = yProgress * height
            val sway = sin((elapsedSeconds * 1.4f + flake.driftPhase).toDouble()).toFloat() * swayAmplitude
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
