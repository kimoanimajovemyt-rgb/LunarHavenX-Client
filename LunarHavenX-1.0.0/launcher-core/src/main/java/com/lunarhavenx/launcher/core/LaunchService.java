package com.lunarhavenx.launcher.core;

import com.lunarhavenx.launcher.core.auth.Account;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.function.Consumer;

/** Orquestra: Java 8 → versão → Forge → bibliotecas → assets → mod LunarHavenX → processo do jogo. */
public final class LaunchService {
    private final Path root;
    private final LauncherConfig config;

    public LaunchService(Path root, LauncherConfig config) { this.root = root; this.config = config; }

    public Path instanceDir() { return root.resolve("instances").resolve("default"); }

    /** Resultado de {@link #prepare}: comando pronto e pasta do jogo. */
    private static final class Prepared {
        List<String> cmd;
        Path game;
    }

    public Process prepareAndLaunch(Account account, Progress p, Consumer<String> log) throws IOException {
        Prepared pr = prepare(account, p, log);
        p.update("Iniciando Minecraft…", 1.0);
        return LaunchEngine.launch(pr.cmd, pr.game, account, log);
    }

    /** Baixa e instala tudo (Java, jogo, bibliotecas, natives, assets, cliente) e devolve o comando, sem iniciar o jogo. */
    public List<String> prepareCommand(Account account, Progress p, Consumer<String> log) throws IOException {
        return prepare(account, p, log).cmd;
    }

    private Prepared prepare(Account account, Progress p, Consumer<String> log) throws IOException {
        VersionManager vm = new VersionManager(root);
        Path java = JavaRuntime.find8(root, config.javaPath, p);
        log.accept("Java: " + java);

        vm.ensureVanillaJson(ForgeInstaller.MC, p);
        String versionId = ForgeInstaller.MC;
        if (config.standalone) {
            Path clientJar = findClientJar("LunarHavenX-Standalone-*.jar");
            if (clientJar == null) {
                throw new IOException("JAR do cliente LunarHavenX (LunarHavenX-Standalone-*.jar) não encontrado na pasta 'client'.");
            }
            log.accept("Cliente: " + clientJar.getFileName());
            versionId = StandaloneInstaller.ensureInstalled(root, clientJar, p);
        } else if (config.useForge) {
            versionId = ForgeInstaller.ensureInstalled(root, p);
        }

        VersionManager.Resolved r = vm.resolve(vm.loadMerged(versionId), new java.util.HashSet<String>());
        vm.ensureClientJar(r, p);
        vm.ensureLibraries(r, p);
        Path natives = root.resolve("versions").resolve(versionId).resolve("natives");
        vm.extractNatives(r, natives);
        VersionManager.AssetInfo assets = vm.ensureAssets(r.json, p);

        Path game = instanceDir();
        Files.createDirectories(game);
        if (!config.standalone && config.useForge) {
            Files.createDirectories(game.resolve("mods"));
            installClientMod(game.resolve("mods"), log);
        }

        LaunchEngine.Options o = new LaunchEngine.Options();
        o.java = java; o.gameDir = game; o.nativesDir = natives; o.account = account;
        o.ramMb = config.ramMb; o.extraJvmArgs = config.extraJvmArgs; o.assets = assets; o.versionId = versionId;
        Prepared out = new Prepared();
        out.cmd = LaunchEngine.buildCommand(r, o);
        out.game = game;
        return out;
    }

    /** Procura um JAR em LHX_CLIENT_DIR, ./client ou ao lado do launcher; devolve o de nome mais alto. */
    static Path findClientJar(String glob) throws IOException {
        List<Path> dirs = new java.util.ArrayList<>();
        String env = System.getenv("LHX_CLIENT_DIR");
        if (env != null) dirs.add(Paths.get(env));
        dirs.add(Paths.get("client"));
        try {
            Path self = Paths.get(LaunchService.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path base = Files.isDirectory(self) ? self : self.getParent();
            dirs.add(base.resolve("client"));
            if (base.getParent() != null) dirs.add(base.getParent().resolve("client"));
        } catch (Exception ignored) { }
        Path found = null;
        for (Path d : dirs) {
            if (!Files.isDirectory(d)) continue;
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(d, glob)) {
                for (Path j : ds) if (found == null || j.getFileName().toString().compareTo(found.getFileName().toString()) > 0) found = j;
            }
            if (found != null) break;
        }
        return found;
    }

    /** Copia o JAR do mod Forge (modo legado) para mods/. */
    void installClientMod(Path modsDir, Consumer<String> log) throws IOException {
        Path found = findClientJar("LunarHavenX-Client-*.jar");
        if (found == null) { log.accept("AVISO: JAR do cliente LunarHavenX não encontrado (pasta 'client'); iniciando sem o mod."); return; }
        try (DirectoryStream<Path> old = Files.newDirectoryStream(modsDir, "LunarHavenX-Client-*.jar")) {
            for (Path o : old) Files.deleteIfExists(o);
        }
        Files.copy(found, modsDir.resolve(found.getFileName()), StandardCopyOption.REPLACE_EXISTING);
        log.accept("Mod instalado: " + found.getFileName());
    }
}
