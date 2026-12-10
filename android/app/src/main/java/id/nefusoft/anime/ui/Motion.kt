package id.nefusoft.anime.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Padanan native dari GSAP ScrollTrigger.batch():
 *  - Item yang masuk layar dalam jendela waktu singkat (70 ms) dikumpulkan menjadi satu "batch".
 *  - Satu batch dianimasikan berurutan (stagger): memudar masuk + naik halus.
 *  - once: tiap item hanya dianimasikan sekali per daftar (scroll balik tidak mengulang).
 *  - Pengaman scroll cepat: kalau terlalu banyak item masuk bersamaan (fling cepat), animasi dilewati dan item
 *    langsung tampil, supaya tidak menumpuk dan tidak patah-patah.
 * Hanya alpha + translationY di graphicsLayer (tanpa recompose/relayout).
 */
class RevealBatcher(private val scope: CoroutineScope) {
    val seen = HashSet<Any>()
    private val pending = ArrayList<CompletableDeferred<Pair<Int, Boolean>>>()
    private var scheduled = false

    fun register(): CompletableDeferred<Pair<Int, Boolean>> {
        val d = CompletableDeferred<Pair<Int, Boolean>>()
        pending += d
        if (!scheduled) {
            scheduled = true
            scope.launch { delay(BATCH_WINDOW_MS); flush() }
        }
        return d
    }

    private fun flush() {
        val batch = pending.toList(); pending.clear(); scheduled = false
        val animate = batch.size <= BATCH_MAX // terlalu banyak sekaligus = scroll cepat -> langsung tampil
        batch.forEachIndexed { i, d -> d.complete(i to animate) }
    }

    companion object { const val BATCH_WINDOW_MS = 70L; const val BATCH_MAX = 14; const val STAGGER_MS = 45L; const val MAX_STAGGER_STEPS = 7 }
}

val LocalRevealBatcher = compositionLocalOf<RevealBatcher?> { null }

fun Modifier.batchReveal(key: Any): Modifier = composed {
    val batcher = LocalRevealBatcher.current
    val deferred = remember { if (batcher != null && batcher.seen.add(key)) batcher.register() else null }
    if (deferred == null) this else {
        val p = remember { Animatable(0f) }
        LaunchedEffect(deferred) {
            val (index, animate) = deferred.await()
            if (!animate) p.snapTo(1f)
            else {
                delay(index.coerceAtMost(RevealBatcher.MAX_STAGGER_STEPS) * RevealBatcher.STAGGER_MS)
                p.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            }
        }
        this.graphicsLayer {
            alpha = p.value
            translationY = (1f - p.value) * 28.dp.toPx()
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
    val scope = rememberCoroutineScope()
    val batcher = remember { RevealBatcher(scope) }
    CompositionLocalProvider(LocalRevealBatcher provides batcher) {
        LazyColumn(modifier, state, contentPadding, verticalArrangement = verticalArrangement, content = content)
    }
}

@Composable
fun MotionGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyGridScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val batcher = remember { RevealBatcher(scope) }
    CompositionLocalProvider(LocalRevealBatcher provides batcher) {
        LazyVerticalGrid(columns, modifier, horizontalArrangement = horizontalArrangement, verticalArrangement = verticalArrangement, content = content)
    }
}

@Composable
fun MotionRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: LazyListScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val batcher = remember { RevealBatcher(scope) }
    CompositionLocalProvider(LocalRevealBatcher provides batcher) {
        LazyRow(modifier, contentPadding = contentPadding, horizontalArrangement = horizontalArrangement, content = content)
    }
}
