package id.nefusoft.anime.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.nefusoft.anime.data.Anime
import id.nefusoft.anime.data.Api
import kotlinx.coroutines.delay

@Composable
fun ExploreScreen(initialQuery: String, open: (String) -> Unit) {
    var q by remember { mutableStateOf(initialQuery) }
    var genres by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var selected by remember { mutableStateOf<List<String>>(emptyList()) }
    var page by remember { mutableIntStateOf(0) } // API anime dimulai dari halaman 0
    var results by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { genres = runCatching { Api.genres() }.getOrDefault(emptyList()) }
    LaunchedEffect(q, selected) { page = 0 }
    LaunchedEffect(q, selected, page) {
        loading = true
        if (q.isNotEmpty()) delay(400) // debounce seperti web
        results = runCatching {
            when {
                q.isNotEmpty() -> Api.search(q, page)
                selected.isNotEmpty() -> Api.byGenres(selected, page)
                else -> Api.popular(page)
            }
        }.getOrDefault(emptyList())
        loading = false
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Cari anime…") }, singleLine = true,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
        if (q.isEmpty() && genres.isNotEmpty()) {
            Text("Filter Genre", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Gold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(genres) { (id, name) ->
                    FilterChip(id in selected, { selected = if (id in selected) selected - id else selected + id }, { Text(name, fontSize = 11.sp) })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        when {
            loading -> PosterGridSkeleton(Modifier.weight(1f))
            results.isEmpty() -> Empty("Tidak ditemukan")
            else -> LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(results) { PosterCard(it) { open(it.id) } }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton({ if (page > 0) page-- }, enabled = page > 0) { Text("Sebelumnya") }
            Text("Hal. ${page + 1}", fontSize = 12.sp)
            OutlinedButton({ page++ }, enabled = results.isNotEmpty()) { Text("Berikutnya") }
        }
    }
}
