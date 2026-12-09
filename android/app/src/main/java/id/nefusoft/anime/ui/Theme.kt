package id.nefusoft.anime.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import id.nefusoft.anime.data.Anime

val Bg = Color(0xFF0A0A0C)
val CardBg = Color(0xFF16161A)
val Gold = Color(0xFFF6CF80)
/** Isi permukaan kartu bergaya kaca: putih transparan bergradasi di atas latar gelap + pendar. */
val GlassFill = Brush.linearGradient(listOf(Color(0x24FFFFFF), Color(0x0EFFFFFF)))

@Composable
fun NefuTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(primary = Gold, onPrimary = Color.Black, background = Bg, surface = CardBg,
        onBackground = Color.White, onSurface = Color.White, surfaceVariant = CardBg, secondaryContainer = Color(0xFF26262C)),
) { CompositionLocalProvider(LocalContentColor provides Color.White, content = content) } // teks tanpa warna eksplisit = putih

@Composable
fun Badge(text: String, modifier: Modifier = Modifier) {
    if (text.isBlank()) return
    Text(text.uppercase(), modifier.clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.85f)).padding(horizontal = 6.dp, vertical = 2.dp),
        color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Black)
}

@Composable
fun PosterCard(a: Anime, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.scrollReveal(a.id).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box {
            ShimmerImage(a.poster, a.title, Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)))
            Badge(a.type.ifEmpty { a.status }, Modifier.align(Alignment.TopStart).padding(6.dp))
        }
        Text(a.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.9f))
    }
}

@Composable
fun SectionTitle(title: String, subtitle: String? = null) = Column(Modifier.padding(vertical = 4.dp)) {
    Text(title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color.White)
    subtitle?.let { Text(it, fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f)) }
}

@Composable
fun Loading() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Gold) }

@Composable
fun Empty(text: String) = Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
    Text(text, color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold)
}

/** Kartu poster umum (Manga & Donghua). */
@Composable
fun CoverCard(title: String, img: String, badge: String, sub: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.scrollReveal(title + img).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box {
            ShimmerImage(img, title, Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)))
            Badge(badge, Modifier.align(Alignment.TopStart).padding(6.dp))
        }
        Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.9f))
        if (sub.isNotBlank()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 10.sp, color = Gold)
    }
}
