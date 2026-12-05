package com.lunarhavenx.legacy;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Modelo Java 8 de layout HUD: posições independentes e aparência global. */
public final class LegacyHudLayout {
    public static final class Position {
        private final int x;
        private final int y;
        public Position(int x, int y) {
            this.x = clamp(x, 0, 8192);
            this.y = clamp(y, 0, 8192);
        }
        public int getX() { return x; }
        public int getY() { return y; }
    }

    private boolean enabled = true;
    private int scale = 100;
    private int opacity = 78;
    private final Map<String, Position> positions = new LinkedHashMap<String, Position>();

    public synchronized boolean isEnabled() { return enabled; }
    public synchronized void setEnabled(boolean value) { enabled = value; }
    public synchronized int getScale() { return scale; }
    public synchronized void setScale(int value) { scale = clamp(value, 50, 150); }
    public synchronized int getOpacity() { return opacity; }
    public synchronized void setOpacity(int value) { opacity = clamp(value, 10, 100); }

    public synchronized void setPosition(String id, int x, int y) {
        positions.put(validId(id), new Position(x, y));
    }

    public synchronized Position getPosition(String id, int defaultX, int defaultY) {
        Position value = positions.get(validId(id));
        return value == null ? new Position(defaultX, defaultY) : value;
    }

    public synchronized Map<String, Position> getPositions() {
        return Collections.unmodifiableMap(new LinkedHashMap<String, Position>(positions));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String validId(String id) {
        if (id == null || !id.matches("[a-z0-9][a-z0-9._-]{1,63}")) {
            throw new IllegalArgumentException("ID de widget inválido");
        }
        return id;
    }
}
