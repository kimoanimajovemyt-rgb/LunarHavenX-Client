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
        int line = Math.max(10, 12 * scale / 100);
        int width = Math.max(150, 166 * scale / 100);
        int x = Math.max(0, Math.min(settings.getHudX(), client.getWindow().getScaledWidth() - width));
        int y = Math.max(0, Math.min(settings.getHudY(), client.getWindow().getScaledHeight() - 80));
        int rows = 1;
        if (enabled("fps") || enabled("ping")) rows++;
        if (enabled("cps")) rows++;
        if (enabled("keystrokes")) rows++;
        if (enabled("coordinates")) rows++;
        if (enabled("armor") || enabled("effects") || enabled("session")) rows++;
        int height = 8 + rows * line + 5;
        int alpha = settings.getHudOpacity() * 255 / 100;
        int panel = (alpha << 24) | 0x07101C;
        int accent = parseAccent(settings.getAccentColor());

        draw.fill(x - 4, y - 4, x + width, y + height, panel);
        draw.fill(x - 4, y - 4, x + width, y - 2, accent);
        draw.drawTextWithShadow(client.textRenderer, Text.literal("LUNARHAVENX  •  PvP"), x, y, accent);
        y += line;

        if (enabled("fps") || enabled("ping")) {
            String value = (enabled("fps") ? "FPS " + snapshot.fps() : "")
                    + (enabled("fps") && enabled("ping") ? "   " : "")
                    + (enabled("ping") ? "PING " + (snapshot.pingMs() < 0 ? "--" : snapshot.pingMs() + " ms") : "");
            draw.drawTextWithShadow(client.textRenderer, Text.literal(value), x, y, 0xFFFFFFFF);
            y += line;
        }
        if (enabled("cps")) {
            draw.drawTextWithShadow(client.textRenderer,
                    Text.literal("CPS  L " + snapshot.leftCps() + "  R " + snapshot.rightCps()),
                    x, y, 0xFFFFD1A1);
            y += line;
        }
        if (enabled("keystrokes")) {
            String keys = key(snapshot, PvpMetrics.Key.FORWARD, "W") + " "
                    + key(snapshot, PvpMetrics.Key.LEFT, "A") + " "
                    + key(snapshot, PvpMetrics.Key.BACK, "S") + " "
                    + key(snapshot, PvpMetrics.Key.RIGHT, "D")
                    + "   J " + key(snapshot, PvpMetrics.Key.JUMP, "•");
            draw.drawTextWithShadow(client.textRenderer, Text.literal("KEYS  " + keys), x, y, 0xFFBBD6FF);
            y += line;
        }
        if (enabled("coordinates")) {
            String coords = String.format(java.util.Locale.ROOT, "XYZ  %.0f  %.0f  %.0f",
                    client.player.getX(), client.player.getY(), client.player.getZ());
            draw.drawTextWithShadow(client.textRenderer, Text.literal(coords), x, y, 0xFFBBD6FF);
            y += line;
        }
        if (enabled("armor") || enabled("session")) {
            String status = (enabled("session") ? "HP " + Math.round(client.player.getHealth()) : "")
                    + (enabled("session") && enabled("armor") ? "   " : "")
                    + (enabled("armor") ? "ARM " + client.player.getArmor() : "");
            draw.drawTextWithShadow(client.textRenderer, Text.literal(status), x, y, 0xFFFFFFFF);
        }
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
