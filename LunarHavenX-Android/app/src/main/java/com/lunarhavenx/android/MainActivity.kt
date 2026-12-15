package com.lunarhavenx.android

import android.os.Bundle
import android.widget.Toast
import android.app.ActivityManager
import android.content.Context
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.lunarhavenx.engine.EngineBlocker
import com.lunarhavenx.engine.EngineReadinessProbe
import java.net.HttpURLConnection
import java.net.URL
import java.io.File

private val Space = Color(0xFF03091F)
private val Panel = Color(0xFF081632)
private val PanelLight = Color(0xFF10254B)
private val Blue = Color(0xFF087BFF)
private val Cyan = Color(0xFF39D9FF)
private val Purple = Color(0xFF8C42FF)
private val Muted = Color(0xFFB2C5E8)
private val Line = Color(0xFF164A91)

class MainActivity : ComponentActivity() {
    private val gamepadInput = GamepadInputState()
    private lateinit var microsoftOAuth: MicrosoftOAuthClient
    private fun beginMicrosoftLogin() {
        if (!MicrosoftOAuthClient.isConfigured) {
            Toast.makeText(
                this,
                "Configure MICROSOFT_CLIENT_ID no gradle.properties para ativar o login Microsoft.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        microsoftOAuth.signIn(this) { _, message ->
            runOnUiThread { Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (gamepadInput.handleKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (gamepadInput.handleMotionEvent(event)) return true
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        microsoftOAuth = MicrosoftOAuthClient(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Cyan,
                background = Space,
                surface = Panel,
                onPrimary = Space,
                onBackground = Color.White,
                onSurface = Color.White
            )) { LunarHavenXApp(gamepadInput, microsoftOAuth) { beginMicrosoftLogin() } }
        }
    }
}

@Composable
private fun LunarHavenXApp(gamepadInput: GamepadInputState, microsoftOAuth: MicrosoftOAuthClient, onMicrosoftLogin: () -> Unit) {
    val context = LocalContext.current
    val versionPreferences = remember { context.getSharedPreferences("lhx_versions", Context.MODE_PRIVATE) }
    val profilePreferences = remember { context.getSharedPreferences("lhx_profile", Context.MODE_PRIVATE) }
    // Nome mostrado no topo: segue o perfil offline salvo na aba Contas.
    var accountName by remember { mutableStateOf(profilePreferences.getString("offline_username", null)) }
    var selectedTab by remember { mutableStateOf("Início") }
    var versions by remember { mutableStateOf<List<VersionEntry>>(emptyList()) }
    var selectedVersion by remember { mutableStateOf(versionPreferences.getString("selected_version", "1.8.9") ?: "1.8.9") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val installScope = rememberCoroutineScope()
    var installingMinecraft by remember { mutableStateOf(false) }
    var installMessage by remember { mutableStateOf<String?>(null) }
    var installProgress by remember { mutableStateOf<MinecraftVersionInstaller.Progress?>(null) }
    var installedMinecraft by remember(selectedVersion) {
        mutableStateOf(File(context.filesDir, "minecraft/versions/$selectedVersion/$selectedVersion.jar").isFile)
    }
    val selectedJavaMajor = JavaRuntimeManager.requiredJavaMajor(selectedVersion)
    val deviceAbi = JavaRuntimeManager.deviceAbi()
    var installingRuntime by remember { mutableStateOf(false) }
    var runtimeMessage by remember { mutableStateOf<String?>(null) }
    var runtimeReady by remember(selectedVersion, deviceAbi) {
        mutableStateOf(
            deviceAbi?.let { abi ->
                JavaRuntimeManager.inspect(
                    JavaRuntimeManager.runtimeHome(context, abi, selectedJavaMajor),
                    abi,
                    selectedJavaMajor
                ).installed
            } ?: false
        )
    }

    val engineRuntimeHome = deviceAbi?.let {
        JavaRuntimeManager.runtimeHome(context, it, selectedJavaMajor)
    } ?: File(context.filesDir, "unsupported-runtime")
    val engineReadiness = remember(selectedVersion, installedMinecraft, runtimeReady, deviceAbi) {
        EngineReadinessProbe.inspect(
            File(context.applicationInfo.nativeLibraryDir),
            File(context.filesDir, "minecraft/versions/$selectedVersion/$selectedVersion.jar"),
            engineRuntimeHome,
            deviceAbi
        )
    }
    val engineBlockerMessage = engineReadiness.blockers.joinToString(" • ") { blocker ->
        when (blocker) {
            EngineBlocker.UNSUPPORTED_ABI -> "Arquitetura Android não suportada"
            EngineBlocker.LUNARHAVENX_JNI_MISSING -> "Ponte JNI do LunarHavenX não carregada"
            EngineBlocker.AMETHYST_ENGINE_MISSING -> "Bibliotecas nativas Amethyst/LWJGL ainda ausentes"
            EngineBlocker.ENGINE_BOOTSTRAP_MISSING -> "Inicializador JVM do motor ainda não integrado"
            EngineBlocker.SDL3_RUNTIME_MISSING -> "Biblioteca nativa SDL3 não encontrada"
            EngineBlocker.SDL3_EVENT_API_MISSING -> "API de eventos SDL3 indisponível"
            EngineBlocker.SDL3_ANDROID_GLUE_MISSING -> "SDL3 Android Java glue ainda não empacotado"
            EngineBlocker.SDL3_HOST_NOT_INTEGRATED -> "Ciclo de vida SDL3 e janela nativa ainda não integrados"
            EngineBlocker.SDL_MAIN_ENTRY_MISSING -> "Ponto de entrada SDL_main ainda não implementado"
            EngineBlocker.CLIENT_JAR_MISSING -> "Client JAR da versão ausente"
            EngineBlocker.JAVA_RUNTIME_MISSING -> "Runtime Java ainda não validado"
        }
    }

    LaunchedEffect(Unit) {
        gamepadInput.refreshConnectedDevices()
        runCatching { withContext(Dispatchers.IO) { fetchMinecraftVersions() } }
            .onSuccess { list ->
                versions = list
                if (list.none { it.id == selectedVersion }) {
                    selectedVersion = list.firstOrNull { it.type == "release" }?.id ?: "1.8.9"
                    versionPreferences.edit().putString("selected_version", selectedVersion).apply()
                }
                loading = false
            }
            .onFailure {
                error = "Não foi possível consultar as versões. Confira sua conexão."
                loading = false
            }
    }

    Surface(Modifier.fillMaxSize(), color = Space) {
        Column(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF071944), Space, Color(0xFF09051F)))
            )
        ) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Header(accountName) { selectedTab = "Contas" }
                when (selectedTab) {
                    "Início" -> HomeScreen(
                        selectedVersion = selectedVersion,
                        installedMinecraft = installedMinecraft,
                        installingMinecraft = installingMinecraft,
                        installProgress = installProgress,
                        installMessage = installMessage,
                        selectedJavaMajor = selectedJavaMajor,
                        runtimeAbi = deviceAbi,
                        runtimeReady = runtimeReady,
                        installingRuntime = installingRuntime,
                        runtimeMessage = runtimeMessage,
                        engineReady = engineReadiness.canLaunch,
                        engineBlockers = engineBlockerMessage,
                        onInstallRuntime = {
                            if (!installingRuntime) {
                                installingRuntime = true
                                runtimeMessage = null
                                installScope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        val abi = JavaRuntimeManager.deviceAbi()
                                        val spec = abi?.let { AndroidRuntimeCatalog.find(it, selectedJavaMajor) }
                                        if (spec == null) {
                                            JavaRuntimePackageInstaller.InstallResult.Failure(
                                                "Não há pacote Java $selectedJavaMajor validado para a ABI deste aparelho."
                                            )
                                        } else {
                                            JavaRuntimePackageInstaller(context).install(spec)
                                        }
                                    }
                                    when (result) {
                                        is JavaRuntimePackageInstaller.InstallResult.Success -> {
                                            runtimeReady = true
                                            runtimeMessage = "Java ${result.runtime.javaVersion} instalado e validado para ${result.runtime.abi}."
                                        }
                                        is JavaRuntimePackageInstaller.InstallResult.Failure -> {
                                            runtimeReady = false
                                            runtimeMessage = result.reason
                                        }
                                    }
                                    installingRuntime = false
                                }
                            }
                        },
                        onInstall = {
                            if (!installingMinecraft) {
                                installingMinecraft = true
                                installMessage = null
                                installProgress = null
                                installScope.launch {
                                    runCatching {
                                        withContext(Dispatchers.IO) {
                                            MinecraftVersionInstaller().install(
                                                selectedVersion,
                                                File(context.filesDir, "minecraft")
                                            ) { progress -> installProgress = progress }
                                        }
                                    }.onSuccess {
                                        installedMinecraft = true
                                        installMessage = "Arquivos oficiais do Minecraft Java $selectedVersion instalados e verificados."
                                    }.onFailure { failure ->
                                        installMessage = failure.message ?: "Não foi possível instalar esta versão."
                                    }
                                    installingMinecraft = false
                                }
                            }
                        },
                        onVersions = { selectedTab = "Versões" },
                        onAccounts = { selectedTab = "Contas" }
                    )
                    "Versões" -> VersionsScreen(
                        versions, selectedVersion, loading, error,
                        onSelect = {
                            selectedVersion = it
                            versionPreferences.edit().putString("selected_version", it).apply()
                            selectedTab = "Início"
                        }
                    )
                    "Contas" -> AccountsScreen(microsoftOAuth, onMicrosoftLogin) { accountName = it }
                    "Configurações" -> {
                        MemorySettingsScreen()
                        JavaDiagnosticPanel()
                    }
                    "Controles" -> ControllerScreen(gamepadInput) { selectedTab = "Controles touch" }
                    "Controles touch" -> MobileControlsScreen { selectedTab = "Controles" }
                    else -> InfoPanel(
                        "✦  SOBRE O LUNARHAVENX",
                        "LunarHavenX Client para Android. Um launcher independente, com identidade visual própria e desenvolvimento separado do cliente para Windows."
                    )
                }
                Text(
                    "LUNARHAVENX CLIENT  •  ANDROID  •  0.1.0-DEV",
                    color = Muted.copy(alpha = 0.72f),
                    fontSize = 9.sp,
                    letterSpacing = 1.1.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
            BottomNavigation(selectedTab) { selectedTab = it }
        }
    }
}

@Composable
private fun Header(accountName: String?, onAccountClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).background(
                    Brush.linearGradient(listOf(Blue, Purple)),
                    RoundedCornerShape(15.dp)
                ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_lhx_logo),
                    contentDescription = "Logo LunarHavenX",
                    modifier = Modifier.size(46.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("LUNARHAVENX", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                Text("C L I E N T", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            }
        }
        Column(
            Modifier.background(PanelLight, RoundedCornerShape(14.dp))
                .clickable { onAccountClick() }.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text("CONTA", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(
                (accountName ?: "Sem perfil") + "  ⌄",
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
            )
        }
    }
}

@Composable
private fun HomeScreen(
    selectedVersion: String,
    installedMinecraft: Boolean,
    installingMinecraft: Boolean,
    installProgress: MinecraftVersionInstaller.Progress?,
    installMessage: String?,
    selectedJavaMajor: Int,
    runtimeAbi: String?,
    runtimeReady: Boolean,
    installingRuntime: Boolean,
    runtimeMessage: String?,
    engineReady: Boolean,
    engineBlockers: String,
    onInstallRuntime: () -> Unit,
    onInstall: () -> Unit,
    onVersions: () -> Unit,
    onAccounts: () -> Unit
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Line),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Box(
            Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(Color(0xFF092D78), Color(0xFF17104D), Color(0xFF350D67)))
            ).padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("✦  SUA AVENTURA COMEÇA AQUI", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("LUNARHAVENX", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                Text("Sua melhor experiência em Minecraft, agora no Android.", color = Color(0xFFE0EAFF), fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("∞", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("UM UNIVERSO", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("SEM LIMITES", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("❯", color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Column {
            Text("Versões disponíveis", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Escolha a versão que deseja jogar", color = Muted, fontSize = 11.sp)
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        VersionCard("☾", "Lunar Client", "Versões otimizadas", "1.8.9", Modifier.weight(1f), onVersions)
        VersionCard("♛", "Badlion Client", "Versões aprimoradas", "1.8.9", Modifier.weight(1f), onVersions)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        VersionCard("CM", "CMPACK Client", "Versões melhoradas", "1.8.9", Modifier.weight(1f), onVersions)
        VersionCard("∞", "LunarHavenX", "Versão recomendada", selectedVersion, Modifier.weight(1f), onVersions)
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        border = BorderStroke(1.dp, Line),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("◷  HISTÓRICO DE VERSÕES", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("1.21.1", "1.20.4", "1.19.4", "1.8.9").forEach {
                    Text(it, color = Color.White, fontSize = 10.sp,
                        modifier = Modifier.background(PanelLight, RoundedCornerShape(8.dp)).padding(horizontal = 9.dp, vertical = 8.dp))
                }
            }
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        border = BorderStroke(1.dp, Line),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("📢  NOVIDADES", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("LunarHavenX Client está chegando ao Android!", color = Color.White, fontWeight = FontWeight.Bold)
            Text("Uma experiência independente, com interface própria e recursos desenvolvidos para jogar no celular.", color = Muted, fontSize = 12.sp)
            Text("O motor de jogo ainda está em desenvolvimento.", color = Color(0xFFFFD18B), fontSize = 10.sp)
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        border = BorderStroke(1.dp, Line),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("MINECRAFT JAVA $selectedVersion", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(
                if (installedMinecraft) "Arquivos oficiais instalados neste aparelho."
                else "O jogo ainda não foi instalado neste aparelho.",
                color = Muted, fontSize = 11.sp
            )
            if (installingMinecraft) {
                CircularProgressIndicator(color = Cyan)
                installProgress?.let {
                    Text("Baixando " + it.currentFile + " (" + it.completed + "/" + it.total + ")", color = Muted, fontSize = 10.sp)
                }
            }
            installMessage?.let { Text(it, color = if (installedMinecraft) Cyan else Color(0xFFFFC078), fontSize = 11.sp) }
            Button(
                onClick = onInstall,
                enabled = !installingMinecraft,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Blue, disabledContainerColor = PanelLight)
            ) {
                Text(if (installingMinecraft) "Instalando arquivos..." else if (installedMinecraft) "Verificar / reinstalar arquivos" else "Instalar Minecraft $selectedVersion")
            }
            Divider(color = Line)
            Text("RUNTIME JAVA $selectedJavaMajor • ${runtimeAbi ?: "ABI não suportada"}", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(
                if (runtimeReady) "Runtime Java instalado e metadados validados."
                else "O runtime Java necessário ainda não está instalado.",
                color = Muted, fontSize = 11.sp
            )
            if (installingRuntime) CircularProgressIndicator(color = Cyan)
            runtimeMessage?.let { Text(it, color = if (runtimeReady) Cyan else Color(0xFFFFC078), fontSize = 10.sp) }
            Button(
                onClick = onInstallRuntime,
                enabled = !installingRuntime && !runtimeReady,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = PanelLight, disabledContainerColor = PanelLight)
            ) {
                Text(if (installingRuntime) "Preparando Java..." else if (runtimeReady) "Java pronto" else "Instalar runtime Java $selectedJavaMajor")
            }
            Text(
                if (engineReady) "Motor Android detectado; os testes de inicialização ainda precisam ser concluídos."
                else "Motor bloqueado: $engineBlockers",
                color = Color(0xFFFFD18B),
                fontSize = 10.sp
            )
            Button(
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(disabledContainerColor = PanelLight)
            ) { Text(if (engineReady) "JOGAR — aguardando testes de inicialização" else "JOGAR — motor Android não integrado") }
            Text(
                "Os arquivos do jogo e o Java são etapas preparatórias. Para abrir a partida ainda precisamos integrar o motor Android baseado em LWJGL, suas bibliotecas nativas e a superfície gráfica. O botão Jogar fica bloqueado até essa etapa passar nos testes.",
                color = Color(0xFFFFD18B), fontSize = 10.sp
            )
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onAccounts,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = Blue),
            shape = RoundedCornerShape(12.dp)
        ) { Text("Entrar com conta", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        Button(
            onClick = onVersions,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = PanelLight),
            shape = RoundedCornerShape(12.dp)
        ) { Text("Ver versões", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun VersionCard(
    symbol: String,
    title: String,
    subtitle: String,
    version: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, Line),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(symbol, color = Cyan, fontSize = 30.sp, fontWeight = FontWeight.Black)
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(subtitle, color = Muted, fontSize = 9.sp, textAlign = TextAlign.Center)
            Text(version, color = Color.White, fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().background(PanelLight, RoundedCornerShape(8.dp)).padding(7.dp),
                textAlign = TextAlign.Center)
            Text("SELECIONAR  ›", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun VersionsScreen(
    versions: List<VersionEntry>,
    selectedVersion: String,
    loading: Boolean,
    error: String?,
    onSelect: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("release") }
    Text("VERSÕES DO MINECRAFT JAVA", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    Text("Catálogo oficial: lançamentos e snapshots. A versão escolhida fica salva neste aparelho.", color = Muted, fontSize = 12.sp)
    OutlinedTextField(value = query, onValueChange = { query = it },
        label = { Text("Pesquisar versão (ex.: 1.8.9)") },
        singleLine = true, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf("release" to "Lançamentos", "snapshot" to "Snapshots", "all" to "Todos").forEach { (key, label) ->
            Button(onClick = { filter = key },
                colors = ButtonDefaults.buttonColors(containerColor = if (filter == key) Blue else PanelLight),
                shape = RoundedCornerShape(10.dp)) { Text(label, fontSize = 10.sp) }
        }
    }
    if (loading) CircularProgressIndicator(color = Cyan)
    error?.let { Text(it, color = Color(0xFFFFB4AB)) }
    val filtered = versions.filter {
        (filter == "all" || it.type == filter) && (query.isBlank() || it.id.contains(query.trim(), ignoreCase = true))
    }
    Text(filtered.size.toString() + " versões encontradas", color = Muted, fontSize = 10.sp)
    filtered.take(250).forEach { version ->
        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(11.dp))
            .clickable { onSelect(version.id) }.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(version.id, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(if (version.type == "release") "LANÇAMENTO ESTÁVEL" else "SNAPSHOT / PRÉVIA", color = Muted, fontSize = 9.sp)
            }
            Text(if (version.id == selectedVersion) "SELECIONADA" else "ESCOLHER", color = Cyan, fontSize = 10.sp)
        }
    }
    if (!loading && filtered.isEmpty()) Text("Nenhuma versão corresponde à pesquisa.", color = Muted, fontSize = 12.sp)
}

@Composable
private fun AccountsScreen(
    microsoftOAuth: MicrosoftOAuthClient,
    onMicrosoftLogin: () -> Unit,
    onOfflineProfileChanged: (String?) -> Unit
) {
    val context = LocalContext.current
    var secureVaultReady by remember { mutableStateOf<Boolean?>(null) }
    var savedSession by remember { mutableStateOf<MinecraftSessionRepository.SessionSummary?>(null) }
    LaunchedEffect(context) {
        withContext(Dispatchers.IO) {
            secureVaultReady = AndroidSecureSessionStore(context).isAvailable()
            savedSession = microsoftOAuth.getSavedMinecraftSession()
        }
    }
    val preferences = remember { context.getSharedPreferences("lhx_profile", Context.MODE_PRIVATE) }
    var username by remember { mutableStateOf(preferences.getString("offline_username", "") ?: "") }
    var savedUsername by remember { mutableStateOf(preferences.getString("offline_username", null)) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("CONTAS LUNARHAVENX", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("Gerencie os perfis deste dispositivo. As credenciais nunca devem ser compartilhadas entre launchers.", color = Muted, fontSize = 12.sp)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Line), colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("PERFIL OFFLINE", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Para testes locais ou servidores que permitem autenticação offline. Não concede acesso a servidores que exigem conta autenticada.", color = Muted, fontSize = 11.sp)
                OutlinedTextField(value = username, onValueChange = { value -> username = value.take(16).filter { ch -> ch.isLetterOrDigit() || ch == '_' } }, label = { Text("Nome do jogador") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    val clean = username.trim()
                    if (clean.length in 3..16) {
                        preferences.edit().putString("offline_username", clean).apply()
                        savedUsername = clean
                        onOfflineProfileChanged(clean)
                        message = "Perfil offline salvo neste dispositivo."
                    } else { message = "Use um nome de 3 a 16 letras, números ou sublinhados." }
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Blue)) { Text("Salvar perfil offline") }
                savedUsername?.let { name ->
                    Text("Perfil salvo: $name", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Button(onClick = { preferences.edit().remove("offline_username").apply(); savedUsername = null; username = ""; onOfflineProfileChanged(null); message = "Perfil offline removido." }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = PanelLight)) { Text("Remover perfil") }
                }
                message?.let { Text(it, color = Cyan, fontSize = 11.sp) }
            }
        }
        savedSession?.let { session ->
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Line),
                colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SESSÃO MINECRAFT PROTEGIDA", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Perfil: ${session.profileName}", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Licença Minecraft Java confirmada • Token guardado no Android Keystore.",
                        color = Muted, fontSize = 11.sp)
                    Button(onClick = {
                        microsoftOAuth.clearMinecraftSession()
                        savedSession = null
                        message = "Sessão Minecraft removida deste aparelho."
                    }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = PanelLight)) {
                        Text("Sair da sessão Minecraft")
                    }
                }
            }
        }
        InfoPanel(
            "COFRE SEGURO ANDROID",
            when (secureVaultReady) {
                true -> "Android Keystore disponível. O cofre AES-GCM está pronto para proteger o token Microsoft após a troca OAuth. A proteção por hardware depende do dispositivo."
                false -> "O Android Keystore não pôde ser inicializado neste momento. O login remoto permanecerá desativado até o armazenamento seguro funcionar."
                null -> "Verificando o armazenamento seguro do Android..."
            }
        )
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Line), colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("MICROSOFT — MINECRAFT JAVA", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Login pelo navegador seguro com OAuth 2.0 + PKCE. O aplicativo não recebe sua senha. Esta etapa obtém somente o token Microsoft; a validação Xbox/XSTS, o perfil Minecraft e a licença Java serão etapas separadas.", color = Muted, fontSize = 11.sp)
                Button(
                    onClick = onMicrosoftLogin,
                    enabled = MicrosoftOAuthClient.isConfigured,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue, disabledContainerColor = PanelLight)
                ) { Text(if (MicrosoftOAuthClient.isConfigured) "Entrar com Microsoft" else "Login aguardando configuração", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                Text(
                    if (MicrosoftOAuthClient.isConfigured) "ID público do aplicativo configurado. O fluxo ainda depende da configuração correta no Microsoft Entra."
                    else "Falta configurar o ID público do aplicativo em MICROSOFT_CLIENT_ID. Não coloque client secret: aplicativos Android são clientes públicos.",
                    color = Muted,
                    fontSize = 10.sp
                )
            }
        }
        InfoPanel("XBOX GAME PASS PARA PC", "Não é um tipo separado de login: é uma forma de acesso vinculada à conta Microsoft. O LunarHavenX só mostrará acesso ativo depois de confirmar o entitlement oficial. Assinaturas de console ou celular não serão presumidas como licença Java.")
        InfoPanel("ELY.BY / YGGDRASIL COMPATÍVEL", "Provedor opcional de terceiros, separado da Microsoft. Só será integrado após revisão de segurança e confirmação de compatibilidade do servidor. Nunca use sua senha Microsoft aqui.")
        InfoPanel("PERFIL OFFLINE / LOCAL", "O perfil offline salvo acima serve apenas para testes locais ou servidores configurados para autenticação offline. Não é uma conta autenticada, não comprova propriedade e não entra em servidores que exigem conta oficial.")
        InfoPanel("MOJANG / LEGACY", "Login antigo Mojang não será oferecido como método funcional: a migração para Microsoft terminou em 18 de dezembro de 2023. Contas não migradas não podem concluir a migração oficial.")
        InfoPanel("BEDROCK E CONTAS DE CONSOLE", "Contas Google, Apple, PlayStation e Nintendo podem estar relacionadas à plataforma Bedrock, mas não substituem a autenticação do Minecraft Java. Este cliente Android permanece Java-only, sem ponte Bedrock.")
        InfoPanel("CONTA CENTRAL LUNARHAVENX", "A conta própria será compartilhada entre Android e Windows para sincronizar perfil e preferências. Ela não substitui a conta Microsoft, não concede licença Minecraft e não armazenará senhas ou tokens de jogo.")
        InfoPanel("ESTADO DA AUTENTICAÇÃO", "O fluxo OAuth 2.0 + PKCE, as trocas Xbox Live/XSTS e as consultas de perfil e entitlement Java estão implementados no código. A autenticação real ainda depende do registro Microsoft Entra, do ID público, dos hashes de assinatura corretos e de testes em aparelho. Não insira senhas ou tokens nesta tela.")
    }
}

@Composable
private fun MemorySettingsScreen() {
    val context = LocalContext.current
    val memory = remember(context) {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
    }
    val totalGb = memory.totalMem / (1024.0 * 1024.0 * 1024.0)
    val availableGb = memory.availMem / (1024.0 * 1024.0 * 1024.0)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("⚙  DESEMPENHO E MEMÓRIA", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Line),
            colors = CardDefaults.cardColors(containerColor = Panel)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("MEMÓRIA DO DISPOSITIVO", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("RAM total: %.1f GB".format(totalGb), color = Color.White, fontSize = 15.sp)
                Text("RAM atualmente disponível: %.1f GB".format(availableGb), color = Color.White, fontSize = 15.sp)
                Text(
                    if (memory.lowMemory) "O Android informou que o dispositivo está com pouca memória disponível."
                    else "O Android não sinalizou condição crítica de memória neste momento.",
                    color = if (memory.lowMemory) Color(0xFFFFC078) else Muted,
                    fontSize = 12.sp
                )
            }
        }
        InfoPanel(
            "PERFIS POR VERSÃO",
            "O LunarHavenX terá perfis separados para Minecraft 1.8.9, 1.12.2, 1.16.5, 1.18+ e versões recentes. Cada perfil poderá ajustar memória, resolução e renderização conforme a capacidade do aparelho."
        )
        InfoPanel(
            "ESTADO DA OTIMIZAÇÃO",
            "Esta tela já lê os dados de memória do Android. A reserva de RAM do Minecraft e os ajustes gráficos ainda não são aplicados: dependem da integração e dos testes do motor Java. Não vamos prometer desempenho ou iniciar o jogo antes disso."
        )
    }
}

@Composable
private fun InfoPanel(title: String, body: String) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Line),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, color = Cyan, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(body, color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun BottomNavigation(selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF050D24))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        listOf("Início" to "⌂", "Versões" to "▤", "Controles" to "🎮", "Configurações" to "⚙", "Sobre" to "ⓘ").forEach { (label, symbol) ->
            val active = selected == label
            Column(
                Modifier.weight(1f).clickable { onSelect(label) }
                    .background(if (active) Color(0xFF0757C8) else Color.Transparent, RoundedCornerShape(12.dp))
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(symbol, color = if (active) Color.White else Muted, fontSize = 19.sp)
                Text(label, color = if (active) Color.White else Muted, fontSize = 9.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

private data class VersionEntry(val id: String, val type: String, val releaseTime: String)

private fun fetchMinecraftVersions(): List<VersionEntry> {
    val connection = URL("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")
        .openConnection() as HttpURLConnection
    connection.connectTimeout = 12_000
    connection.readTimeout = 20_000
    connection.requestMethod = "GET"
    return try {
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val versions = JSONObject(body).getJSONArray("versions")
        buildList {
            for (index in 0 until versions.length()) {
                val item = versions.getJSONObject(index)
                val type = item.optString("type")
                if (type == "release" || type == "snapshot") {
                    add(VersionEntry(item.getString("id"), type, item.optString("releaseTime")))
                }
            }
        }
    } finally {
        connection.disconnect()
    }
}
