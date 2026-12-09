package id.nefusoft.anime.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/*
 * Satu-satunya efek scroll: "reveal" ala GSAP ScrollTrigger (once).
 * Item muncul (fade + naik sedikit) SEKALI saat pertama masuk layar, tidak diulang saat di-scroll balik.
 * Ringan: hanya alpha + translationY di graphicsLayer (tanpa recompose / relayout).
 */
val LocalRevealSeen = compositionLocalOf<MutableSet<Any>?> { null }

fun Modifier.scrollReveal(key: Any): Modifier = composed {
    val seen = LocalRevealSeen.current
    val animate = remember { seen != null && seen.add(key) } // true hanya untuk kemunculan pertama
    if (!animate) this else {
        val p = remember { Animatable(0f) }
        LaunchedEffect(Unit) { p.animateTo(1f, tween(360, easing = FastOutSlowInEasing)) }
        this.graphicsLayer {
            alpha = p.value
            translationY = (1f - p.value) * 32.dp.toPx()
        }
    }
}

@Composable
fun RevealColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyListScope.() -> Unit,
) {
    val seen = remember { HashSet<Any>() }
    CompositionLocalProvider(LocalRevealSeen provides seen) {
        LazyColumn(modifier, state, contentPadding, verticalArrangement = verticalArrangement, content = content)
    }
}

@Composable
fun RevealGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyGridScope.() -> Unit,
) {
    val seen = remember { HashSet<Any>() }
    CompositionLocalProvider(LocalRevealSeen provides seen) {
        LazyVerticalGrid(columns, modifier, horizontalArrangement = horizontalArrangement, verticalArrangement = verticalArrangement, content = content)
    }
}
