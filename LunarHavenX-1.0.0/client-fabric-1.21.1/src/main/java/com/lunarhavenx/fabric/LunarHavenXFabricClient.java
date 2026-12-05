package com.lunarhavenx.fabric;

import com.lunarhavenx.client.core.BuiltinHudModules;
import com.lunarhavenx.client.core.ClientSettings;
import com.lunarhavenx.client.core.ClientSettingsStore;
import com.lunarhavenx.client.core.HudModuleRegistry;
import com.lunarhavenx.client.core.PvpMetrics;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;

/**
 * Integração de referência do núcleo LHX com Minecraft Java 1.21.1.
 * No pacote final, esta integração será incorporada ao runtime próprio do cliente.
 */
public final class LunarHavenXFabricClient implements ClientModInitializer {
    private static final PvpMetrics METRICS = new PvpMetrics();
    private static final HudModuleRegistry MODULES = BuiltinHudModules.createRegistry();
    private static ClientSettings settings = new ClientSettings();
    private static ClientSettingsStore settingsStore;
    private static KeyBinding toggleHudKey;
    private static KeyBinding openEditorKey;
    private static boolean leftMouseWasDown;
    private static boolean rightMouseWasDown;

    @Override
    public void onInitializeClient() {
        MinecraftClient client = MinecraftClient.getInstance();
        settingsStore = new ClientSettingsStore(client.runDirectory.toPath());
        try {
            settings = settingsStore.load();
        } catch (IOException error) {
            System.err.println("[LunarHavenX] Não foi possível carregar as configurações: " + error.getMessage());
        }

        toggleHudKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.lunarhavenx.toggle_hud", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, "category.lunarhavenx"));
        openEditorKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.lunarhavenx.open_hud_editor", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_CONTROL, "category.lunarhavenx"));

        ClientTickEvents.END_CLIENT_TICK.register(current -> {
            while (toggleHudKey.wasPressed()) {
                settings.setHudEnabled(!settings.isHudEnabled());
                saveSettings();
            }
            while (openEditorKey.wasPressed()) {
                current.setScreen(new LunarHavenXHudEditorScreen(current.currentScreen));
            }
            sampleGameState(current);
        });

        HudRenderCallback.EVENT.register((draw, tickCounter) -> renderHud(client, draw));
    }

    private static void sampleGameState(MinecraftClient client) {
        long now = System.nanoTime() / 1_000_000L;
        long window = client.getWindow().getHandle();
        boolean leftDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_1) == GLFW.GLFW_PRESS;
        boolean rightDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_2) == GLFW.GLFW_PRESS;

        if (leftDown && !leftMouseWasDown) METRICS.recordClick(PvpMetrics.MouseButton.LEFT, now);
        if (rightDown && !rightMouseWasDown) METRICS.recordClick(PvpMetrics.MouseButton.RIGHT, now);
        leftMouseWasDown = leftDown;
        rightMouseWasDown = rightDown;

        METRICS.setFps(client.getCurrentFps());
        int ping = -1;
        if (client.player != null && client.getNetworkHandler() != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null) ping = entry.getLatency();
        }
        METRICS.setPingMs(ping);

        if (client.options != null) {
            METRICS.setKeyPressed(PvpMetrics.Key.FORWARD, client.options.forwardKey.isPressed());
            METRICS.setKeyPressed(PvpMetrics.Key.LEFT, client.options.leftKey.isPressed());
            METRICS.setKeyPressed(PvpMetrics.Key.BACK, client.options.backKey.isPressed());
            METRICS.setKeyPressed(PvpMetrics.Key.RIGHT, client.options.rightKey.isPressed());
            METRICS.setKeyPressed(PvpMetrics.Key.JUMP, client.options.jumpKey.isPressed());
            METRICS.setKeyPressed(PvpMetrics.Key.SNEAK, client.options.sneakKey.isPressed());
            METRICS.setKeyPressed(PvpMetrics.Key.SPRINT, client.options.sprintKey.isPressed());
        }
    }

    private static void renderHud(MinecraftClient client, net.minecraft.client.gui.DrawContext draw) {
        if (!settings.isHudEnabled() || client.player == null || client.world == null
                || client.options.hudHidden) return;

        PvpMetrics.Snapshot snapshot = METRICS.snapshot(System.nanoTime() / 1_000_000L);
        int scale = settings.getHudScale();
        int alpha = settings.getHudOpacity() * 255 / 100;
        int background = (alpha << 24) | 0x07101C;
        int accent = parseAccent(settings.getAccentColor());
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();

        if (enabled("fps")) {
            drawWidget(client, draw, "fps", "FPS",
                    Integer.toString(snapshot.fps()), 8, 8, screenWidth, screenHeight,
                    scale, background, accent, 0xFFFFFFFF);
        }
        if (enabled("ping")) {
            drawWidget(client, draw, "ping", "PING",
                    snapshot.pingMs() < 0 ? "--" : snapshot.pingMs() + " ms",
                    8, 32, screenWidth, screenHeight, scale, background, accent, 0xFFFFFFFF);
        }
        if (enabled("cps")) {
            drawWidget(client, draw, "cps", "CPS",
                    "L " + snapshot.leftCps() + "  R " + snapshot.rightCps(),
                    8, 56, screenWidth, screenHeight, scale, background, accent, 0xFFFFD1A1);
        }
        if (enabled("keystrokes")) {
            String keys = key(snapshot, PvpMetrics.Key.FORWARD, "W") + " "
                    + key(snapshot, PvpMetrics.Key.LEFT, "A") + " "
                    + key(snapshot, PvpMetrics.Key.BACK, "S") + " "
                    + key(snapshot, PvpMetrics.Key.RIGHT, "D")
                    + "   J " + key(snapshot, PvpMetrics.Key.JUMP, "•");
            drawWidget(client, draw, "keystrokes", "TECLAS", keys,
                    8, 80, screenWidth, screenHeight, scale, background, accent, 0xFFBBD6FF);
        }
        if (enabled("coordinates")) {
            String coords = String.format(java.util.Locale.ROOT, "%.0f, %.0f, %.0f",
                    client.player.getX(), client.player.getY(), client.player.getZ());
            drawWidget(client, draw, "coordinates", "XYZ", coords,
                    8, 104, screenWidth, screenHeight, scale, background, accent, 0xFFBBD6FF);
        }
        if (enabled("armor")) {
            drawWidget(client, draw, "armor", "ARMADURA",
                    client.player.getArmor() + " pontos", 8, 128,
                    screenWidth, screenHeight, scale, background, accent, 0xFFFFFFFF);
        }
        if (enabled("effects")) {
            drawWidget(client, draw, "effects", "EFEITOS",
                    Integer.toString(client.player.getStatusEffects().size()) + " ativos",
                    8, 152, screenWidth, screenHeight, scale, background, accent, 0xFFBBD6FF);
        }
        if (enabled("session")) {
            drawWidget(client, draw, "session", "SESSÃO",
                    "HP " + Math.round(client.player.getHealth()) + " / "
                            + Math.round(client.player.getMaxHealth()),
                    8, 176, screenWidth, screenHeight, scale, background, accent, 0xFFFFFFFF);
        }
    }

    private static void drawWidget(MinecraftClient client, net.minecraft.client.gui.DrawContext draw,
                                   String id, String title, String value, int defaultX, int defaultY,
                                   int screenWidth, int screenHeight, int scale, int background,
                                   int accent, int valueColor) {
        var position = settings.getWidgetPosition(id, defaultX, defaultY);
        int padding = Math.max(4, 6 * scale / 100);
        int height = Math.max(19, 22 * scale / 100);
        int width = Math.max(54, (client.textRenderer.getWidth(title + "  " + value)
                + padding * 2) * scale / 100);
        int x = Math.max(0, Math.min(position.x(), Math.max(0, screenWidth - width)));
        int y = Math.max(0, Math.min(position.y(), Math.max(0, screenHeight - height)));

        draw.fill(x, y, x + width, y + height, background);
        draw.fill(x, y, x + 2, y + height, accent);
        int textY = y + Math.max(2, (height - 9) / 2);
        draw.drawTextWithShadow(client.textRenderer, Text.literal(title),
                x + padding, textY, accent);
        int titleWidth = client.textRenderer.getWidth(title);
        draw.drawTextWithShadow(client.textRenderer, Text.literal(value),
                x + padding + titleWidth + padding, textY, valueColor);
    }

    private static boolean enabled(String id) {
        return settings.isModuleEnabled(MODULES.get(id));
    }

    private static String key(PvpMetrics.Snapshot snapshot, PvpMetrics.Key key, String label) {
        return snapshot.pressedKeys().contains(key) ? "[" + label + "]" : label;
    }

    private static int parseAccent(String value) {
        try { return 0xFF000000 | Integer.parseInt(value.substring(1), 16); }
        catch (RuntimeException ignored) { return 0xFFD92735; }
    }

    static ClientSettings settings() { return settings; }

    static void saveSettings() {
        try { settingsStore.save(settings); }
        catch (IOException error) {
            System.err.println("[LunarHavenX] Não foi possível salvar as configurações: " + error.getMessage());
        }
    }
}
