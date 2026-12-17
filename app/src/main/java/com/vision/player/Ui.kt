package com.vision.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Lime = Color(0xFFB6FF00)
val Bg = Color(0xFF050805)
val Panel = Color(0xFF0E150B)
val Muted = Color(0xFF8FA083)

data class Poster(
    val key: String, val kind: String, val id: String, val name: String,
    val img: String, val cat: String, val url: String = ""
)
data class PlayItem(val title: String, val url: String)

@Composable
fun VisionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Lime, onPrimary = Color.Black, background = Bg, surface = Panel,
            onSurface = Color.White, onBackground = Color.White
        ),
        content = content
    )
}

@Composable
fun Tx(
    text: String, size: Int = 16, color: Color = Color.White,
    weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier, maxLines: Int = 1
) {
    Text(text, modifier, color = color, fontSize = size.sp, fontWeight = weight,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Focusable(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    onFocus: (() -> Unit)? = null,
    onLong: (() -> Unit)? = null,
    onClick: () -> Unit,
    content: @Composable BoxScope.(Boolean) -> Unit
) {
    var f by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (f) 1.05f else 1f, label = "scale")
    Box(
        modifier
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .border(3.dp, if (f) Lime else Color.Transparent, shape)
            .clip(shape)
            .onFocusChanged { f = it.isFocused; if (it.isFocused) onFocus?.invoke() }
            .combinedClickable(onClick = onClick, onLongClick = onLong)
    ) { content(f) }
}

@Composable
fun Btn(text: String, primary: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Focusable(modifier, RoundedCornerShape(50), onClick = onClick) { f ->
        Box(
            Modifier.background(if (f || primary) Lime else Color(0xFF1B2A10))
                .padding(horizontal = 28.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) { Tx(text, 18, if (f || primary) Color.Black else Color.White, FontWeight.SemiBold) }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Focusable(shape = RoundedCornerShape(50), onClick = onClick) { f ->
        Box(
            Modifier.background(if (selected) Lime else if (f) Color(0xFF2B3F1A) else Color(0xFF16200F))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) { Tx(text, 15, if (selected) Color.Black else Color.White) }
    }
}

@Composable
fun tfColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Lime, unfocusedBorderColor = Color(0xFF2B3A22),
    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
    cursorColor = Lime, focusedLabelColor = Lime, unfocusedLabelColor = Muted,
    focusedPlaceholderColor = Muted, unfocusedPlaceholderColor = Muted
)
