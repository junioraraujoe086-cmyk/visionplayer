package com.vision.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

@Composable
fun MoviesScreen(vm: AppVM, onOpen: (Poster) -> Unit) {
    LaunchedEffect(Unit) { vm.ensureMovies() }
    val items = remember(vm.movies) {
        vm.movies.map { Poster("movie:" + it.id, "movie", it.id, it.name, it.poster, it.cat, it.url) }
    }
    PosterBrowse("Filmes", vm.movieCats, items, vm.favs, vm.busy && items.isEmpty(), vm::toggleFav, onOpen)
}

@Composable
fun SeriesScreen(vm: AppVM, onOpen: (Poster) -> Unit) {
    LaunchedEffect(Unit) { vm.ensureShows() }
    val items = remember(vm.shows) {
        vm.shows.map { Poster("series:" + it.id, "series", it.id, it.name, it.poster, it.cat) }
    }
    PosterBrowse("Séries", vm.seriesCats, items, vm.favs, vm.busy && items.isEmpty(), vm::toggleFav, onOpen)
}

@Composable
fun FavsScreen(vm: AppVM, onOpen: (Poster) -> Unit) {
    LaunchedEffect(Unit) { vm.ensureMovies(); vm.ensureShows() }
    val items = remember(vm.favs, vm.channels, vm.movies, vm.shows) {
        vm.channels.map { Poster("live:" + it.id, "live", it.id, it.name, it.logo, "live", it.url) } +
            vm.movies.map { Poster("movie:" + it.id, "movie", it.id, it.name, it.poster, "movie", it.url) } +
            vm.shows.map { Poster("series:" + it.id, "series", it.id, it.name, it.poster, "series") }
    }.filter { it.key in vm.favs }
    PosterBrowse(
        "Favoritos",
        listOf(Cat("live", "Canais"), Cat("movie", "Filmes"), Cat("series", "Séries")),
        items, vm.favs, false, vm::toggleFav, onOpen
    )
}

@Composable
fun PosterBrowse(
    title: String, cats: List<Cat>, items: List<Poster>, favs: Set<String>,
    loading: Boolean, onFav: (String) -> Unit, onOpen: (Poster) -> Unit
) {
    var cat by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    val shown = remember(items, cat, q) {
        items.filter { (cat == "" || it.cat == cat) && (q.isBlank() || it.name.contains(q, true)) }
    }
    Column(Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tx(title, 30, Lime, FontWeight.Bold, Modifier.weight(1f))
            OutlinedTextField(q, { q = it }, Modifier.width(280.dp), singleLine = true,
                placeholder = { Text("Buscar") }, colors = tfColors())
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            item { Chip("Todas", cat == "") { cat = "" } }
            items(cats) { c -> Chip(c.name, cat == c.id) { cat = c.id } }
        }
        if (loading) Tx("Carregando…", 18, Muted, modifier = Modifier.padding(top = 12.dp))
        else if (shown.isEmpty()) Tx(
            if (title == "Favoritos") "Segure OK em um título para favoritar." else "Nada encontrado.",
            18, Muted, modifier = Modifier.padding(top = 12.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(shown) { p -> PosterCard(p, p.key in favs, { onFav(p.key) }, { onOpen(p) }) }
        }
    }
}

@Composable
fun PosterCard(p: Poster, fav: Boolean, onLong: () -> Unit, onClick: () -> Unit) {
    Focusable(Modifier.fillMaxWidth().aspectRatio(2f / 3f), onLong = onLong, onClick = onClick) {
        Box(Modifier.fillMaxSize().background(Color(0xFF16200F))) {
            if (p.img.isNotBlank())
                AsyncImage(
                    p.img, null, Modifier.fillMaxSize(),
                    contentScale = if (p.kind == "live") ContentScale.Fit else ContentScale.Crop
                )
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE000000))))
                    .padding(8.dp, 24.dp, 8.dp, 8.dp)
            ) { Tx(p.name, 13, Color.White, FontWeight.SemiBold, maxLines = 2) }
            if (fav) Tx("★", 20, Lime, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
    }
}

@Composable
fun SeriesDetail(vm: AppVM, show: Poster, onPlay: (PlayItem) -> Unit, onBack: () -> Unit) {
    var eps by remember { mutableStateOf<List<Episode>?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var season by remember { mutableStateOf(-1) }
    val fr = remember { FocusRequester() }
    BackHandler(onBack = onBack)
    LaunchedEffect(show.id) {
        try {
            val l = vm.episodes(show.id)
            eps = l
            season = l.firstOrNull()?.season ?: 1
            delay(150)
            runCatching { fr.requestFocus() }
        } catch (e: Exception) { err = e.message ?: "Erro ao carregar episódios" }
    }
    Row(Modifier.fillMaxSize().background(Bg).padding(40.dp)) {
        Box(Modifier.width(240.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)).background(Color(0xFF16200F))) {
            if (show.img.isNotBlank()) AsyncImage(show.img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Column(Modifier.padding(start = 32.dp).weight(1f)) {
            Tx(show.name, 30, Lime, FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            val list = eps
            when {
                err != null -> Tx(err!!, 16, Color(0xFFFF6B5E), maxLines = 3)
                list == null -> Tx("Carregando episódios…", 18, Muted)
                list.isEmpty() -> Tx("Nenhum episódio disponível.", 18, Muted)
                else -> {
                    val seasons = list.map { it.season }.distinct()
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(seasons) { s ->
                            Box(if (s == season) Modifier.focusRequester(fr) else Modifier) {
                                Chip("Temporada $s", s == season) { season = s }
                            }
                        }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(list.filter { it.season == season }) { e ->
                            Focusable(Modifier.fillMaxWidth(), onClick = {
                                onPlay(PlayItem("${show.name}  T${e.season}E${e.num}", e.url))
                            }) { f ->
                                Row(
                                    Modifier.background(if (f) Color(0xFF1E3010) else Color(0xFF0E150B)).padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Tx("E${e.num}", 16, Lime, FontWeight.Bold, Modifier.width(56.dp))
                                    Tx(e.title.ifBlank { "Episódio ${e.num}" }, 17)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
