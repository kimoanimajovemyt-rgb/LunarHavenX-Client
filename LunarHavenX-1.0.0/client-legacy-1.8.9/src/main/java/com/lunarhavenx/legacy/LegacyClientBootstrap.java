package com.lunarhavenx.legacy;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Inicialização mínima executada dentro do processo Minecraft.
 * Ainda não registra HUD nem coleta métricas: esses hooks dependem da próxima
 * etapa de integração específica do bytecode 1.8.9.
 */
public final class LegacyClientBootstrap {
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);

    private LegacyClientBootstrap() { }

    public static void onGameStart() {
        if (!STARTED.compareAndSet(false, true)) return;
        System.out.println("[LunarHavenX] Runtime legado 1.8.9 inicializado.");
        System.out.println("[LunarHavenX] Bridge de métricas aguardando integração dos hooks do jogo.");
    }

    public static boolean isStarted() {
        return STARTED.get();
    }
}
