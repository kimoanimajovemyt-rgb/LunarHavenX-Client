package com.lunarhavenx.client.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Configurações portáveis do cliente; não depende de Minecraft, Forge ou Fabric. */
public final class ClientSettings {
    private boolean hudEnabled = true;
    private int hudScale = 100;
    private int hudOpacity = 78;
    private int hudX = 8;
    private int hudY = 8;
    private String accentColor = "#D92735";
    private final Map<String, Boolean> moduleStates = new LinkedHashMap<>();
    private final Map<String, HudWidgetPosition> widgetPositions = new LinkedHashMap<>();

    public synchronized boolean isHudEnabled() { return hudEnabled; }
    public synchronized void setHudEnabled(boolean enabled) { hudEnabled = enabled; }

    public synchronized int getHudScale() { return hudScale; }
    public synchronized void setHudScale(int scale) { hudScale = clamp(scale, 50, 150); }

    public synchronized int getHudOpacity() { return hudOpacity; }
    public synchronized void setHudOpacity(int opacity) { hudOpacity = clamp(opacity, 10, 100); }

    public synchronized int getHudX() { return hudX; }
    public synchronized void setHudX(int x) { hudX = clamp(x, 0, 8192); }

    public synchronized int getHudY() { return hudY; }
    public synchronized void setHudY(int y) { hudY = clamp(y, 0, 8192); }

    public synchronized String getAccentColor() { return accentColor; }
    public synchronized void setAccentColor(String color) {
        if (color == null || !color.matches("#[0-9A-Fa-f]{6}")) {
            throw new IllegalArgumentException("Cor deve usar o formato #RRGGBB");
        }
        accentColor = color.toUpperCase(java.util.Locale.ROOT);
    }

    public synchronized void setModuleEnabled(String id, boolean enabled) {
        moduleStates.put(validId(id), enabled);
    }

    public synchronized boolean isModuleEnabled(HudModule module) {
        return moduleStates.getOrDefault(validId(module.id()), module.enabledByDefault());
    }

    public synchronized void setWidgetPosition(String id, int x, int y) {
        widgetPositions.put(validId(id), new HudWidgetPosition(x, y));
    }

    public synchronized HudWidgetPosition getWidgetPosition(String id, int defaultX, int defaultY) {
        return widgetPositions.getOrDefault(validId(id), new HudWidgetPosition(defaultX, defaultY));
    }

    public synchronized Map<String, HudWidgetPosition> getWidgetPositions() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(widgetPositions));
    }

    public synchronized Map<String, Boolean> getModuleStates() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(moduleStates));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String validId(String id) {
        if (id == null || !id.matches("[a-z0-9][a-z0-9._-]{1,63}")) {
            throw new IllegalArgumentException("ID de módulo inválido");
        }
        return id;
    }
}
