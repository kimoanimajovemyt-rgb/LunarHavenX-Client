package com.lunarhavenx.launcher.desktop;

import com.lunarhavenx.launcher.core.LaunchService;
import com.lunarhavenx.launcher.core.LauncherConfig;
import com.lunarhavenx.launcher.core.Platform;
import com.lunarhavenx.launcher.core.auth.Account;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Teste de fumaça de inicialização, só para CI e desenvolvimento ("--smoke-test"):
 * baixa tudo, inicia o Minecraft 1.8.9 com o cliente LunarHavenX (SEM Forge) usando uma conta de teste
 * OFFLINE (sem token real, não entra em servidores) e confere em quais etapas o jogo chegou.
 * Não é exposto na interface gráfica.
 */
final class SmokeTest {
    private SmokeTest() { }

    /** LHX_SELFTEST=1: o cliente dirige o jogo sozinho (telas, mundo, HUD, cliques, recarga de recursos). */
    static final boolean SELFTEST = "1".equals(System.getenv("LHX_SELFTEST"));
    static final AtomicBoolean forge = new AtomicBoolean();
    static final AtomicBoolean tweaker = new AtomicBoolean();
    static final AtomicBoolean brand = new AtomicBoolean();
    static final AtomicBoolean user = new AtomicBoolean();
    static final AtomicBoolean lwjgl = new AtomicBoolean();
    static final AtomicBoolean crash = new AtomicBoolean();
    static final AtomicBoolean jvmFail = new AtomicBoolean();
    // ganchos do cliente (Marco 2): cada um é impresso pelo cliente/injetor quando dispara
    static final AtomicBoolean resources = new AtomicBoolean();
    static final AtomicBoolean started = new AtomicBoolean();
    static final AtomicBoolean loadingScreen = new AtomicBoolean();
    static final AtomicBoolean tick = new AtomicBoolean();
    static final AtomicBoolean stMenu = new AtomicBoolean();
    static final AtomicBoolean stWorld = new AtomicBoolean();
    static final AtomicBoolean stHud = new AtomicBoolean();
    static final AtomicBoolean stClicks = new AtomicBoolean();
    static final AtomicBoolean stKeys = new AtomicBoolean();
    static final AtomicBoolean stRes = new AtomicBoolean();
    static final AtomicBoolean stDone = new AtomicBoolean();
    static final AtomicBoolean stFail = new AtomicBoolean();
    static final AtomicBoolean hookWarn = new AtomicBoolean();
    static final AtomicBoolean missingRes = new AtomicBoolean();
    static final java.util.concurrent.atomic.AtomicInteger hooksInstalled = new java.util.concurrent.atomic.AtomicInteger();

    /** Classifica uma linha de saída do jogo (público no pacote para teste). */
    static void scan(String line) {
        if (line == null) return;
        String l = line.toLowerCase(Locale.ROOT);
        if (l.startsWith("comando:") || l.startsWith("java:") || l.startsWith("mod instalado") || l.startsWith("aviso")) return;
        if (l.contains("forge mod loader") || l.contains("fmltweaker") || l.contains("[fml]")) forge.set(true);
        if (l.contains("[lunarhavenx] cliente") && l.contains("ativo")) tweaker.set(true);
        if (l.contains("[lunarhavenx] marca do cliente aplicada")) brand.set(true);
        if (l.contains("[lunarhavenx] gancho instalado:")) hooksInstalled.incrementAndGet();
        if (l.contains("[lunarhavenx] aviso") ) hookWarn.set(true);
        if (l.contains("[lunarhavenx] gancho: recursos registrados")) resources.set(true);
        if (l.contains("[lunarhavenx] gancho: jogo iniciado")) started.set(true);
        if (l.contains("[lunarhavenx] gancho: tela de carregamento")) loadingScreen.set(true);
        if (l.contains("[lunarhavenx] gancho: tick ativo")) tick.set(true);
        if (l.contains("lunarhavenx") && (l.contains("filenotfound") || l.contains("missing texture") || l.contains("failed to load texture")
                || l.contains("unable to load"))) missingRes.set(true);
        if (l.contains("[lunarhavenx] selftest:")) {
            if (l.contains("falha")) stFail.set(true);
            if (l.contains("menu principal aberto")) stMenu.set(true);
            if (l.contains("selftest: no mundo")) stWorld.set(true);
            if (l.contains("hud desenhado no mundo: true")) stHud.set(true);
            if (l.contains("cliques contados pelo gancho: ") && !l.endsWith(": 0")) stClicks.set(true);
            if (l.contains("teclas lunarhavenx na lista de controles: ") && !l.endsWith(": 0")) stKeys.set(true);
            if (l.contains("depois de recarregar (f3+t): true")) stRes.set(true);
            if (l.contains("concluído")) stDone.set(true);
        }
        if (l.contains("setting user:")) user.set(true);
        if (l.contains("lwjgl version")) lwjgl.set(true);
        if (l.contains("---- minecraft crash report ----")) crash.set(true);
        if (l.contains("could not create the java virtual machine") || l.contains("could not find or load main class")
                || l.contains("unrecognized vm option")) jvmFail.set(true);
    }

    static int run() {
        Path root = Platform.dataDir();
        LauncherConfig cfg = LauncherConfig.load(root);
        cfg.standalone = true;
        cfg.useForge = false;
        cfg.ramMb = 1536;
        Account a = new Account();
        a.name = "LHXSmoke";
        a.uuid = "00000000000000000000000000000000";
        a.accessToken = "0";
        a.accessExpiresAt = Long.MAX_VALUE / 4;
        long t0 = System.currentTimeMillis();
        Process p = null;
        try {
            LaunchService svc = new LaunchService(root, cfg);
            p = svc.prepareAndLaunch(a,
                    (text, f) -> System.out.println("[progresso] " + text),
                    line -> { System.out.println(line); scan(line); });
            long deadline = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(SELFTEST ? 8 : 4);
            Long userAt = null;
            while (System.currentTimeMillis() < deadline) {
                if (crash.get() || jvmFail.get() || !p.isAlive()) break;
                if (user.get() && userAt == null) userAt = System.currentTimeMillis();
                if (SELFTEST) {
                    if (stDone.get() || stFail.get()) break;
                } else if (userAt != null && System.currentTimeMillis() - userAt > 30_000) break;
                Thread.sleep(500);
            }
            boolean alive = p.isAlive();
            System.out.println();
            System.out.println("==== RESULTADO DO TESTE DE INICIALIZAÇÃO (" + (System.currentTimeMillis() - t0) / 1000 + " s) ====");
            System.out.println("Tweaker LunarHavenX ativo .. " + tweaker.get());
            System.out.println("Marca aplicada no bytecode . " + brand.get());
            System.out.println("Minecraft definiu usuário .. " + user.get());
            System.out.println("LWJGL inicializou .......... " + lwjgl.get());
            System.out.println("Forge presente (deve ser false) " + forge.get());
            System.out.println("Crash report ............... " + crash.get());
            System.out.println("Falha da JVM ............... " + jvmFail.get());
            System.out.println("Processo ainda vivo ........ " + alive);
            System.out.println("Ganchos instalados ......... " + hooksInstalled.get());
            System.out.println("Avisos do injetor (deve ser false) " + hookWarn.get());
            System.out.println("Recursos próprios registrados " + resources.get());
            System.out.println("Cliente iniciou (teclas) ... " + started.get());
            System.out.println("Tela LunarHavenX aberta .... " + loadingScreen.get());
            System.out.println("Tick do cliente ativo ...... " + tick.get());
            System.out.println("Recurso próprio faltando (deve ser false) " + missingRes.get());
            if (SELFTEST) {
                System.out.println("-- autoteste dentro do jogo --");
                System.out.println("Menu principal LunarHavenX . " + stMenu.get());
                System.out.println("Entrou no mundo de teste ... " + stWorld.get());
                System.out.println("HUD desenhado no mundo ..... " + stHud.get());
                System.out.println("Cliques contados (CPS) ..... " + stClicks.get());
                System.out.println("Teclas na lista de controles " + stKeys.get());
                System.out.println("Recursos após recarregar ... " + stRes.get());
                System.out.println("Autoteste concluído ........ " + stDone.get());
                System.out.println("Falha no autoteste (deve ser false) " + stFail.get());
            }
            boolean selfOk = !SELFTEST || (stMenu.get() && stWorld.get() && stHud.get() && stClicks.get() && stKeys.get()
                    && stRes.get() && stDone.get() && !stFail.get());
            boolean ok = selfOk && tweaker.get() && user.get() && !forge.get() && !crash.get() && !jvmFail.get() && alive
                    && hooksInstalled.get() >= 7 && !hookWarn.get() && resources.get() && started.get()
                    && loadingScreen.get() && tick.get();
            if (ok && !brand.get()) System.out.println("AVISO: a marca não foi aplicada (ClientBrandRetriever pode ser ofuscada).");
            System.out.println(ok ? "PASSOU" : "FALHOU");
            return ok ? 0 : 1;
        } catch (Exception e) {
            e.printStackTrace(System.out);
            System.out.println("FALHOU: " + e);
            return 1;
        } finally {
            if (p != null) p.destroyForcibly();
        }
    }
}
