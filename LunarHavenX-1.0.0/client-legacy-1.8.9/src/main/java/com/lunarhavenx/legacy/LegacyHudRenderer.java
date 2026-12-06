package com.lunarhavenx.legacy;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Paths;

/** Renderização e edição do HUD para o runtime vanilla 1.8.9. */
public final class LegacyHudRenderer {
    private static final long WINDOW_MS = 1000L;
    private static final FrameStability FRAME_STABILITY = new FrameStability();
    private static final AdaptivePerformanceAdvisor ADAPTIVE_ADVISOR = new AdaptivePerformanceAdvisor();
    private static final LegacyPerformanceController PERFORMANCE_CONTROLLER = new LegacyPerformanceController();
    private static final java.util.Deque<Long> LEFT = new java.util.ArrayDeque<Long>();
    private static final java.util.Deque<Long> RIGHT = new java.util.ArrayDeque<Long>();
    private static final LegacyHudLayout LAYOUT = new LegacyHudLayout();
    private static final LegacyHudEditorController EDITOR = new LegacyHudEditorController();
    private static final LegacyHudLayoutStore STORE = new LegacyHudLayoutStore(
            Paths.get(System.getProperty("user.home", "."), ".lunarhavenx", "minecraft-1.8.9"));
    private static long fpsStart;
    private static int frames;
    private static int fps;
    private static boolean rightShiftWasDown;
    private static boolean rightControlWasDown;
    private static boolean mouseWasDown;
    private static boolean scaleDownWasDown;
    private static boolean scaleUpWasDown;
    private static boolean opacityDownWasDown;
    private static boolean opacityUpWasDown;
    private static boolean editorOpen;
    private static boolean dirty;
    private static String lastError;
    private static volatile boolean enabled = true;

    static {
        try {
            LegacyHudLayout saved = STORE.load();
            LAYOUT.setEnabled(saved.isEnabled());
            LAYOUT.setScale(saved.getScale());
            LAYOUT.setOpacity(saved.getOpacity());
            for (java.util.Map.Entry<String, LegacyHudLayout.Position> entry : saved.getPositions().entrySet()) {
                LegacyHudLayout.Position p = entry.getValue();
                LAYOUT.setPosition(entry.getKey(), p.getX(), p.getY());
            }
            enabled = LAYOUT.isEnabled();
        } catch (Throwable error) {
            System.err.println("[LunarHavenX] Não foi possível carregar o layout HUD: " + error);
        }
    }

    private LegacyHudRenderer() { }

    public static void recordClick(boolean left) {
        long now = System.nanoTime() / 1000000L;
        synchronized (LEFT) {
            java.util.Deque<Long> queue = left ? LEFT : RIGHT;
            queue.addLast(Long.valueOf(now));
            prune(queue, now);
            while (queue.size() > 64) queue.removeFirst();
        }
    }

    public static void render(Object gui, float partialTicks) {
        if (gui == null) return;
        long frameNowNs = System.nanoTime();
        long now = frameNowNs / 1000000L;
        updateFps(now);
        FRAME_STABILITY.record(frameNowNs);
        AdaptivePerformanceAdvisor.Recommendation adaptiveRecommendation = ADAPTIVE_ADVISOR.update(
                frameNowNs, FRAME_STABILITY.getSampleCount(), FRAME_STABILITY.getP95TenthsMs(),
                FRAME_STABILITY.getSlowFramePercent());
        try {
            pollKeys();
            int left;
            int right;
            synchronized (LEFT) {
                prune(LEFT, now);
                prune(RIGHT, now);
                left = LEFT.size();
                right = RIGHT.size();
            }
            Object minecraft = getMinecraft(gui.getClass().getClassLoader());
            if (minecraft == null) return;
            PERFORMANCE_CONTROLLER.request(adaptiveRecommendation);
            PERFORMANCE_CONTROLLER.processOnGameThread(minecraft);
            Object font = getField(minecraft, "k");
            if (font == null) return;
            int width = scaledDimension(minecraft, true);
            int height = scaledDimension(minecraft, false);
            if (editorOpen) updateMouse(minecraft, width, height, font);
            if (!enabled && !editorOpen) return;

            String title = "LunarHavenX | 1.8.9";
            String fpsText = "FPS " + fps + " | P95 " + FRAME_STABILITY.getP95MillisText() + "ms";
            String stabilityText = FRAME_STABILITY.getStatus() + " | QUEDAS " + FRAME_STABILITY.getSlowFramePercent()
                    + "% | AUTO: " + (adaptiveRecommendation == AdaptivePerformanceAdvisor.Recommendation.REDUCE_VISUALS
                    ? "ECONOMIA" : "NORMAL");
            String cpsText = "CPS " + left + " | " + right;
            drawWidget(font, "brand", title, 0xFFFF5555, 8, 8);
            drawWidget(font, "fps", fpsText, 0xFFFFFFFF, 8, 20);
            drawWidget(font, "cps", cpsText, 0xFFFFFFFF, 8, 32);
            drawWidget(font, "stability", stabilityText, 0xFFFFFFFF, 8, 44);
            if (editorOpen) {
                drawText(font, "EDITOR HUD  |  Arraste os widgets  |  CTRL direito fecha",
                        8, Math.max(4, height - 14), 0xFFFFFF55);
                drawText(font, "RSHIFT: HUD  |  [ ]: escala  |  , .: opacidade  |  Escala: " + LAYOUT.getScale()
                        + "%  |  Opacidade: " + LAYOUT.getOpacity() + "%  |  Salvo automaticamente",
                        8, Math.max(4, height - 26), 0xFFDDDDDD);
            }
            lastError = null;
        } catch (Throwable error) {
            String message = error.getClass().getSimpleName() + ": " + error.getMessage();
            if (!message.equals(lastError)) {
                System.err.println("[LunarHavenX] HUD 1.8.9: " + message);
                lastError = message;
            }
        }
    }

    private static void drawWidget(Object font, String id, String text, int color, int dx, int dy) throws Exception {
        if (!enabled && !editorOpen) return;
        LegacyHudLayout.Position p = LAYOUT.getPosition(id, dx, dy);
        int alpha = (color >>> 24) & 255;
        alpha = alpha * LAYOUT.getOpacity() / 100;
        int finalColor = (color & 0x00FFFFFF) | (alpha << 24);
        float scale = LAYOUT.getScale() / 100.0F;
        Class<?> gl = Class.forName("org.lwjgl.opengl.GL11");
        gl.getMethod("glPushMatrix").invoke(null);
        try {
            gl.getMethod("glTranslatef", Float.TYPE, Float.TYPE, Float.TYPE)
                    .invoke(null, (float)p.getX(), (float)p.getY(), 0.0F);
            gl.getMethod("glScalef", Float.TYPE, Float.TYPE, Float.TYPE)
                    .invoke(null, scale, scale, 1.0F);
            drawText(font, text, 0, 0, finalColor);
        } finally {
            gl.getMethod("glPopMatrix").invoke(null);
        }
    }

    private static void drawText(Object font, String text, int x, int y, int color) throws Exception {
        Method draw = findMethod(font.getClass(), "a",
                new Class<?>[] {String.class, Float.TYPE, Float.TYPE, Integer.TYPE, Boolean.TYPE});
        if (draw == null) throw new NoSuchMethodException("FontRenderer.drawString");
        draw.setAccessible(true);
        draw.invoke(font, text, Float.valueOf(x), Float.valueOf(y), Integer.valueOf(color), Boolean.TRUE);
    }

    private static void updateMouse(Object minecraft, int width, int height, Object font) throws Exception {
        Class<?> mouse = Class.forName("org.lwjgl.input.Mouse");
        int displayWidth = ((Integer)getField(minecraft, "d")).intValue();
        int displayHeight = ((Integer)getField(minecraft, "e")).intValue();
        if (displayWidth < 1 || displayHeight < 1) return;
        int mx = ((Integer)mouse.getMethod("getX").invoke(null)).intValue() * width / displayWidth;
        int my = height - 1 - ((Integer)mouse.getMethod("getY").invoke(null)).intValue() * height / displayHeight;
        boolean down = ((Boolean)mouse.getMethod("isButtonDown", Integer.TYPE).invoke(null, 0)).booleanValue();
        if (down && !mouseWasDown) {
            String[] ids = new String[] {"cps", "stability", "fps", "brand"};
            for (String id : ids) {
                LegacyHudLayout.Position p = LAYOUT.getPosition(id, 8, 8);
                String sample = sampleFor(id);
                int w = textWidth(font, sample);
                int h = 10;
                float scale = LAYOUT.getScale() / 100.0F;
                if (EDITOR.beginDrag(LAYOUT, id, mx, my,
                        Math.max(8, (int)Math.ceil(w * scale)), Math.max(8, (int)Math.ceil(h * scale)))) break;
            }
        }
        if (down && EDITOR.isDragging()) {
            String id = EDITOR.getDraggingWidget();
            int widgetWidth = Math.max(8, (int)(textWidth(font, sampleFor(id)) * LAYOUT.getScale() / 100.0F));
            EDITOR.dragTo(LAYOUT, mx, my, width, height, widgetWidth, 12);
            dirty = true;
        }
        if (!down && mouseWasDown && EDITOR.isDragging()) {
            EDITOR.endDrag();
            saveLayout();
        }
        mouseWasDown = down;
    }

    private static String sampleFor(String id) {
        if ("fps".equals(id)) return "FPS 9999";
        if ("cps".equals(id)) return "CPS 99 | 99";
        if ("stability".equals(id)) return "ESTÁVEL | QUEDAS 99%";
        return "LunarHavenX | 1.8.9";
    }

    private static int textWidth(Object font, String text) {
        try {
            Method method = findMethod(font.getClass(), "a", new Class<?>[] {String.class});
            if (method != null) return ((Integer)method.invoke(font, text)).intValue();
        } catch (Throwable ignored) { }
        return text.length() * 6;
    }

    private static void pollKeys() {
        try {
            Class<?> keyboard = Class.forName("org.lwjgl.input.Keyboard");
            Method downMethod = keyboard.getMethod("isKeyDown", Integer.TYPE);
            boolean shift = ((Boolean)downMethod.invoke(null, 54)).booleanValue();
            boolean control = ((Boolean)downMethod.invoke(null, 157)).booleanValue();
            boolean scaleDown = ((Boolean)downMethod.invoke(null, 26)).booleanValue();
            boolean scaleUp = ((Boolean)downMethod.invoke(null, 27)).booleanValue();
            boolean opacityDown = ((Boolean)downMethod.invoke(null, 51)).booleanValue();
            boolean opacityUp = ((Boolean)downMethod.invoke(null, 52)).booleanValue();
            if (shift && !rightShiftWasDown) {
                enabled = !enabled;
                LAYOUT.setEnabled(enabled);
                dirty = true;
                saveLayout();
            }
            if (control && !rightControlWasDown) {
                editorOpen = !editorOpen;
                if (!editorOpen && EDITOR.isDragging()) {
                    EDITOR.endDrag();
                    saveLayout();
                }
            }
            if (editorOpen) {
                if (scaleDown && !scaleDownWasDown) { LAYOUT.setScale(LAYOUT.getScale() - 5); dirty = true; }
                if (scaleUp && !scaleUpWasDown) { LAYOUT.setScale(LAYOUT.getScale() + 5); dirty = true; }
                if (opacityDown && !opacityDownWasDown) { LAYOUT.setOpacity(LAYOUT.getOpacity() - 5); dirty = true; }
                if (opacityUp && !opacityUpWasDown) { LAYOUT.setOpacity(LAYOUT.getOpacity() + 5); dirty = true; }
                if (dirty) saveLayout();
            }
            rightShiftWasDown = shift;
            rightControlWasDown = control;
            scaleDownWasDown = scaleDown;
            scaleUpWasDown = scaleUp;
            opacityDownWasDown = opacityDown;
            opacityUpWasDown = opacityUp;
        } catch (Throwable ignored) { }
    }

    private static void saveLayout() {
        if (!dirty && enabled == LAYOUT.isEnabled()) return;
        try {
            LAYOUT.setEnabled(enabled);
            STORE.save(LAYOUT);
            dirty = false;
        } catch (Throwable error) {
            System.err.println("[LunarHavenX] Falha ao salvar HUD: " + error);
        }
    }

    private static Object getMinecraft(ClassLoader loader) throws Exception {
        Class<?> type = loader.loadClass("ave");
        Method method = type.getDeclaredMethod("A");
        method.setAccessible(true);
        return method.invoke(null);
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static int scaledDimension(Object minecraft, boolean horizontal) throws Exception {
        int display = ((Integer)getField(minecraft, horizontal ? "d" : "e")).intValue();
        int scaleFactor = 1;
        try {
            Class<?> resolution = Class.forName("avr", true, minecraft.getClass().getClassLoader());
            Object scaled = resolution.getConstructor(minecraft.getClass()).newInstance(minecraft);
            Method getter = resolution.getMethod(horizontal ? "a" : "b");
            return ((Integer)getter.invoke(scaled)).intValue();
        } catch (Throwable unavailable) {
            return display;
        }
    }

    private static Method findMethod(Class<?> type, String name, Class<?>[] parameters) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try { return current.getDeclaredMethod(name, parameters); }
            catch (NoSuchMethodException ignored) { }
        }
        return null;
    }

    private static void updateFps(long now) {
        if (fpsStart == 0L) fpsStart = now;
        frames++;
        long elapsed = now - fpsStart;
        if (elapsed >= WINDOW_MS) {
            fps = (int)Math.round(frames * 1000.0D / Math.max(1L, elapsed));
            frames = 0;
            fpsStart = now;
        }
    }


    /**
     * Mede o intervalo entre chamadas consecutivas do HUD (uma amostra por quadro).
     * O percentil 95 e a percentagem de quadros acima de 25 ms são atualizados
     * uma vez por segundo para evitar ordenações e alocações em todos os quadros.
     */
    private static final class FrameStability {
        private static final int SAMPLE_COUNT = 120;
        private static final long SLOW_FRAME_NS = 25000000L;
        private final long[] samples = new long[SAMPLE_COUNT];
        private int next;
        private int count;
        private long previousFrameNs;
        private long lastCalculationNs;
        private long p95TenthsMs;
        private int slowFramePercent;

        void record(long nowNs) {
            if (previousFrameNs != 0L) {
                long delta = nowNs - previousFrameNs;
                if (delta > 0L && delta < 1000000000L) {
                    samples[next] = delta;
                    next = (next + 1) % SAMPLE_COUNT;
                    if (count < SAMPLE_COUNT) count++;
                }
            }
            previousFrameNs = nowNs;
            if (lastCalculationNs == 0L || nowNs - lastCalculationNs >= 1000000000L) {
                calculate(nowNs);
            }
        }

        private void calculate(long nowNs) {
            lastCalculationNs = nowNs;
            if (count == 0) return;
            long[] sorted = new long[count];
            int slow = 0;
            for (int i = 0; i < count; i++) {
                sorted[i] = samples[i];
                if (samples[i] > SLOW_FRAME_NS) slow++;
            }
            java.util.Arrays.sort(sorted);
            int percentileIndex = Math.max(0, (int)Math.ceil(count * 0.95D) - 1);
            p95TenthsMs = Math.round(sorted[percentileIndex] / 100000.0D);
            slowFramePercent = (int)Math.round(slow * 100.0D / count);
        }

        String getP95MillisText() {
            return count == 0 ? "--" : (p95TenthsMs / 10L) + "." + (p95TenthsMs % 10L);
        }

        int getSlowFramePercent() {
            return slowFramePercent;
        }

        int getSampleCount() {
            return count;
        }

        long getP95TenthsMs() {
            return p95TenthsMs;
        }

        String getStatus() {
            if (count < 30) return "MEDINDO";
            if (p95TenthsMs <= 200L && slowFramePercent <= 10) return "ESTÁVEL";
            if (p95TenthsMs <= 333L) return "OSCILANDO";
            return "LENTO";
        }
    }

    private static void prune(java.util.Deque<Long> queue, long now) {
        while (!queue.isEmpty() && (now < queue.peekFirst().longValue()
                || now - queue.peekFirst().longValue() >= WINDOW_MS)) queue.removeFirst();
    }

    public static boolean isEnabled() { return enabled; }
    public static int getFps() { return fps; }
    public static boolean isEditorOpen() { return editorOpen; }
    public static LegacyPerformanceController getPerformanceController() { return PERFORMANCE_CONTROLLER; }
}
