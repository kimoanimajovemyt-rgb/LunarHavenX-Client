package com.lunarhavenx.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lunarhavenx.engine.JvmProbe

private val DiagPanel = Color(0xFF081632)
private val DiagCyan = Color(0xFF39D9FF)
private val DiagMuted = Color(0xFFB2C5E8)
private val DiagLine = Color(0xFF164A91)

/**
 * Marco A: baixa o Java 8 ARM64 (pacote fixado, SHA-256 conferido), extrai e carrega a JVM dentro do app.
 * O resultado aparece na tela para poder ser copiado e enviado. Nao inicia o Minecraft.
 */
@Composable
internal fun JavaDiagnosticPanel() {
    val context = LocalContext.current
    var running by remember { mutableStateOf(false) }
    var output by remember {
        mutableStateOf(
            JvmProbe.previousLog(context.filesDir)
                ?.let { "Log da execução anterior (se terminar sem a linha de resultado, o app morreu nesse passo):\n$it" }
                ?: ""
        )
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, DiagLine),
        colors = CardDefaults.cardColors(containerColor = DiagPanel)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("DIAGNÓSTICO DO JAVA (MARCO A)", color = DiagCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(
                "Baixa o Java 8 ARM64 (cerca de 28 MB, verificado por SHA-256), carrega a JVM dentro do app e lê a versão. " +
                    "Não inicia o Minecraft. Só roda uma vez por abertura do app: para repetir, feche o app por completo.",
                color = DiagMuted,
                fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    enabled = !running,
                    onClick = {
                        running = true
                        output = "Executando… (o download pode levar um minuto)"
                        val app = context.applicationContext
                        Thread(null, {
                            val text = runJavaDiagnostic(app)
                            Handler(Looper.getMainLooper()).post {
                                output = text
                                running = false
                            }
                        }, "lhx-java-diagnostic", 16L * 1024 * 1024).start()
                    }
                ) { Text(if (running) "Executando…" else "Testar Java agora") }
                Button(
                    enabled = output.isNotBlank(),
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Diagnóstico LunarHavenX", output))
                    }
                ) { Text("Copiar resultado") }
            }
            if (output.isNotBlank()) {
                SelectionContainer {
                    Text(output, color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

/** Roda fora da thread principal e devolve o relatório completo. */
internal fun runJavaDiagnostic(context: Context): String {
    val lines = StringBuilder()
    fun note(text: String) { lines.append(text).append('\n') }

    note("LunarHavenX diagnóstico do Java")
    note("aparelho: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    note("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")

    val abi = JavaRuntimeManager.deviceAbi()
    if (abi != JavaRuntimeManager.ABI_ARM64) {
        note("Este teste só existe para arm64-v8a (ABI preferida deste aparelho: $abi).")
        return lines.toString()
    }

    val javaMajor = 8
    val home = JavaRuntimeManager.runtimeHome(context, abi, javaMajor)
    var check = JavaRuntimeManager.inspect(home, abi, javaMajor)
    if (check.installed) {
        note("Java $javaMajor já instalado: ${check.info?.javaVersion}")
    } else {
        note("Java $javaMajor ainda não instalado (${check.reason}). Baixando…")
        val spec = AndroidRuntimeCatalog.find(abi, javaMajor)
        if (spec == null) {
            note("Não há pacote Java $javaMajor para $abi no catálogo.")
            return lines.toString()
        }
        when (val result = JavaRuntimePackageInstaller(context).install(spec)) {
            is JavaRuntimePackageInstaller.InstallResult.Success -> note("Instalado: ${result.runtime.javaVersion}")
            is JavaRuntimePackageInstaller.InstallResult.Failure -> {
                note("FALHA ao instalar o Java: ${result.reason}")
                return lines.toString()
            }
        }
        check = JavaRuntimeManager.inspect(home, abi, javaMajor)
    }
    if (!check.installed) {
        note("O runtime não passou na verificação: ${check.reason}")
        return lines.toString()
    }

    note("--- carregando a JVM dentro do app ---")
    val result = JvmProbe.run(home, context.filesDir)
    note(result.report.trimEnd())
    return lines.toString()
}
