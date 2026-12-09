package id.nefusoft.anime.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

data class GlassItem(val label: String, val icon: ImageVector)

/** Latar dengan pendar warna lembut di belakang (supaya permukaan kaca punya sesuatu untuk "dibiaskan"). */
fun Modifier.ambientGlow(): Modifier = drawWithCache {
    val b1 = Brush.radialGradient(listOf(Color(0x2EF6CF80), Color.Transparent), center = Offset(size.width * 0.12f, size.height * 0.04f), radius = size.width * 0.95f)
    val b2 = Brush.radialGradient(listOf(Color(0x286B5BFF), Color.Transparent), center = Offset(size.width * 0.98f, size.height * 0.96f), radius = size.width * 1.05f)
    onDrawBehind { drawRect(b1); drawRect(b2) }
}

/** Tombol bulat kaca (bar atas). */
@Composable
fun GlassIconButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .18f), Color.White.copy(alpha = .05f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .45f), Color.White.copy(alpha = .06f))), CircleShape)
            .clickable(onClick = onClick),
        Alignment.Center,
    ) { Icon(icon, desc, tint = Gold, modifier = Modifier.size(20.dp)) }
}

/**
 * Navigasi bawah "liquid glass".
 * - Tap pada ikon = pindah halaman.
 * - Geser jari di sepanjang bar: lensa kaca mengikuti jari (memanjang saat cepat, membesar saat disentuh),
 *   halaman TIDAK berpindah selama menggeser. Halaman baru dibuka hanya saat jari dilepas di atas ikon tujuan.
 */
@Composable
fun GlassNavBar(items: List<GlassItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(34.dp)
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 14.dp).height(68.dp)) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val n = items.size
        val itemW = widthPx / n
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val lensX = remember { Animatable(0f) }
        var placed by remember { mutableStateOf(false) }
        var pressed by remember { mutableStateOf(false) }
        var hover by remember { mutableIntStateOf(selected) }
        var vel by remember { mutableFloatStateOf(0f) }
        val curSelected by rememberUpdatedState(selected)
        val curOnSelect by rememberUpdatedState(onSelect)

        fun centerOf(i: Int) = itemW * (i + 0.5f)
        fun indexAt(x: Float) = (x / itemW).toInt().coerceIn(0, n - 1)

        LaunchedEffect(selected, widthPx, n) {
            if (!pressed) {
                val target = centerOf(selected.coerceAtLeast(0))
                if (!placed) { lensX.snapTo(target); placed = true }
                else lensX.animateTo(target, spring(dampingRatio = 0.6f, stiffness = 260f))
                hover = selected
            }
        }
        LaunchedEffect(vel) { if (vel != 0f) { delay(70); vel = 0f } } // kecepatan meluruh saat jari diam

        val stretch by animateFloatAsState(if (pressed) (abs(vel) / 26f).coerceIn(0f, 1f) else 0f, spring(stiffness = Spring.StiffnessMedium), label = "stretch")
        val press by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 400f), label = "press")

        Box(
            Modifier.fillMaxSize()
                .shadow(18.dp, shape)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xCC24242C), Color(0xB8141418))))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .02f))))
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .5f), Color.White.copy(alpha = .06f), Color.White.copy(alpha = .2f))), shape)
                .pointerInput(n, widthPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        pressed = true
                        var x = down.position.x
                        hover = indexAt(x)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch { lensX.animateTo(x.coerceIn(itemW * .5f, widthPx - itemW * .5f), spring(stiffness = Spring.StiffnessHigh)) }
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val nx = ch.position.x
                            vel = vel * .5f + (nx - x) * .5f
                            x = nx
                            scope.launch { lensX.snapTo(nx.coerceIn(itemW * .5f, widthPx - itemW * .5f)) }
                            val h = indexAt(nx)
                            if (h != hover) { hover = h; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            ch.consume()
                        }
                        // jari dilepas -> baru pindah halaman
                        pressed = false
                        val idx = indexAt(x)
                        hover = idx
                        scope.launch { lensX.animateTo(centerOf(idx), spring(dampingRatio = 0.6f, stiffness = 260f)) }
                        if (idx != curSelected) curOnSelect(idx)
                    }
                },
        ) {
            // Lensa kaca
            val lensWpx = itemW
            Box(
                Modifier.align(Alignment.CenterStart)
                    .graphicsLayer {
                        translationX = lensX.value - lensWpx / 2f
                        scaleX = 1f + .16f * press + .30f * stretch
                        scaleY = 1f + .10f * press - .10f * stretch
                        alpha = if (selected < 0 && !pressed) 0f else 1f
                    }
                    .size(with(density) { lensWpx.toDp() }, 52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .30f + .08f * press), Color.White.copy(alpha = .09f))))
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .75f), Color.White.copy(alpha = .12f))), RoundedCornerShape(26.dp)),
            )
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, it ->
                    val shown = if (pressed) hover else selected
                    val active = shown == i
                    val scale by animateFloatAsState(if (pressed && hover == i) 1.28f else 1f, spring(dampingRatio = .55f, stiffness = 500f), label = "s$i")
                    Column(
                        Modifier.weight(1f).fillMaxHeight().semantics { role = Role.Button; contentDescription = it.label; onClick { curOnSelect(i); true } },
                        Arrangement.Center, Alignment.CenterHorizontally,
                    ) {
                        Icon(it.icon, null, tint = if (active) Gold else Color.White.copy(alpha = .62f),
                            modifier = Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale })
                        if (active) Text(it.label, fontSize = 8.sp, color = Gold, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
