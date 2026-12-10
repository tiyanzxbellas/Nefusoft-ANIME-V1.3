package id.nefusoft.anime.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Padanan native dari contoh GSAP ScrollTrigger.batch():
 *   awal   : opacity 0, blur 12, y +30
 *   onEnter (top 85%)  : -> opacity 1, blur 0, y 0   | durasi 0.8s, stagger 0.15s, ease power2.out
 *   onLeaveBack        : -> opacity 0, blur 12, y 30 | durasi 0.4s, stagger 0.05s
 *   once: false (berulang). Item yang masuk bersamaan dalam jendela singkat dikelompokkan (batch).
 * Ringan: posisi item hanya dibandingkan dengan garis pemicu; state berubah HANYA saat melewati garis,
 * bukan di setiap frame scroll. Blur hanya aktif pada item yang sedang beranimasi.
 * Pengaman scroll cepat: batch terlalu besar langsung ditampilkan tanpa animasi.
 */
private val canBlur = android.os.Build.VERSION.SDK_INT >= 31
private val PowerTwoOut = CubicBezierEasing(0.33f, 1f, 0.68f, 1f) // power2.out (easeOutCubic)

class RevealItem {
    val anim = Animatable(0f)
    var inside: Boolean? = null
    var want = false
}

class RevealBatcher(private val scope: CoroutineScope) {
    val entered = HashSet<Any>()
    private val enterQ = ArrayList<RevealItem>()
    private val leaveQ = ArrayList<RevealItem>()
    private var enterScheduled = false
    private var leaveScheduled = false

    fun enter(item: RevealItem) {
        item.want = true; enterQ += item
        if (!enterScheduled) { enterScheduled = true; scope.launch { delay(BATCH_WINDOW_MS); flushEnter() } }
    }

    fun leave(item: RevealItem) {
        item.want = false; leaveQ += item
        if (!leaveScheduled) { leaveScheduled = true; scope.launch { delay(BATCH_WINDOW_MS); flushLeave() } }
    }

    private fun flushEnter() {
        val batch = enterQ.toList(); enterQ.clear(); enterScheduled = false
        val fast = batch.size > BATCH_MAX // scroll sangat cepat: tampilkan langsung, jangan antri animasi
        batch.forEachIndexed { i, it ->
            scope.launch {
                if (fast) { if (it.want) it.anim.snapTo(1f) }
                else {
                    delay(i.coerceAtMost(MAX_STEPS) * 150L) // stagger 0.15s
                    if (it.want) it.anim.animateTo(1f, tween(800, easing = PowerTwoOut))
                }
            }
        }
    }

    private fun flushLeave() {
        val batch = leaveQ.toList(); leaveQ.clear(); leaveScheduled = false
        val fast = batch.size > BATCH_MAX
        batch.forEachIndexed { i, it ->
            scope.launch {
                if (fast) { if (!it.want) it.anim.snapTo(0f) }
                else {
                    delay(i.coerceAtMost(MAX_STEPS) * 50L) // stagger 0.05s
                    if (!it.want) it.anim.animateTo(0f, tween(400))
                }
            }
        }
    }

    companion object { const val BATCH_WINDOW_MS = 60L; const val BATCH_MAX = 14; const val MAX_STEPS = 6 }
}

val LocalRevealBatcher = compositionLocalOf<RevealBatcher?> { null }

fun Modifier.batchReveal(key: Any): Modifier = composed {
    val batcher = LocalRevealBatcher.current ?: return@composed this
    val cfg = LocalConfiguration.current
    val density = LocalDensity.current
    val trigger = with(density) { cfg.screenHeightDp.dp.toPx() } * 0.88f // setara "top 85%"
    val scope = rememberCoroutineScope()
    val item = remember { RevealItem() }
    this
        .onGloballyPositioned { c ->
            val nowInside = c.positionInWindow().y < trigger
            if (item.inside != nowInside) {
                val firstCheck = item.inside == null
                item.inside = nowInside
                if (nowInside) {
                    item.want = true
                    if (firstCheck && key in batcher.entered) scope.launch { item.anim.snapTo(1f) } // sudah pernah tampil & masih di atas garis
                    else { batcher.entered.add(key); batcher.enter(item) }
                } else {
                    batcher.entered.remove(key)
                    item.want = false
                    if (item.anim.value > 0f) batcher.leave(item)
                }
            }
        }
        .graphicsLayer {
            val v = item.anim.value
            alpha = v
            translationY = (1f - v) * 30.dp.toPx()
            val r = ((1f - v) * 12.dp.toPx()).toInt().toFloat() // blur 12 -> 0, hanya saat beranimasi
            renderEffect = if (canBlur && v > 0f && v < 0.98f && r >= 1f) BlurEffect(r, r, TileMode.Decal) else null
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
