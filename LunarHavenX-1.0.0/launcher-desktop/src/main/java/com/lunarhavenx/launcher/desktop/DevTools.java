package com.lunarhavenx.launcher.desktop;

import com.lunarhavenx.launcher.core.ForgeInstaller;
import com.lunarhavenx.launcher.core.VersionManager;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Ferramentas de desenvolvimento ("--prepare-dev &lt;pasta&gt;"), só para build/CI:
 * baixa o Minecraft 1.8.9 vanilla e suas bibliotecas e escreve, na pasta indicada,
 * "minecraft.jar" (cópia do client.jar) e "libs.txt" (uma biblioteca por linha, sem o client.jar),
 * usados para compilar o cliente sem Forge.
 */
final class DevTools {
    private DevTools() { }

    static int prepareDev(String outDir) {
        try {
            Path out = Paths.get(outDir).toAbsolutePath();
            Files.createDirectories(out);
            Path root = out.resolve("mcroot");
            VersionManager vm = new VersionManager(root);
            com.lunarhavenx.launcher.core.Progress p = (t, f) -> System.out.println("[dev] " + t);
            vm.ensureVanillaJson(ForgeInstaller.MC, p);
            VersionManager.Resolved r = vm.resolve(vm.loadMerged(ForgeInstaller.MC), new HashSet<String>());
            vm.ensureClientJar(r, p);
            vm.ensureLibraries(r, p);
            Files.copy(r.clientJar, out.resolve("minecraft.jar"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            List<String> libs = new ArrayList<>();
            for (VersionManager.Lib l : r.classpath) libs.add(l.file.toString());
            Files.write(out.resolve("libs.txt"), libs, StandardCharsets.UTF_8);
            System.out.println("[dev] OK: " + out.resolve("minecraft.jar") + " + " + libs.size() + " bibliotecas");
            return 0;
        } catch (Exception e) {
            e.printStackTrace();
            return 1;
        }
    }

    /**
     * "--check-install": faz tudo que o launcher faz antes de abrir o jogo (Java 8, Minecraft, bibliotecas,
     * natives, assets, cliente LunarHavenX) e confere o comando, sem iniciar o Minecraft. Serve para validar
     * o launcher em Windows/macOS no CI, onde não há OpenGL para rodar o jogo.
     */
    static int checkInstall() {
        try {
            java.nio.file.Path root = com.lunarhavenx.launcher.core.Platform.dataDir();
            com.lunarhavenx.launcher.core.LauncherConfig cfg = com.lunarhavenx.launcher.core.LauncherConfig.load(root);
            cfg.standalone = true;
            cfg.useForge = false;
            cfg.ramMb = 1536;
            com.lunarhavenx.launcher.core.auth.Account a = new com.lunarhavenx.launcher.core.auth.Account();
            a.name = "LHXCheck";
            a.uuid = "00000000000000000000000000000000";
            a.accessToken = "0";
            a.accessExpiresAt = Long.MAX_VALUE / 4;
            com.lunarhavenx.launcher.core.LaunchService svc = new com.lunarhavenx.launcher.core.LaunchService(root, cfg);
            java.util.concurrent.atomic.AtomicInteger lastPct = new java.util.concurrent.atomic.AtomicInteger(-10);
            List<String> cmd = svc.prepareCommand(a, (t, f) -> {
                int pct = f < 0 ? -1 : (int) (f * 100);
                if (pct < 0 || pct / 10 != lastPct.get() / 10) { System.out.println("[check] " + t + (pct >= 0 ? " " + pct + "%" : "")); lastPct.set(pct); }
            }, line -> System.out.println("[check] " + line));
            System.out.println("[check] sistema: " + System.getProperty("os.name") + " " + System.getProperty("os.arch"));
            System.out.println("[check] comando: " + com.lunarhavenx.launcher.core.LaunchEngine.redact(cmd, a));
            boolean ok = true;
            java.io.File javaExe = new java.io.File(cmd.get(0));
            System.out.println("[check] java existe: " + javaExe.isFile());
            ok &= javaExe.isFile();
            int cp = cmd.indexOf("-cp");
            if (cp < 0) cp = cmd.indexOf("-classpath");
            int missing = 0, entries = 0;
            boolean hasClient = false;
            if (cp >= 0) {
                for (String e : cmd.get(cp + 1).split(java.io.File.pathSeparator)) {
                    entries++;
                    if (!new java.io.File(e).isFile()) { missing++; System.out.println("[check] FALTA no classpath: " + e); }
                    if (e.replace('\\', '/').contains("com/lunarhavenx/client/")) hasClient = true;
                }
            }
            System.out.println("[check] classpath: " + entries + " entradas, " + missing + " faltando, cliente LunarHavenX incluído: " + hasClient);
            ok &= cp >= 0 && missing == 0 && hasClient;
            boolean tweak = cmd.contains("--tweakClass") && cmd.contains("com.lunarhavenx.client.tweak.LHXTweaker");
            boolean noForge = cmd.stream().noneMatch(x -> x.toLowerCase().contains("forge") || x.contains("FMLTweaker"));
            System.out.println("[check] tweaker LunarHavenX no comando: " + tweak + "; sem Forge: " + noForge);
            ok &= tweak && noForge;
            String nativesDir = null;
            for (String x : cmd) if (x.startsWith("-Djava.library.path=")) nativesDir = x.substring("-Djava.library.path=".length());
            int libs = 0;
            if (nativesDir != null) {
                java.io.File[] fs = new java.io.File(nativesDir).listFiles();
                if (fs != null) for (java.io.File f : fs) {
                    String n = f.getName().toLowerCase();
                    if (n.endsWith(".dll") || n.endsWith(".so") || n.endsWith(".dylib") || n.endsWith(".jnilib")) libs++;
                }
            }
            System.out.println("[check] bibliotecas nativas (LWJGL) extraídas: " + libs);
            ok &= libs > 0;
            System.out.println(ok ? "[check] PASSOU" : "[check] FALHOU");
            return ok ? 0 : 1;
        } catch (Exception e) {
            e.printStackTrace(System.out);
            System.out.println("[check] FALHOU: " + e);
            return 1;
        }
    }
}
