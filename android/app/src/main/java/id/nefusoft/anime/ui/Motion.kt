package id.nefusoft.anime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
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
 * Efek "blur-snap" terikat scroll: item tajam di tengah layar, makin ke tepi makin blur (dan sedikit memudar).
 * Aktif TERUS di setiap scroll (atas, bawah, samping). Blur hanya di Android 12+ (API 31); di bawahnya hanya memudar.
 */
enum class MotionAxis { Vertical, Horizontal }
val LocalMotionAxis = compositionLocalOf { MotionAxis.Vertical }
private val canBlur = android.os.Build.VERSION.SDK_INT >= 31

fun Modifier.motionScroll(): Modifier = composed {
    val axis = LocalMotionAxis.current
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
            if (!c.isNaN()) {
                val dist = (abs(c - viewport / 2f) / (viewport / 2f)).coerceIn(0f, 1f) // 0 = tengah, 1 = tepi
                // zona tajam di tengah; mulai blur di luar 55% jarak ke tepi, makin ke tepi makin blur
                val t = ((dist - 0.55f) / 0.45f).coerceIn(0f, 1f)
                val e = t * t
                val r = (e * 14f).toInt().toFloat() // dibulatkan agar efek tidak dibuat ulang tiap piksel
                renderEffect = if (canBlur && r >= 1f) BlurEffect(r, r, TileMode.Decal) else null
                alpha = 1f - 0.3f * e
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
) = LazyColumn(modifier, state, contentPadding, verticalArrangement = verticalArrangement, content = content)

@Composable
fun MotionGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyGridScope.() -> Unit,
) = LazyVerticalGrid(columns, modifier, horizontalArrangement = horizontalArrangement, verticalArrangement = verticalArrangement, content = content)

/** Baris poster yang digeser ke samping: efek motion mengikuti arah horizontal. */
@Composable
fun MotionRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: LazyListScope.() -> Unit,
) = CompositionLocalProvider(LocalMotionAxis provides MotionAxis.Horizontal) {
    LazyRow(modifier, contentPadding = contentPadding, horizontalArrangement = horizontalArrangement, content = content)
}
