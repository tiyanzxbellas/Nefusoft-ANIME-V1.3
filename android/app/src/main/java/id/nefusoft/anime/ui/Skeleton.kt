package id.nefusoft.anime.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage

private val SkBase = Color(0xFF1B1B21)
private val SkHigh = Color(0xFF35353E)

/** Efek shimmer (kilau bergerak) untuk placeholder skeleton. */
fun Modifier.shimmer(): Modifier = composed {
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-1f, 1.5f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "x")
    drawBehind {
        val w = size.width.coerceAtLeast(1f)
        drawRect(Brush.linearGradient(listOf(SkBase, SkHigh, SkBase), start = Offset(x * w, 0f), end = Offset(x * w + w, 0f)))
    }
}

@Composable
fun SkeletonBox(modifier: Modifier = Modifier, radius: Dp = 8.dp) = Box(modifier.clip(RoundedCornerShape(radius)).shimmer())

/** Urutan sumber gambar. Situs anichin memblokir hotlink; workers.dev diblokir sebagian operator (mis. XL), jadi dihindari.
 *  Urutan: resizer wsrv.nl -> proxy milik web sendiri -> langsung -> allorigins. */
private fun imageSources(url: String): List<String> {
    if (url.isBlank()) return emptyList()
    val enc = java.net.URLEncoder.encode(url, "UTF-8")
    val wsrv = "https://wsrv.nl/?url=$enc&w=400&output=webp&q=75&we"
    val allorigins = "https://api.allorigins.win/raw?url=$enc"
    val web = id.nefusoft.anime.data.DonghuaApi.webProxy(url)
    return if (web != null) listOf(wsrv, web, url, allorigins) else listOf(url, wsrv, allorigins)
}

/** Gambar dari URL dengan skeleton shimmer saat memuat dan otomatis pindah ke sumber cadangan kalau gagal. */
@Composable
fun ShimmerImage(model: String, desc: String?, modifier: Modifier, scale: ContentScale = ContentScale.Crop) {
    val sources = androidx.compose.runtime.remember(model) { imageSources(model) }
    var idx by androidx.compose.runtime.remember(model) { androidx.compose.runtime.mutableIntStateOf(0) }
    if (sources.isEmpty()) { SkeletonBox(modifier, 0.dp); return }
    SubcomposeAsyncImage(sources[idx.coerceAtMost(sources.size - 1)], desc, modifier, contentScale = scale,
        loading = { SkeletonBox(Modifier.fillMaxSize(), 0.dp) },
        error = { Box(Modifier.fillMaxSize().background(Color(0xFF1B1B21)), Alignment.Center) { Text("🖼", color = Color.White.copy(alpha = .25f)) } },
        onError = { if (idx + 1 < sources.size) idx++ })
}

@Composable
fun PosterSkeleton(modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    SkeletonBox(Modifier.fillMaxWidth().aspectRatio(2f / 3f), 12.dp)
    SkeletonBox(Modifier.fillMaxWidth(0.9f).height(10.dp), 4.dp)
    SkeletonBox(Modifier.fillMaxWidth(0.55f).height(10.dp), 4.dp)
}

@Composable
fun PosterRowSkeleton(modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
    SkeletonBox(Modifier.padding(horizontal = 16.dp).width(180.dp).height(18.dp), 4.dp)
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(4) { PosterSkeleton(Modifier.width(108.dp)) }
    }
}

@Composable
fun PosterGridSkeleton(modifier: Modifier = Modifier.fillMaxSize(), count: Int = 12) =
    LazyVerticalGrid(GridCells.Adaptive(104.dp), modifier, userScrollEnabled = false,
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items((0 until count).toList()) { PosterSkeleton() }
    }

@Composable
fun HomeSkeleton() = Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
    SkeletonBox(Modifier.fillMaxWidth().height(260.dp), 0.dp)
    PosterRowSkeleton()
    PosterRowSkeleton()
    repeat(2) { SkeletonBox(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(96.dp), 16.dp) }
}

@Composable
fun ListSkeleton(count: Int = 6, modifier: Modifier = Modifier) = Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    repeat(count) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBox(Modifier.width(72.dp).aspectRatio(2f / 3f), 8.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBox(Modifier.fillMaxWidth(0.8f).height(14.dp), 4.dp)
                SkeletonBox(Modifier.fillMaxWidth(0.4f).height(11.dp), 4.dp)
                SkeletonBox(Modifier.fillMaxWidth(0.6f).height(11.dp), 4.dp)
            }
        }
    }
}

@Composable
fun DetailSkeleton() = Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SkeletonBox(Modifier.fillMaxWidth().height(260.dp), 0.dp)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SkeletonBox(Modifier.fillMaxWidth(0.7f).height(20.dp), 4.dp)
        SkeletonBox(Modifier.fillMaxWidth(0.4f).height(12.dp), 4.dp)
        repeat(4) { SkeletonBox(Modifier.fillMaxWidth().height(11.dp), 4.dp) }
        SkeletonBox(Modifier.fillMaxWidth(0.5f).height(16.dp), 4.dp)
        repeat(3) { SkeletonBox(Modifier.fillMaxWidth().height(46.dp), 10.dp) }
    }
}

@Composable
fun WatchSkeleton() = Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SkeletonBox(Modifier.fillMaxWidth().aspectRatio(16f / 9f), 0.dp)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SkeletonBox(Modifier.fillMaxWidth(0.75f).height(20.dp), 4.dp)
        SkeletonBox(Modifier.fillMaxWidth(0.3f).height(12.dp), 4.dp)
        repeat(3) { SkeletonBox(Modifier.fillMaxWidth().height(11.dp), 4.dp) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(6) { SkeletonBox(Modifier.weight(1f).aspectRatio(1f), 4.dp) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(6) { SkeletonBox(Modifier.weight(1f).aspectRatio(1f), 4.dp) } }
    }
}

@Composable
fun ReaderSkeleton() = Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    SkeletonBox(Modifier.fillMaxWidth().height(420.dp), 0.dp)
    SkeletonBox(Modifier.fillMaxWidth().height(420.dp), 0.dp)
}
