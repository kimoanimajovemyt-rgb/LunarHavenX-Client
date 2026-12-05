package com.lunarhavenx.legacy;

import java.util.concurrent.atomic.AtomicBoolean;

/** Inicialização do runtime e coleta local de métricas PvP não invasivas. */
public final class LegacyClientBootstrap {
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);

    private LegacyClientBootstrap() { }

    public static void onGameStart() {
        if (!STARTED.compareAndSet(false, true)) return;
        System.out.println("[LunarHavenX] Runtime legado 1.8.9 inicializado.");
        System.out.println("[LunarHavenX] HUD: FPS e CPS | Right Shift alterna a exibição.");
    }

    public static void onMouseClick(boolean left) {
        LegacyHudRenderer.recordClick(left);
    }

    public static boolean isStarted() {
        return STARTED.get();
    }
}
