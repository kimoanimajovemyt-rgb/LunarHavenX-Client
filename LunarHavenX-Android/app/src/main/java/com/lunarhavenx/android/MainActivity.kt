package com.lunarhavenx.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val Night = Color(0xFF080D28)
private val Panel = Color(0xFF111B3B)
private val Cyan = Color(0xFF55D8FF)
private val Muted = Color(0xFF9BAACB)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Cyan,
                background = Night,
                surface = Panel,
                onPrimary = Night,
                onBackground = Color.White,
                onSurface = Color.White
            )) {
                LunarHavenXApp()
            }
        }
    }
}

@Composable
private fun LunarHavenXApp() {
    var selectedTab by remember { mutableStateOf("Início") }
    var versions by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedVersion by remember { mutableStateOf("Carregando versões…") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        runCatching { withContext(Dispatchers.IO) { fetchMinecraftVersions() } }
            .onSuccess { list ->
                versions = list
                selectedVersion = list.firstOrNull() ?: "Nenhuma versão encontrada"
                loading = false
            }
            .onFailure {
                error = "Não foi possível consultar as versões. Verifique sua conexão."
                selectedVersion = "Versões indisponíveis"
                loading = false
            }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Night) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("∞", color = Cyan, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("LUNARHAVENX", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("ANDROID CLIENT", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Início", "Versões", "Contas", "Ajustes").forEach { tab ->
                    val active = selectedTab == tab
                    Text(
                        tab,
                        color = if (active) Night else Muted,
                        modifier = Modifier
                            .background(if (active) Cyan else Panel, RoundedCornerShape(20.dp))
                            .clickable { selectedTab = tab }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            when (selectedTab) {
                "Início" -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("SEU MINECRAFT. SEU CLIENT.", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Pronto para sua próxima aventura?", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Text("Launcher Android independente em desenvolvimento.", color = Muted, fontSize = 13.sp)
                            Spacer(Modifier.height(4.dp))
                            Text("Versão selecionada", color = Muted, fontSize = 12.sp)
                            Text(selectedVersion, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { selectedTab = "Versões" },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Cyan)
                            ) { Text("GERENCIAR VERSÕES", fontWeight = FontWeight.Bold) }
                            Text(
                                "O botão Jogar será habilitado quando o instalador e o motor Java para Android estiverem integrados e testados.",
                                color = Muted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("PROJETO INDEPENDENTE", color = Cyan, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text("Esta aplicação não carrega telas, bibliotecas ou código-fonte do Zalith Launcher.", color = Muted, fontSize = 13.sp)
                        }
                    }
                }
                "Versões" -> {
                    Text("VERSÕES DO MINECRAFT JAVA", color = Cyan, fontWeight = FontWeight.Bold)
                    if (loading) CircularProgressIndicator(color = Cyan)
                    error?.let { Text(it, color = Color(0xFFFFB4AB)) }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(versions) { version ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .background(Panel, RoundedCornerShape(12.dp))
                                    .clickable { selectedVersion = version; selectedTab = "Início" }
                                    .padding(15.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(version, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(if (version == selectedVersion) "SELECIONADA" else "SELECIONAR", color = Cyan, fontSize = 10.sp)
                            }
                        }
                    }
                }
                "Contas" -> InfoPanel("CONTAS", "A tela própria de contas está preparada para receber Microsoft, Ely.by e conta LunarHavenX. A autenticação segura ainda precisa ser implementada.")
                else -> InfoPanel("CONFIGURAÇÕES", "Preferências de memória, resolução, Java, controles de toque e diretório do jogo serão adicionadas por etapas.")
            }

            Spacer(Modifier.weight(1f))
            Text("LUNARHAVENX • BUILD 0.1.0-DEV", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun InfoPanel(title: String, body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Cyan, fontWeight = FontWeight.Bold)
            Text(body, color = Muted, fontSize = 13.sp)
        }
    }
}

private fun fetchMinecraftVersions(): List<String> {
    val connection = URL("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")
        .openConnection() as HttpURLConnection
    connection.connectTimeout = 12_000
    connection.readTimeout = 12_000
    connection.requestMethod = "GET"
    return try {
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val root = JSONObject(body)
        val versions = root.getJSONArray("versions")
        buildList {
            for (index in 0 until versions.length()) {
                val item = versions.getJSONObject(index)
                if (item.optString("type") == "release") add(item.getString("id"))
                if (size >= 30) break
            }
        }
    } finally {
        connection.disconnect()
    }
}
