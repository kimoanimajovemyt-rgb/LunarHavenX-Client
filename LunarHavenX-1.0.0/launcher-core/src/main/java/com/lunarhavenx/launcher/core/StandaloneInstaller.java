package com.lunarhavenx.launcher.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Instala o cliente LunarHavenX SEM Forge: cria a versão "LunarHavenX-1.8.9", que herda do Minecraft 1.8.9
 * e inicia pelo LaunchWrapper da Mojang com o tweaker do cliente ({@code --tweakClass}).
 */
public final class StandaloneInstaller {
    private StandaloneInstaller() { }

    public static final String VERSION_ID = "LunarHavenX-1.8.9";
    public static final String TWEAK_CLASS = "com.lunarhavenx.client.tweak.LHXTweaker";
    public static final String LAUNCH_MAIN = "net.minecraft.launchwrapper.Launch";
    public static final String CLIENT_GROUP = "com.lunarhavenx";
    public static final String CLIENT_ARTIFACT = "client";

    /** Versão do cliente a partir do nome do arquivo LunarHavenX-Standalone-&lt;versão&gt;.jar. */
    public static String versionFromJarName(String fileName) {
        String prefix = "LunarHavenX-Standalone-";
        if (!fileName.startsWith(prefix) || !fileName.endsWith(".jar")) {
            throw new IllegalArgumentException("Nome de JAR inesperado: " + fileName);
        }
        return fileName.substring(prefix.length(), fileName.length() - 4);
    }

    /** Monta o JSON da versão. {@code vanillaArgs} é o minecraftArguments do 1.8.9. */
    public static Map<String, Object> buildVersionJson(String vanillaArgs, String clientVersion) {
        if (vanillaArgs == null || vanillaArgs.trim().isEmpty()) {
            throw new IllegalArgumentException("minecraftArguments do Minecraft 1.8.9 ausente");
        }
        Map<String, Object> j = new LinkedHashMap<>();
        j.put("id", VERSION_ID);
        j.put("inheritsFrom", ForgeInstaller.MC);
        j.put("type", "release");
        j.put("mainClass", LAUNCH_MAIN);
        j.put("minecraftArguments", vanillaArgs.trim() + " --tweakClass " + TWEAK_CLASS);
        List<Object> libs = new ArrayList<>();
        libs.add(lib("net.minecraft:launchwrapper:1.12", "https://libraries.minecraft.net/"));
        libs.add(lib("org.ow2.asm:asm-all:5.0.3", "https://repo1.maven.org/maven2/"));
        // O JAR do cliente é copiado localmente (sem URL de download).
        Map<String, Object> self = new LinkedHashMap<>();
        self.put("name", CLIENT_GROUP + ":" + CLIENT_ARTIFACT + ":" + clientVersion);
        libs.add(self);
        j.put("libraries", libs);
        return j;
    }

    private static Map<String, Object> lib(String name, String url) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("url", url);
        return m;
    }

    /** Copia o JAR do cliente para libraries/ e grava o JSON da versão. Devolve o id da versão. */
    public static String ensureInstalled(Path root, Path clientJar, Progress p) throws IOException {
        VersionManager vm = new VersionManager(root);
        vm.ensureVanillaJson(ForgeInstaller.MC, p);
        Map<String, Object> vanilla = Json.obj(Json.parse(new String(
                Files.readAllBytes(vm.versionJsonPath(ForgeInstaller.MC)), StandardCharsets.UTF_8)));
        String vanillaArgs = vanilla == null ? null : Json.str(vanilla, "minecraftArguments");
        String version = versionFromJarName(clientJar.getFileName().toString());

        Path dest = vm.librariesDir().resolve(VersionManager.mavenPath(CLIENT_GROUP + ":" + CLIENT_ARTIFACT + ":" + version, null));
        Files.createDirectories(dest.getParent());
        Files.copy(clientJar, dest, StandardCopyOption.REPLACE_EXISTING);

        Path json = vm.versionJsonPath(VERSION_ID);
        Files.createDirectories(json.getParent());
        Files.write(json, Json.write(buildVersionJson(vanillaArgs, version)).getBytes(StandardCharsets.UTF_8));
        return VERSION_ID;
    }
}
