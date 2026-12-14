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
}
