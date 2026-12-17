package com.vision.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

private fun fmt(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = s % 3600 / 60
    val ss = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%02d:%02d".format(m, ss)
}

@Composable
fun VodPlayer(vm: AppVM, item: PlayItem, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val exo = remember { ExoPlayer.Builder(ctx).build() }
    val fr = remember { FocusRequester() }
    var show by remember { mutableStateOf(true) }
    var tick by remember { mutableStateOf(0) }
    var pos by remember { mutableStateOf(0L) }
    var dur by remember { mutableStateOf(0L) }
    var playing by remember { mutableStateOf(true) }

    BackHandler { onClose() }
    DisposableEffect(item.url) {
        onDispose {
            val d = exo.duration
            val p = exo.currentPosition
            vm.store.setPos(item.url, if (d > 0 && p > d * 95 / 100) 0L else p)
            exo.release()
        }
    }
    LaunchedEffect(item.url) {
        exo.setMediaItem(MediaItem.fromUri(item.url))
        val saved = vm.store.pos(item.url)
        if (saved > 0) exo.seekTo(saved)
        exo.prepare()
        exo.playWhenReady = true
        runCatching { fr.requestFocus() }
    }
    LaunchedEffect(tick) { show = true; delay(4000); show = false }
    LaunchedEffect(show) {
        while (show) {
            pos = exo.currentPosition
            dur = exo.duration.coerceAtLeast(0)
            playing = exo.isPlaying
            delay(400)
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(fr)
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) false
                else when (e.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause -> {
                        if (exo.isPlaying) exo.pause() else exo.play(); tick++; true
                    }
                    Key.DirectionLeft, Key.MediaRewind -> {
                        exo.seekTo(maxOf(0L, exo.currentPosition - 10_000)); tick++; true
                    }
                    Key.DirectionRight, Key.MediaFastForward -> {
                        exo.seekTo(exo.currentPosition + 10_000); tick++; true
                    }
                    Key.DirectionUp, Key.DirectionDown -> { tick++; true }
                    else -> false
                }
            }
            .focusable()
    ) {
        AndroidView(
            factory = { c ->
                PlayerView(c).apply {
                    useController = false
                    player = exo
                    isFocusable = false
                    isFocusableInTouchMode = false
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        AnimatedVisibility(
            show, Modifier.align(Alignment.BottomStart),
            enter = fadeIn(), exit = fadeOut()
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE000000))))
                    .padding(40.dp, 60.dp, 40.dp, 32.dp)
            ) {
                Tx(item.title, 24, Color.White, FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                val frac = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
                Box(Modifier.fillMaxWidth().height(6.dp).background(Color(0x44FFFFFF))) {
                    Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(Lime))
                }
                Spacer(Modifier.height(8.dp))
                Tx(
                    (if (playing) "▶  " else "II  ") + fmt(pos) + " / " + fmt(dur) +
                        "     OK: pausar   ← →: 10s",
                    14, Muted
                )
            }
        }
    }
}
