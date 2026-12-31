package org.prairieserver.prairie.common.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.prairieserver.prairie.common.R
import org.prairieserver.prairie.common.ui.marquee.MarqueeColors
import org.prairieserver.prairie.common.ui.marquee.rememberReduceMotion

/**
 * Prairie's loading animation: the app icon with its play mark rising over the
 * hills like the sun. The web app draws the same art on the same timeline.
 *
 * It fades in after a short delay, so a fast load never flashes it. With
 * animations off it is a still icon above the word "Loading".
 */
@Composable
fun RisingSunLoading(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(APPEAR_DELAY_MILLIS)
        appear.animateTo(1f, tween(APPEAR_MILLIS))
    }
    Column(
        modifier = modifier.graphicsLayer { alpha = appear.value },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (rememberReduceMotion()) {
            RisingSunIcon(size, progress = { AT_REST })
            BasicText(
                text = stringResource(R.string.common_loading),
                style = TextStyle(color = MarqueeColors.InkSecondary, fontSize = 14.sp),
            )
        } else {
            val description = stringResource(R.string.common_loading)
            RisingSunIcon(
                size = size,
                progress = rememberSunProgress(),
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
}

/**
 * The cold-start splash: the same animation on black. [onPlaybackComplete] runs
 * once, when the sun has risen and rested; the animation then keeps looping
 * for as long as the caller still shows it.
 */
@Composable
fun StartupSplash(
    onPlaybackComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val currentOnPlaybackComplete by rememberUpdatedState(onPlaybackComplete)
    LaunchedEffect(Unit) {
        delay(if (reduceMotion) SPLASH_STILL_MILLIS else SPLASH_MILLIS)
        currentOnPlaybackComplete()
    }
    val description = stringResource(R.string.common_loading)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        RisingSunIcon(
            size = 120.dp,
            progress = if (reduceMotion) { { AT_REST } } else rememberSunProgress(),
        )
    }
}

/** Runs 0 to 1 over one sunrise, forever. */
@Composable
private fun rememberSunProgress(): () -> Float {
    val progress = rememberInfiniteTransition(label = "sunrise").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(CYCLE_MILLIS, easing = LinearEasing)),
        label = "sunriseProgress",
    )
    return { progress.value }
}

/** The icon at [progress] through a sunrise, read while drawing so it never recomposes. */
@Composable
private fun RisingSunIcon(
    size: Dp,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier.size(size).drawWithCache {
            val play = PathParser().parsePathString(PLAY_PATH).toPath()
            val hills = PathParser().parsePathString(HILLS_PATH).toPath()
            val outline = Path().apply {
                addRoundRect(RoundRect(0f, 0f, ART_SIZE, ART_SIZE, CornerRadius(ART_SIZE * 0.2f)))
            }
            val sky = Brush.verticalGradient(
                0f to Color(0xFF9FC6E3),
                0.2f to Color(0xFFB5C7CF),
                0.36f to Color(0xFFD8C09A),
                0.5f to Color(0xFFF4B058),
                0.66f to Color(0xFFFFA420),
                startY = 0f,
                endY = ART_SIZE,
            )
            val artScale = this.size.minDimension / ART_SIZE
            onDrawBehind {
                val now = progress()
                scale(artScale, pivot = Offset.Zero) {
                    clipPath(outline) {
                        drawRect(sky, size = Size(ART_SIZE, ART_SIZE))
                        translate(top = sunDrop(now)) {
                            drawPath(play, Color.White, alpha = 0.72f * sunAlpha(now))
                        }
                        drawPath(hills, Color(0xFF0A605D))
                    }
                }
            }
        },
    )
}

/** How far below its resting place the sun sits: hidden at 0, up by [RISEN]. */
private fun sunDrop(progress: Float): Float =
    SUN_DROP * (1f - SunEasing.transform((progress / RISEN).coerceIn(0f, 1f)))

/** Full until [FADE_START], then out by the end of the cycle. */
private fun sunAlpha(progress: Float): Float =
    1f - SunEasing.transform(((progress - FADE_START) / (1f - FADE_START)).coerceIn(0f, 1f))

private val SunEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val CYCLE_MILLIS = 2_400
private const val APPEAR_DELAY_MILLIS = 180L
private const val APPEAR_MILLIS = 300
private const val SPLASH_MILLIS = 1_800L
private const val SPLASH_STILL_MILLIS = 1_000L
private const val RISEN = 0.5f
private const val FADE_START = 0.78f
private const val AT_REST = RISEN

private const val ART_SIZE = 1024f
private const val SUN_DROP = 270f
private const val PLAY_PATH =
    "M430,448a18,18 0 0,1 28,-15L606,536a19,19 0 0,1 0,32L458,671a18,18 0 0,1 -28,-15Z"
private const val HILLS_PATH =
    "M0,686C110,645 210,619 308,619C380,619 435,636 486,650C600,636 650,662 758,707C860,680 910,690 1024,727V1024H0Z"
