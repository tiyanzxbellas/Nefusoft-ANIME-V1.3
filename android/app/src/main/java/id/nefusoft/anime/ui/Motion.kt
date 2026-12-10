package id.nefusoft.anime.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.State
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/*
 * Efek blur terikat scroll: HANYA saat sedang di-scroll, item di tepi layar blur & sedikit memudar; item tengah tajam.
 * Begitu scroll berhenti, semua kembali tajam. Blur hanya di Android 12+ (API 31); di bawahnya hanya memudar.
 */
enum class MotionAxis { Vertical, Horizontal }
val LocalMotionAxis = compositionLocalOf { MotionAxis.Vertical }
private val canBlur = android.os.Build.VERSION.SDK_INT >= 31
/** 0..1: naik cepat saat sedang di-scroll, turun halus ke 0 saat berhenti (diam = semua tajam). */
val LocalMotionIntensity = compositionLocalOf<State<Float>?> { null }

@Composable
private fun rememberMotionIntensity(scrolling: Boolean): State<Float> =
    animateFloatAsState(if (scrolling) 1f else 0f, tween(if (scrolling) 90 else 320), label = "motionIntensity")

fun Modifier.motionScroll(): Modifier = composed {
    val axis = LocalMotionAxis.current
    val intensity = LocalMotionIntensity.current
    val cfg = LocalConfiguration.current
    val density = LocalDensity.current
    val viewport = with(density) { (if (axis == MotionAxis.Vertical) cfg.screenHeightDp else cfg.screenWidthDp).dp.toPx() }
    var center by remember { mutableFloatStateOf(Float.NaN) }
    this
        .onGloballyPositioned { c ->
            val p = c.positionInWindow()
            center = if (axis == MotionAxis.Vertical) p.y + c.size.height / 2f else p.x + c.size.width / 2f
        }
        .graphicsLayer {
            val c = center
            val k = intensity?.value ?: 0f
            if (!c.isNaN() && k > 0.01f) { // hanya saat sedang scroll; diam = tajam
                val dist = (abs(c - viewport / 2f) / (viewport / 2f)).coerceIn(0f, 1f) // 0 = tengah, 1 = tepi
                val t = ((dist - 0.55f) / 0.45f).coerceIn(0f, 1f)
                val e = t * t * k
                val r = (e * 12f).toInt().toFloat()
                renderEffect = if (canBlur && r >= 1f) BlurEffect(r, r, TileMode.Decal) else null
                alpha = 1f - 0.25f * e
            }
        }
}

@Composable
fun MotionColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyListScope.() -> Unit,
) {
    val intensity = rememberMotionIntensity(state.isScrollInProgress)
    CompositionLocalProvider(LocalMotionIntensity provides intensity) {
        LazyColumn(modifier, state, contentPadding, verticalArrangement = verticalArrangement, content = content)
    }
}

@Composable
fun MotionGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyGridScope.() -> Unit,
) {
    val intensity = rememberMotionIntensity(state.isScrollInProgress)
    CompositionLocalProvider(LocalMotionIntensity provides intensity) {
        LazyVerticalGrid(columns, modifier, state, horizontalArrangement = horizontalArrangement, verticalArrangement = verticalArrangement, content = content)
    }
}

/** Baris poster yang digeser ke samping: efek mengikuti arah horizontal, aktif hanya saat baris itu digeser. */
@Composable
fun MotionRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: LazyListScope.() -> Unit,
) {
    val state = rememberLazyListState()
    val intensity = rememberMotionIntensity(state.isScrollInProgress)
    CompositionLocalProvider(LocalMotionAxis provides MotionAxis.Horizontal, LocalMotionIntensity provides intensity) {
        LazyRow(modifier, state, contentPadding, horizontalArrangement = horizontalArrangement, content = content)
    }
}
