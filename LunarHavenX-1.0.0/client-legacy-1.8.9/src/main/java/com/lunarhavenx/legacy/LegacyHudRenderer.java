package com.lunarhavenx.legacy;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * HUD mínimo para o cliente vanilla 1.8.9.
 *
 * A renderização usa reflexão sobre os nomes obfuscados fixados para 1.8.9,
 * evitando compilar contra classes proprietárias do Minecraft. O hook é chamado
 * ao final de GuiIngame.renderGameOverlay, no thread de renderização.
 */
public final class LegacyHudRenderer {
    private static final long WINDOW_MS = 1_000L;
    private static final Deque<Long> LEFT_CLICKS = new ArrayDeque<Long>();
    private static final Deque<Long> RIGHT_CLICKS = new ArrayDeque<Long>();
    private static long fpsWindowStart;
    private static int frames;
    private static int fps;
    private static volatile boolean enabled = true;
    private static boolean rightShiftWasDown;
    private static volatile String lastRenderError;

    private LegacyHudRenderer() { }

    public static void recordClick(boolean left) {
        long now = System.nanoTime() / 1_000_000L;
        synchronized (LEFT_CLICKS) {
            Deque<Long> clicks = left ? LEFT_CLICKS : RIGHT_CLICKS;
            clicks.addLast(Long.valueOf(now));
            prune(clicks, now);
            while (clicks.size() > 64) clicks.removeFirst();
        }
    }

    public static void render(Object gui, float partialTicks) {
        if (gui == null) return;
        long now = System.nanoTime() / 1_000_000L;
        updateFps(now);

        try {
            // O cliente 1.8.9 usa LWJGL 2; consulta reflexiva evita dependência
            // de compilação adicional no módulo Java 8.
            pollToggleKey();

            if (!enabled) return;
            int left;
            int right;
            synchronized (LEFT_CLICKS) {
                prune(LEFT_CLICKS, now);
                prune(RIGHT_CLICKS, now);
                left = LEFT_CLICKS.size();
                right = RIGHT_CLICKS.size();
            }

            ClassLoader loader = gui.getClass().getClassLoader();
            Class<?> minecraftClass = loader.loadClass("ave");
            Method getMinecraft = minecraftClass.getDeclaredMethod("A");
            getMinecraft.setAccessible(true);
            Object minecraft = getMinecraft.invoke(null);
            if (minecraft == null) return;

            // MCP 1.8.9: Minecraft.fontRendererObj -> campo obfuscado "k".
            Field fontField = minecraftClass.getDeclaredField("k");
            fontField.setAccessible(true);
            Object fontRenderer = fontField.get(minecraft);
            if (fontRenderer == null) return;

            // MCP 1.8.9: FontRenderer.drawString(String,float,float,int,boolean).
            Method draw = fontRenderer.getClass().getDeclaredMethod(
                    "a", String.class, Float.TYPE, Float.TYPE, Integer.TYPE, Boolean.TYPE);
            draw.setAccessible(true);
            draw.invoke(fontRenderer, "LunarHavenX  |  1.8.9", Float.valueOf(8.0F),
                    Float.valueOf(8.0F), Integer.valueOf(0xFFFF5555), Boolean.TRUE);
            draw.invoke(fontRenderer, "FPS " + fps + "   CPS " + left + " | " + right,
                    Float.valueOf(8.0F), Float.valueOf(19.0F),
                    Integer.valueOf(0xFFFFFFFF), Boolean.TRUE);
            lastRenderError = null;
        } catch (Throwable error) {
            // Não derruba o jogo por falha opcional do HUD. O diagnóstico fica
            // disponível no log, sem imprimir a cada frame.
            String message = error.getClass().getSimpleName() + ": " + error.getMessage();
            if (!message.equals(lastRenderError)) {
                System.err.println("[LunarHavenX] HUD 1.8.9 indisponível: " + message);
                lastRenderError = message;
            }
        }
    }

    private static void updateFps(long now) {
        if (fpsWindowStart == 0L) fpsWindowStart = now;
        frames++;
        long elapsed = now - fpsWindowStart;
        if (elapsed >= WINDOW_MS) {
            fps = (int) Math.round(frames * 1000.0D / Math.max(1L, elapsed));
            frames = 0;
            fpsWindowStart = now;
        }
    }

    private static void prune(Deque<Long> clicks, long now) {
        while (!clicks.isEmpty() && (now < clicks.peekFirst().longValue()
                || now - clicks.peekFirst().longValue() >= WINDOW_MS)) {
            clicks.removeFirst();
        }
    }

    private static void pollToggleKey() {
        try {
            Class<?> keyboard = Class.forName("org.lwjgl.input.Keyboard", false,
                    LegacyHudRenderer.class.getClassLoader());
            Method isKeyDown = keyboard.getMethod("isKeyDown", Integer.TYPE);
            // LWJGL 2 Keyboard.KEY_RSHIFT = 54.
            boolean down = ((Boolean) isKeyDown.invoke(null, Integer.valueOf(54))).booleanValue();
            if (down && !rightShiftWasDown) enabled = !enabled;
            rightShiftWasDown = down;
        } catch (Throwable ignored) {
            // Se o ambiente não expuser LWJGL 2, o HUD continua no estado atual.
        }
    }

    public static boolean isEnabled() { return enabled; }
    public static int getFps() { return fps; }
}
