package com.lunarhavenx.client.tweak;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.LaunchClassLoader;

/**
 * Ponto de entrada do cliente LunarHavenX SEM Forge.
 *
 * O launcher inicia o jogo com {@code net.minecraft.launchwrapper.Launch --tweakClass <esta classe>}.
 * O LaunchWrapper (da própria Mojang) carrega este tweaker, que registra os transformadores de
 * bytecode do cliente e depois entrega o controle ao {@code net.minecraft.client.main.Main} do Minecraft.
 *
 * Marco 1: nenhuma referência direta a classes do Minecraft aqui (evita depender de nomes ofuscados).
 */
public final class LHXTweaker implements ITweaker {
    public static final String NAME = "LunarHavenX";
    public static final String VERSION = "0.6.0-alpha";

    private List<String> args = new ArrayList<String>();

    @Override
    public void acceptOptions(List<String> args, File gameDir, File assetsDir, String profile) {
        // O LaunchWrapper consome --version/--gameDir/--assetsDir; precisamos devolvê-los ao jogo.
        this.args = new ArrayList<String>(args);
        addIfMissing("--version", profile);
        addIfMissing("--assetsDir", assetsDir == null ? null : assetsDir.getAbsolutePath());
        addIfMissing("--gameDir", gameDir == null ? null : gameDir.getAbsolutePath());
    }

    private void addIfMissing(String flag, String value) {
        if (value != null && !args.contains(flag)) {
            args.add(flag);
            args.add(value);
        }
    }

    @Override
    public void injectIntoClassLoader(LaunchClassLoader classLoader) {
        // As classes do cliente são carregadas pelo carregador do sistema, sem passar pelos transformadores.
        classLoader.addClassLoaderExclusion("com.lunarhavenx.client.tweak.");
        classLoader.registerTransformer("com.lunarhavenx.client.tweak.BrandTransformer");
        classLoader.registerTransformer("com.lunarhavenx.client.tweak.HookTransformer");
        System.out.println("[" + NAME + "] cliente " + VERSION + " ativo (sem Forge).");
    }

    @Override
    public String getLaunchTarget() {
        return "net.minecraft.client.main.Main";
    }

    @Override
    public String[] getLaunchArguments() {
        return args.toArray(new String[0]);
    }
}
