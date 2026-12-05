package com.lunarhavenx.legacy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Properties;

/** Persistência atômica do HUD legado, compatível com Java 8. */
public final class LegacyHudLayoutStore {
    private final Path file;

    public LegacyHudLayoutStore(Path gameDirectory) {
        if (gameDirectory == null) throw new IllegalArgumentException("Diretório do jogo obrigatório");
        this.file = gameDirectory.resolve("config").resolve("lunarhavenx").resolve("hud-1.8.9.properties");
    }

    public LegacyHudLayout load() throws IOException {
        LegacyHudLayout layout = new LegacyHudLayout();
        if (!Files.isRegularFile(file)) return layout;
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file)) { properties.load(input); }
        layout.setEnabled(Boolean.parseBoolean(properties.getProperty("hud.enabled", "true")));
        layout.setScale(parse(properties, "hud.scale", 100));
        layout.setOpacity(parse(properties, "hud.opacity", 78));
        for (String key : properties.stringPropertyNames()) {
            if (!key.startsWith("widget.")) continue;
            String id = key.substring("widget.".length());
            String[] xy = properties.getProperty(key, "").split(",", 2);
            if (xy.length != 2) continue;
            try {
                layout.setPosition(id, Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
            } catch (IllegalArgumentException ignored) {
                // Ignora apenas a entrada inválida e mantém as demais preferências.
            }
        }
        return layout;
    }

    public void save(LegacyHudLayout layout) throws IOException {
        if (layout == null) throw new IllegalArgumentException("Layout obrigatório");
        Path parent = file.getParent();
        Files.createDirectories(parent);
        Properties properties = new Properties();
        properties.setProperty("hud.enabled", Boolean.toString(layout.isEnabled()));
        properties.setProperty("hud.scale", Integer.toString(layout.getScale()));
        properties.setProperty("hud.opacity", Integer.toString(layout.getOpacity()));
        for (Map.Entry<String, LegacyHudLayout.Position> entry : layout.getPositions().entrySet()) {
            LegacyHudLayout.Position position = entry.getValue();
            properties.setProperty("widget." + entry.getKey(), position.getX() + "," + position.getY());
        }
        Path temporary = Files.createTempFile(parent, "hud-", ".tmp");
        boolean moved = false;
        try {
            try (OutputStream output = Files.newOutputStream(temporary)) {
                properties.store(output, "LunarHavenX Minecraft 1.8.9 HUD");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            moved = true;
        } finally {
            if (!moved) Files.deleteIfExists(temporary);
        }
    }

    private static int parse(Properties properties, String key, int fallback) {
        try { return Integer.parseInt(properties.getProperty(key, Integer.toString(fallback))); }
        catch (NumberFormatException ignored) { return fallback; }
    }
}
