package com.vision.player

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            VisionTheme {
                val vm: AppVM = viewModel()
                if (vm.creds == null) LoginScreen(vm) else MainShell(vm)
            }
        }
    }
}

enum class Section(val label: String, val glyph: String) {
    LIVE("Canais", "C"), MOVIES("Filmes", "F"), SERIES("Séries", "S"),
    FAVS("Favoritos", "★"), EXPIRY("Vencimento", "V"), SETTINGS("Configurações", "A")
}

@Composable
fun MainShell(vm: AppVM) {
    var section by remember { mutableStateOf(Section.LIVE) }
    var menuOpen by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<PlayItem?>(null) }
    var openShow by remember { mutableStateOf<Poster?>(null) }

    BackHandler(menuOpen) { menuOpen = false }
    BackHandler(section != Section.LIVE && !menuOpen && playing == null && openShow == null) {
        section = Section.LIVE
    }

    val open: (Poster) -> Unit = { p ->
        when (p.kind) {
            "live" -> { vm.store.lastLive = p.id; section = Section.LIVE }
            "movie" -> playing = PlayItem(p.name, p.url)
            else -> openShow = p
        }
    }

    Box(Modifier.fillMaxSize().background(Bg)) {
        when (section) {
            Section.LIVE -> LiveScreen(vm, menuOpen) { menuOpen = true }
            Section.MOVIES -> Box(Modifier.padding(start = 76.dp)) { MoviesScreen(vm, open) }
            Section.SERIES -> Box(Modifier.padding(start = 76.dp)) { SeriesScreen(vm, open) }
            Section.FAVS -> Box(Modifier.padding(start = 76.dp)) { FavsScreen(vm, open) }
            Section.EXPIRY -> ExpiryScreen(vm)
            Section.SETTINGS -> SettingsScreen(vm)
        }
        if (section != Section.LIVE || menuOpen) {
            Sidebar(section, menuOpen) { s -> section = s; menuOpen = false }
        }
    }
    openShow?.let { s ->
        SeriesDetail(vm, s, onPlay = { playing = it }, onBack = { openShow = null })
    }
    playing?.let { p -> VodPlayer(vm, p) { playing = null } }
}

@Composable
fun Sidebar(current: Section, autoFocus: Boolean, onPick: (Section) -> Unit) {
    var has by remember { mutableStateOf(false) }
    val w by animateDpAsState(if (has) 240.dp else 76.dp, label = "w")
    val fr = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus) { delay(100); runCatching { fr.requestFocus() } }
    }
    Column(
        Modifier.fillMaxHeight().width(w)
            .background(Brush.horizontalGradient(listOf(Color.Black, Color(0xEE050805))))
            .onFocusChanged { has = it.hasFocus }
            .padding(horizontal = 10.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Section.values().forEach { s ->
            Focusable(
                Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    .then(if (s == current) Modifier.focusRequester(fr) else Modifier),
                onClick = { onPick(s) }
            ) { f ->
                Row(
                    Modifier.background(if (f) Color(0xFF1B2A10) else Color.Transparent).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape)
                            .background(if (s == current) Lime else Color(0xFF223018)),
                        contentAlignment = Alignment.Center
                    ) { Tx(s.glyph, 16, if (s == current) Color.Black else Color.White, FontWeight.Bold) }
                    if (has) {
                        Spacer(Modifier.width(14.dp))
                        Tx(s.label, 18, if (s == current) Lime else Color.White, FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun LoginScreen(vm: AppVM) {
    var server by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0D1A07), Bg)))
            .padding(horizontal = 120.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Tx("Vision Player", 52, Lime, FontWeight.ExtraBold)
        Tx("Entre com os dados da sua lista (Xtream Codes)", 18, Muted)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(server, { server = it }, Modifier.width(560.dp), singleLine = true,
            label = { Text("URL do servidor (ex: http://servidor.com:8080)") }, colors = tfColors())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(user, { user = it }, Modifier.width(560.dp), singleLine = true,
            label = { Text("Usuário") }, colors = tfColors())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(pass, { pass = it }, Modifier.width(560.dp), singleLine = true,
            label = { Text("Senha") }, visualTransformation = PasswordVisualTransformation(), colors = tfColors())
        Spacer(Modifier.height(16.dp))
        vm.error?.let { Tx(it, 15, Color(0xFFFF6B5E), maxLines = 3); Spacer(Modifier.height(8.dp)) }
        Btn(if (vm.busy) "Conectando…" else "Entrar", primary = true) {
            if (!vm.busy && server.isNotBlank() && user.isNotBlank())
                vm.connect(Creds(server.trim(), user.trim(), pass.trim()))
        }
    }
}
