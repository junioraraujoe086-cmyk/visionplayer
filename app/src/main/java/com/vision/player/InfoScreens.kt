package com.vision.player

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.padding(vertical = 6.dp)) {
        Tx(label, 18, Muted, modifier = Modifier.width(190.dp))
        Tx(value, 18, Color.White, FontWeight.SemiBold)
    }
}

@Composable
fun ExpiryScreen(vm: AppVM) {
    val a = vm.account
    Column(Modifier.fillMaxSize().padding(start = 120.dp, top = 44.dp, end = 40.dp)) {
        Tx("Vencimento da lista", 30, Lime, FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        if (a == null) {
            Tx(if (vm.busy) "Carregando dados da conta…" else vm.error ?: "Dados indisponíveis", 18, Muted)
        } else {
            val ms = a.expiry * 1000
            val days = if (a.expiry > 0) (ms - System.currentTimeMillis()) / 86_400_000L else 0L
            val headline = when {
                a.expiry == 0L -> "Sem data de vencimento"
                days < 0 -> "Lista vencida"
                days == 0L -> "Vence hoje"
                else -> "$days dias restantes"
            }
            val warn = a.expiry > 0 && days <= 5
            Tx(headline, 44, if (warn) Color(0xFFFF6B5E) else Lime, FontWeight.ExtraBold)
            Spacer(Modifier.height(20.dp))
            if (a.expiry > 0)
                InfoRow("Vence em", SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(ms)))
            InfoRow("Status", a.status.ifEmpty { "-" })
            InfoRow("Tipo", if (a.trial) "Teste" else "Assinatura")
            InfoRow("Conexões", "${a.activeConn} em uso de ${a.maxConn}")
            InfoRow("Usuário", a.user)
            InfoRow("Servidor", a.server)
        }
    }
}

@Composable
fun SettingsScreen(vm: AppVM) {
    Column(Modifier.fillMaxSize().padding(start = 120.dp, top = 44.dp, end = 40.dp)) {
        Tx("Configurações", 30, Lime, FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        Tx("Formato dos canais ao vivo", 16, Muted)
        Spacer(Modifier.height(8.dp))
        Btn("Formato atual: ${vm.liveExt}  (OK para alternar m3u8 / ts)") {
            vm.setLiveExt(if (vm.liveExt == "m3u8") "ts" else "m3u8")
        }
        Spacer(Modifier.height(24.dp))
        Btn("Recarregar listas") { vm.reload() }
        Spacer(Modifier.height(12.dp))
        Btn("Limpar favoritos") { vm.clearFavs() }
        Spacer(Modifier.height(12.dp))
        Btn("Trocar de lista / sair") { vm.logout() }
        Spacer(Modifier.height(24.dp))
        Tx("Vision Player 1.0", 14, Muted)
    }
}
