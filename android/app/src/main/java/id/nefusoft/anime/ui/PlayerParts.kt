package id.nefusoft.anime.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.nefusoft.anime.R

/**
 * Kotak pembungkus player seperti di web: latar #16161A, padding kecil, tepi putih 5%, bayangan.
 * Saat layar penuh, kotak dilepas dan player memenuhi layar. Posisi komposisi tetap sama, jadi player tidak dimuat ulang.
 */
@Composable
fun PlayerCard(fullscreen: Boolean, content: @Composable (Modifier) -> Unit) {
    val shape = RoundedCornerShape(2.dp)
    val outer = if (fullscreen) Modifier.fillMaxSize() else Modifier
        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp).fillMaxWidth()
        .shadow(14.dp, shape).clip(shape).background(Color(0xFF16161A)).border(1.dp, Color.White.copy(alpha = .05f), shape).padding(6.dp)
    Box(outer) { content(if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f)) }
}

/** Overlay saat server/video belum siap (sama dengan web): gambar Kaguya + teks emas, keduanya berdenyut. */
@Composable
fun LoadingOverlay(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(1f, 0.5f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "a") // animate-pulse
    Column(modifier.background(Color.Black.copy(alpha = .8f)), Arrangement.Center, Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.kaguya), "Memuat", Modifier.width(96.dp).alpha(a))
        Spacer(Modifier.height(16.dp))
        Text("sabar yaa, server kami butuh waktu untuk merespon \uD83D\uDE16", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp).alpha(a))
    }
}

/** Pemutar buffering: 12 batang emas berputar (seperti .loader di web). */
@Composable
fun GoldSpinner(modifier: Modifier = Modifier, size: Dp = 54.dp) {
    val t = rememberInfiniteTransition(label = "spin")
    val phase by t.animateFloat(0f, 12f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "phase")
    Canvas(modifier.size(size)) {
        val c = center
        val barW = this.size.width * 0.08f
        val barH = this.size.height * 0.24f
        val r = this.size.height * 0.20f
        for (i in 0 until 12) {
            val a = (((phase - i) % 12f) + 12f) % 12f
            val alpha = 1f - 0.75f * (a / 12f)
            rotate(i * 30f, pivot = c) {
                drawRoundRect(Gold.copy(alpha = alpha), Offset(c.x - barW / 2f, c.y - r - barH), Size(barW, barH), CornerRadius(barW / 2f))
            }
        }
    }
}
