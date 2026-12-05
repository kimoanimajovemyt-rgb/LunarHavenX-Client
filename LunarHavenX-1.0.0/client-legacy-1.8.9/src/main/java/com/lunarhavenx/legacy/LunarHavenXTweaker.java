package com.lunarhavenx.legacy;

import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.LaunchClassLoader;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Entry point próprio do LunarHavenX para o LaunchWrapper do Minecraft 1.8.9.
 * Não depende de Forge nem de um modloader instalado pelo jogador.
 */
public final class LunarHavenXTweaker implements ITweaker {
    private List<String> launchArguments = new ArrayList<String>();

    @Override
    public void acceptOptions(List<String> args, File gameDir, File assetsDir, String profile) {
        launchArguments = args == null ? new ArrayList<String>() : new ArrayList<String>(args);
        if (gameDir != null) System.setProperty("lunarhavenx.gameDir", gameDir.getAbsolutePath());
        if (assetsDir != null) System.setProperty("lunarhavenx.assetsDir", assetsDir.getAbsolutePath());
        if (profile != null) System.setProperty("lunarhavenx.profile", profile);
    }

    @Override
    public void injectIntoClassLoader(LaunchClassLoader classLoader) {
        classLoader.registerTransformer("com.lunarhavenx.legacy.LegacyBootstrapTransformer");
    }

    @Override
    public String getLaunchTarget() {
        return "net.minecraft.client.main.Main";
    }

    @Override
    public String[] getLaunchArguments() {
        return launchArguments.toArray(new String[launchArguments.size()]);
    }
}
