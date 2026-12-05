package com.lunarhavenx.client.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Properties;

/** Persistência atômica e independente de plataforma das preferências LHX. */
public final class ClientSettingsStore {
    private final Path file;

    public ClientSettingsStore(Path gameDirectory) {
        this.file = gameDirectory.resolve("config").resolve("lunarhavenx").resolve("client.properties");
    }

    public ClientSettings load() throws IOException {
        ClientSettings settings = new ClientSettings();
        if (!Files.isRegularFile(file)) return settings;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) { p.load(in); }
        settings.setHudEnabled(Boolean.parseBoolean(p.getProperty("hud.enabled", "true")));
        settings.setHudScale(parseInt(p, "hud.scale", 100));
        settings.setHudOpacity(parseInt(p, "hud.opacity", 78));
        settings.setHudX(parseInt(p, "hud.x", 8));
        settings.setHudY(parseInt(p, "hud.y", 8));
        String color = p.getProperty("hud.accent", "#D92735");
        try { settings.setAccentColor(color); } catch (IllegalArgumentException ignored) { }
        for (String key : p.stringPropertyNames()) {
            if (key.startsWith("widget.")) {
                String id = key.substring("widget.".length());
                String[] xy = p.getProperty(key, "0,0").split(",", 2);
                if (xy.length == 2) {
                    try { settings.setWidgetPosition(id, Integer.parseInt(xy[0]), Integer.parseInt(xy[1])); }
                    catch (IllegalArgumentException ignored) { }
                }
            }
            if (key.startsWith("module.")) {
                String id = key.substring("module.".length());
                try { settings.setModuleEnabled(id, Boolean.parseBoolean(p.getProperty(key))); }
                catch (IllegalArgumentException ignored) { }
            }
        }
        return settings;
    }

    public void save(ClientSettings settings) throws IOException {
        Path parent = file.getParent();
        Files.createDirectories(parent);
        Properties p = new Properties();
        p.setProperty("hud.enabled", Boolean.toString(settings.isHudEnabled()));
        p.setProperty("hud.scale", Integer.toString(settings.getHudScale()));
        p.setProperty("hud.opacity", Integer.toString(settings.getHudOpacity()));
        p.setProperty("hud.x", Integer.toString(settings.getHudX()));
        p.setProperty("hud.y", Integer.toString(settings.getHudY()));
        p.setProperty("hud.accent", settings.getAccentColor());
        for (Map.Entry<String, Boolean> entry : settings.getModuleStates().entrySet()) {
            p.setProperty("module." + entry.getKey(), Boolean.toString(entry.getValue()));
        }
        for (Map.Entry<String, HudWidgetPosition> entry : settings.getWidgetPositions().entrySet()) {
            HudWidgetPosition position = entry.getValue();
            p.setProperty("widget." + entry.getKey(), position.x() + "," + position.y());
        }
        Path temp = Files.createTempFile(parent, "client-", ".tmp");
        boolean moved = false;
        try {
            try (OutputStream out = Files.newOutputStream(temp)) {
                p.store(out, "LunarHavenX native client settings");
            }
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            moved = true;
        } finally {
            if (!moved) Files.deleteIfExists(temp);
        }
    }

    private static int parseInt(Properties p, String key, int fallback) {
        try { return Integer.parseInt(p.getProperty(key, Integer.toString(fallback))); }
        catch (NumberFormatException ignored) { return fallback; }
    }
}
