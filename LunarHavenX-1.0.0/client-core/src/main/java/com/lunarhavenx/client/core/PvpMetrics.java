package com.lunarhavenx.client.core;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.Set;

/**
 * Coleta métricas locais para HUD PvP. Não injeta entradas nem altera a jogabilidade.
 * O adaptador da versão do Minecraft deve alimentar cliques, teclas, FPS e ping.
 */
public final class PvpMetrics {
    public enum MouseButton { LEFT, RIGHT }
    public enum Key { FORWARD, LEFT, BACK, RIGHT, JUMP, SNEAK, SPRINT }

    public record Snapshot(int leftCps, int rightCps, int fps, int pingMs, Set<Key> pressedKeys) {
        public Snapshot {
            pressedKeys = Set.copyOf(pressedKeys);
        }
    }

    private static final long CPS_WINDOW_MS = 1_000L;
    private static final int MAX_RECORDED_CLICKS = 128;
    private final Deque<Long> leftClicks = new ArrayDeque<>();
    private final Deque<Long> rightClicks = new ArrayDeque<>();
    private final EnumSet<Key> pressedKeys = EnumSet.noneOf(Key.class);
    private int fps;
    private int pingMs = -1;

    public synchronized void recordClick(MouseButton button, long monotonicMillis) {
        if (button == null || monotonicMillis < 0) return;
        Deque<Long> target = button == MouseButton.LEFT ? leftClicks : rightClicks;
        target.addLast(monotonicMillis);
        while (target.size() > MAX_RECORDED_CLICKS) target.removeFirst();
        prune(target, monotonicMillis);
    }

    public synchronized void setKeyPressed(Key key, boolean pressed) {
        if (key == null) return;
        if (pressed) pressedKeys.add(key);
        else pressedKeys.remove(key);
    }

    public synchronized void setFps(int value) {
        fps = Math.max(0, value);
    }

    /** -1 representa ping ainda indisponível; valores negativos diferentes são normalizados. */
    public synchronized void setPingMs(int value) {
        pingMs = value < 0 ? -1 : Math.min(value, 600_000);
    }

    public synchronized Snapshot snapshot(long monotonicMillis) {
        prune(leftClicks, monotonicMillis);
        prune(rightClicks, monotonicMillis);
        return new Snapshot(leftClicks.size(), rightClicks.size(), fps, pingMs, pressedKeys);
    }

    private static void prune(Deque<Long> clicks, long now) {
        while (!clicks.isEmpty() && (now < clicks.peekFirst() || now - clicks.peekFirst() >= CPS_WINDOW_MS)) {
            clicks.removeFirst();
        }
    }
}
