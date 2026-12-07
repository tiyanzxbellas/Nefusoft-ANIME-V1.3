package id.nefusoft.anime.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import id.nefusoft.anime.R
import id.nefusoft.anime.data.Anime
import id.nefusoft.anime.data.Api
import kotlinx.coroutines.delay

@Composable
fun WelcomeScreen(enter: () -> Unit, openAnime: (String) -> Unit, search: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Anime>>(emptyList()) }
    LaunchedEffect(q) {
        if (q.length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(400)
        results = runCatching { Api.search(q).take(5) }.getOrDefault(emptyList())
    }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.nefusoft), "NefuSoft", Modifier.size(120.dp))
        Text(buildAnnotatedString {
            withStyle(SpanStyle(color = Color.White)) { append("Nefu") }
            withStyle(SpanStyle(color = Gold)) { append("Soft") }
        }, fontSize = 44.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(50),
            placeholder = { Text("Ketik anime yang ingin kamu tonton...") },
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                focusedTextColor = Color.Black, unfocusedTextColor = Color.Black, focusedPlaceholderColor = Color.Gray, unfocusedPlaceholderColor = Color.Gray))
        if (results.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)) {
            results.forEach { a ->
                Row(Modifier.fillMaxWidth().clickable { openAnime(a.id) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(a.poster, null, Modifier.width(40.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
                    Text(a.title, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2, modifier = Modifier.padding(start = 12.dp))
                }
            }
            TextButton({ search(q) }, Modifier.align(Alignment.CenterHorizontally)) { Text("Lihat semua hasil", color = Color.DarkGray, fontSize = 11.sp, fontWeight = FontWeight.Black) }
        }
        Button(enter, Modifier.padding(top = 32.dp), shape = RoundedCornerShape(50), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) {
            Text("MASUK BERANDA", fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 2.sp)
        }
    }
}
