package com.vision.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

@Composable
fun LiveScreen(vm: AppVM, menuOpen: Boolean, openMenu: () -> Unit) {
    val ctx = LocalContext.current
    val channels = vm.channels
    val favs = vm.favs
    var listOpen by remember { mutableStateOf(false) }
    var cat by remember { mutableStateOf("") }
    var idx by remember { mutableStateOf(-1) }
    var pending by remember { mutableStateOf<Channel?>(null) }
    var banner by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf(false) }
    val exo = remember { ExoPlayer.Builder(ctx).build() }
    val rootFr = remember { FocusRequester() }
    val curFr = remember { FocusRequester() }
    val listState = rememberLazyListState()

    DisposableEffect(Unit) {
        val l = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { err = true }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) err = false
            }
        }
        exo.addListener(l)
        onDispose { exo.removeListener(l); exo.release() }
    }

    // abre no último canal assistido
    LaunchedEffect(channels) {
        if (channels.isNotEmpty() && idx < 0) {
            idx = channels.indexOfFirst { it.id == vm.store.lastLive }.let { if (it < 0) 0 else it }
        }
    }
    val cur = channels.getOrNull(idx)
    LaunchedEffect(cur?.url) {
        cur?.let {
            err = false
            exo.setMediaItem(MediaItem.fromUri(it.url))
            exo.prepare()
            exo.playWhenReady = true
            vm.store.lastLive = it.id
        }
    }
    LaunchedEffect(cur?.id) {
        if (cur != null) { banner = true; delay(3500); banner = false }
    }

    val visible = remember(channels, cat, favs) {
        when (cat) {
            "" -> channels
            "fav" -> channels.filter { "live:" + it.id in favs }
            else -> channels.filter { it.cat == cat }
        }
    }

    // prévia ao vivo enquanto navega na lista
    LaunchedEffect(pending) {
        val p = pending
        if (p != null && listOpen) {
            delay(700)
            val i = channels.indexOf(p)
            if (i >= 0) idx = i
        }
    }

    fun zap(d: Int) {
        if (visible.isEmpty()) return
        val p = visible.indexOfFirst { it.id == cur?.id }
        val n = if (p < 0) 0 else (p + d + visible.size) % visible.size
        idx = channels.indexOf(visible[n])
    }

    LaunchedEffect(listOpen, menuOpen) {
        if (!listOpen && !menuOpen) { delay(50); runCatching { rootFr.requestFocus() } }
    }
    LaunchedEffect(listOpen) {
        if (listOpen) {
            val p = visible.indexOfFirst { it.id == cur?.id }
            listState.scrollToItem(maxOf(0, p))
            delay(250)
            runCatching { curFr.requestFocus() }
        } else pending = null
    }
    BackHandler(listOpen) { listOpen = false }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(rootFr)
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || listOpen || menuOpen) false
                else when (e.key) {
                    Key.DirectionUp, Key.ChannelUp -> { zap(-1); true }
                    Key.DirectionDown, Key.ChannelDown -> { zap(1); true }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { listOpen = true; true }
                    Key.DirectionLeft, Key.Menu -> { openMenu(); true }
                    else -> false
                }
            }
            .focusable()
    ) {
        val shape = RoundedCornerShape(14.dp)
        val videoMod = if (listOpen)
            Modifier.align(Alignment.TopEnd).padding(28.dp).size(340.dp, 191.dp)
                .border(3.dp, Lime, shape).clip(shape)
        else Modifier.fillMaxSize()

        AndroidView(
            factory = { c ->
                PlayerView(c).apply {
                    useController = false
                    player = exo
                    isFocusable = false
                    isFocusableInTouchMode = false
                }
            },
            modifier = videoMod
        )

        if (channels.isEmpty()) {
            Column(Modifier.align(Alignment.Center)) {
                Tx(
                    if (vm.busy) "Carregando canais…" else vm.error ?: "Nenhum canal encontrado",
                    20, if (vm.error != null && !vm.busy) Color(0xFFFF6B5E) else Muted, maxLines = 3
                )
                Spacer(Modifier.height(8.dp))
                Tx("Pressione ← para abrir o menu", 14, Muted)
            }
        }
        if (err && !listOpen) {
            Box(
                Modifier.align(Alignment.Center).clip(RoundedCornerShape(12.dp))
                    .background(Color(0xCC000000)).padding(20.dp)
            ) { Tx("Sem sinal neste canal. Use ↑ ↓ para trocar.", 18, Color.White) }
        }

        AnimatedVisibility(
            visible = banner && !listOpen && cur != null,
            modifier = Modifier.align(Alignment.BottomStart),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it }
        ) {
            cur?.let { c ->
                Row(
                    Modifier.padding(32.dp).clip(RoundedCornerShape(16.dp))
                        .background(Color(0xDD050805)).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Tx("${idx + 1}", 34, Lime, FontWeight.ExtraBold)
                    Spacer(Modifier.width(16.dp))
                    if (c.logo.isNotBlank())
                        AsyncImage(c.logo, null, Modifier.size(56.dp), contentScale = ContentScale.Fit)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Tx(c.name, 22, Color.White, FontWeight.Bold)
                        Tx("OK: lista   ←: menu   ↑ ↓: trocar canal", 13, Muted)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = listOpen,
            modifier = Modifier.align(Alignment.CenterStart),
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut()
        ) {
            Row(
                Modifier.fillMaxHeight().width(640.dp).background(
                    Brush.horizontalGradient(
                        listOf(Color(0xF5050805), Color(0xF5050805), Color(0x00050805))
                    )
                )
            ) {
                val cats = listOf(Cat("", "Todos"), Cat("fav", "Favoritos")) + vm.liveCats
                LazyColumn(
                    modifier = Modifier.width(210.dp).fillMaxHeight().padding(start = 20.dp, end = 8.dp),
                    contentPadding = PaddingValues(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(cats) { c ->
                        Focusable(Modifier.fillMaxWidth(), onFocus = { cat = c.id }, onClick = {}) { f ->
                            Box(
                                Modifier.background(
                                    if (c.id == cat) Color(0xFF1E3010) else Color(0xAA0E150B)
                                ).padding(12.dp)
                            ) { Tx(c.name, 15, if (c.id == cat) Lime else Color.White) }
                        }
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight().padding(end = 12.dp)) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        state = listState,
                        contentPadding = PaddingValues(vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(visible, key = { it.id }) { ch ->
                            Focusable(
                                Modifier.fillMaxWidth()
                                    .then(if (ch.id == cur?.id) Modifier.focusRequester(curFr) else Modifier),
                                onFocus = { pending = ch },
                                onLong = { vm.toggleFav("live:" + ch.id) },
                                onClick = { idx = channels.indexOf(ch); listOpen = false }
                            ) { f ->
                                Row(
                                    Modifier.background(if (f) Color(0xFF1E3010) else Color(0xAA0E150B))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF16200F))) {
                                        if (ch.logo.isNotBlank())
                                            AsyncImage(ch.logo, null, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Tx(ch.name, 17, Color.White, modifier = Modifier.weight(1f))
                                    if ("live:" + ch.id in favs) Tx("★", 18, Lime)
                                }
                            }
                        }
                    }
                    Tx("Segure OK para favoritar", 12, Muted, modifier = Modifier.padding(bottom = 12.dp))
                }
            }
        }
    }
}
