package com.lunarhavenx.launcher.core;

import com.lunarhavenx.launcher.core.auth.Account;
import com.lunarhavenx.launcher.core.auth.ElyByAuth;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/** Orquestra versões vanilla oficiais, runtimes, bibliotecas, assets e início do jogo. */
public final class LaunchService {
    private final Path root;
    private final LauncherConfig config;

    public LaunchService(Path root, LauncherConfig config) { this.root = root; this.config = config; }
    public Path instanceDir() { return root.resolve("instances").resolve("default"); }

    public static int requiredJavaMajor(String version) {
        String[] p = version.split("\\.");
        int minor = p.length > 1 ? Integer.parseInt(p[1]) : 0;
        int patch = p.length > 2 ? Integer.parseInt(p[2].replaceAll("[^0-9].*$", "")) : 0;
        if (minor >= 21 || (minor == 20 && patch >= 5)) return 21;
        if (minor >= 18 || minor == 20) return 17;
        if (minor == 17) return 17;
        return 8;
    }

    public Process prepareAndLaunch(Account account, Progress p, Consumer<String> log) throws IOException {
        String versionId = config.minecraftVersion == null || config.minecraftVersion.trim().isEmpty()
                ? "1.8.9" : config.minecraftVersion.trim();
        if (!versionId.matches("[0-9]+\\.[0-9]+(\\.[0-9]+)?")) throw new IOException("Versão inválida: " + versionId);
        int javaMajor = requiredJavaMajor(versionId);
        VersionManager vm = new VersionManager(root);
        Path java = JavaRuntime.find(root, config.javaPath, javaMajor, p);
        log.accept("Minecraft " + versionId + " | Java " + javaMajor + ": " + java);
        vm.ensureVanillaJson(versionId, p);
        VersionManager.Resolved r = vm.resolve(vm.loadMerged(versionId), new java.util.HashSet<String>());
        vm.ensureClientJar(r, p);
        vm.ensureLibraries(r, p);
        Path natives = root.resolve("versions").resolve(versionId).resolve("natives");
        vm.extractNatives(r, natives);
        VersionManager.AssetInfo assets = vm.ensureAssets(r.json, p);

        Path game = instanceDir();
        Files.createDirectories(game);
        LaunchEngine.Options o = new LaunchEngine.Options();
        o.java = java; o.gameDir = game; o.nativesDir = natives; o.account = account;
        o.ramMb = config.ramMb;
        o.performanceProfile = config.performanceProfile;
        if ("LOW_MEMORY".equals(config.performanceProfile)) o.ramMb = Math.min(o.ramMb, 2048);
        if ("COMPATIBILITY".equals(config.performanceProfile)) o.ramMb = Math.min(o.ramMb, 3072);
        o.extraJvmArgs = config.extraJvmArgs; o.assets = assets; o.versionId = versionId;
        if (account.isElyBy() || account.isLunarHavenX()) {
            p.update("Preparando autenticação " + (account.isElyBy() ? "Ely.by" : "LunarHavenX") + "…", -1);
            o.authlibInjector = new ElyByAuth().ensureInjector(root);
            o.authlibInjectorServer = account.isElyBy() ? "ely.by" : account.authServer;
        }
        List<String> cmd = LaunchEngine.buildCommand(r, o);
        p.update("Iniciando Minecraft " + versionId + "…", 1.0);
        return LaunchEngine.launch(cmd, game, account, log);
    }
}