package id.nefusoft.anime.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

/*
 * Efek gerak versi native Android (setara ide GSAP ScrollTrigger / Motion / Lenis di web):
 *  - scrollReveal : item muncul (fade + naik + membesar) saat masuk layar ketika di-scroll   ~ GSAP ScrollTrigger
 *  - pressScale   : kartu menciut halus saat ditekan, memantul saat dilepas (spring)          ~ Motion (whileTap)
 *  - SilkyFling   : scroll meluncur panjang & halus dengan peluruhan eksponensial             ~ Lenis (smooth scroll)
 */

fun Modifier.scrollReveal(delayMs: Int = 0): Modifier = composed {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (delayMs > 0) delay(delayMs.toLong()); p.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 170f)) }
    graphicsLayer {
        val v = p.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * 44.dp.toPx()
        val s = 0.92f + 0.08f * v
        scaleX = s; scaleY = s
    }
}

fun Modifier.pressScale(onClick: () -> Unit): Modifier = composed {
    var down by remember { mutableStateOf(false) }
    val s by animateFloatAsState(if (down) 0.94f else 1f, spring(dampingRatio = 0.55f, stiffness = 520f), label = "pressScale")
    graphicsLayer { scaleX = s; scaleY = s }
        .pointerInput(Unit) { detectTapGestures(onPress = { down = true; tryAwaitRelease(); down = false }, onTap = { onClick() }) }
}

class SilkyFling(private val decay: DecayAnimationSpec<Float>) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if (abs(initialVelocity) <= 1f) return initialVelocity
        var last = 0f
        val state = AnimationState(initialValue = 0f, initialVelocity = initialVelocity)
        state.animateDecay(decay) {
            val delta = value - last
            val consumed = scrollBy(delta)
            last = value
            if (abs(delta - consumed) > 0.5f) cancelAnimation() // sudah mentok
        }
        return state.velocity
    }
}

@Composable
fun rememberSilkyFling(): FlingBehavior = remember { SilkyFling(exponentialDecay(frictionMultiplier = 0.55f)) }

@Composable
fun SilkyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyListScope.() -> Unit,
) = LazyColumn(modifier, state, contentPadding, verticalArrangement = verticalArrangement, flingBehavior = rememberSilkyFling(), content = content)

@Composable
fun SilkyGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyGridScope.() -> Unit,
) = LazyVerticalGrid(columns, modifier, horizontalArrangement = horizontalArrangement, verticalArrangement = verticalArrangement, flingBehavior = rememberSilkyFling(), content = content)
