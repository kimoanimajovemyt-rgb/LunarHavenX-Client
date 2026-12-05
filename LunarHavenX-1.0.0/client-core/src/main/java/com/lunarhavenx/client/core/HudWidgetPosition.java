package com.lunarhavenx.client.core;

/** Posição individual de um widget, em coordenadas lógicas da interface. */
public record HudWidgetPosition(int x, int y) {
    public HudWidgetPosition {
        x = clamp(x);
        y = clamp(y);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(8192, value));
    }
}
