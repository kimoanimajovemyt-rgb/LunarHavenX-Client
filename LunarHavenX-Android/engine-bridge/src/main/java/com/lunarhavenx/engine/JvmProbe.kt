package com.lunarhavenx.engine

import java.io.File

/**
 * Marco A do motor: carrega o Java 8 ARM64 DENTRO do app e confere que ele responde.
 *
 * A parte nativa (liblunarhavenx_jvm.so, codigo proprio em cpp/jvm_probe.cpp) abre libjvm.so,
 * cria a JVM por JNI e le propriedades do sistema. Cada passo e gravado em arquivo, para que um
 * crash do processo ainda deixe o ultimo passo atingido registrado.
 *
 * Limite conhecido: a JVM do HotSpot so pode ser criada UMA vez por processo; para repetir o
 * teste e preciso fechar e reabrir o app.
 */
object JvmProbe {
    const val SUCCESS_MARKER = "--- resultado: OK ---"
    private const val LIBRARY = "lunarhavenx_jvm"

    data class Result(val ok: Boolean, val report: String)

    @Volatile
    private var ranInThisProcess = false

    fun logFile(workDir: File): File = File(workDir, "jvm-probe.log")

    /** Log da execucao anterior (inclusive uma que terminou com o app morto), ou null. */
    fun previousLog(workDir: File): String? =
        logFile(workDir).takeIf { it.isFile && it.length() > 0L }?.let { runCatching { it.readText() }.getOrNull() }

    fun reportIndicatesSuccess(report: String): Boolean = report.contains(SUCCESS_MARKER)

    /** Deve ser chamado fora da thread principal. */
    fun run(javaHome: File, workDir: File): Result {
        if (ranInThisProcess) {
            return Result(
                ok = false,
                report = "A JVM ja foi criada neste processo. Feche o app por completo e abra de novo para repetir o teste."
            )
        }
        if (!javaHome.isDirectory) {
            return Result(false, "Runtime Java nao encontrado em ${javaHome.path}.")
        }
        try {
            System.loadLibrary(LIBRARY)
        } catch (error: UnsatisfiedLinkError) {
            return Result(false, "Nao foi possivel carregar lib$LIBRARY.so: ${error.message}")
        }
        val tmp = File(workDir, "jvm-tmp").apply { mkdirs() }
        val log = logFile(workDir)
        log.delete()
        ranInThisProcess = true
        val report = nativeProbe(javaHome.absolutePath, tmp.absolutePath, log.absolutePath)
        return Result(reportIndicatesSuccess(report), report)
    }

    @JvmStatic
    private external fun nativeProbe(javaHome: String, tmpDir: String, logPath: String): String
}
