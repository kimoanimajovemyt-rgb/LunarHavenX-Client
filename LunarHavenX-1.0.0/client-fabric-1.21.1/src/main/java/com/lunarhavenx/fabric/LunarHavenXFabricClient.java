package com.lunarhavenx.fabric;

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

/**
 * HUD PvP original do LunarHavenX. Renderização vetorial/textual, sem packs,
 * texturas, shaders ou assets externos. Limitado ao Fabric 1.21.1.
 */
public final class LunarHavenXFabricClient implements ClientModInitializer {
    private static boolean hudEnabled = true;
    private static KeyBinding toggleHudKey;

    @Override
    public void onInitializeClient() {
        toggleHudKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.lunarhavenx.toggle_hud",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.lunarhavenx"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleHudKey.wasPressed()) hudEnabled = !hudEnabled;
        });

        HudRenderCallback.EVENT.register((draw, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (!hudEnabled || client.player == null || client.options.hudHidden) return;

            int x = 8, y = 8, width = 142, line = 12;
            int ping = -1;
            if (client.getNetworkHandler() != null) {
                PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                if (entry != null) ping = entry.getLatency();
            }

            String health = String.format(java.util.Locale.ROOT, "%.1f", client.player.getHealth());
            String coords = String.format(java.util.Locale.ROOT, "XYZ %.0f / %.0f / %.0f",
                    client.player.getX(), client.player.getY(), client.player.getZ());
            String fps = "FPS " + client.getCurrentFps();
            String pingText = ping >= 0 ? "PING " + ping + " ms" : "PING --";
            String armor = "ARMADURA " + client.player.getArmor();
            String hp = "VIDA " + health + " HP";

            draw.fill(x - 4, y - 4, x + width, y + line * 6 + 4, 0x99060B20);
            draw.fill(x - 4, y - 4, x + width, y - 2, 0xFF42CFFF);
            draw.drawTextWithShadow(client.textRenderer, Text.literal("LUNARHAVENX  •  PvP"), x, y, 0xFF55D8FF);
            draw.drawTextWithShadow(client.textRenderer, Text.literal(fps + "   " + pingText), x, y + line, 0xFFFFFFFF);
            draw.drawTextWithShadow(client.textRenderer, Text.literal(hp + "   " + armor), x, y + line * 2, 0xFFFFD1A1);
            draw.drawTextWithShadow(client.textRenderer, Text.literal(coords), x, y + line * 3, 0xFFBBD6FF);
            draw.drawTextWithShadow(client.textRenderer, Text.literal("SHIFT DIREITO: HUD ON/OFF"), x, y + line * 4, 0xFF9CAFCB);
        });
    }
}