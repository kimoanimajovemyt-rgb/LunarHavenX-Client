package com.lunarhavenx.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Primeiro adaptador moderno do LunarHavenX.
 *
 * Este módulo é isolado do Forge 1.8.9: APIs de versões diferentes não devem
 * compartilhar classes específicas do Minecraft.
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
            while (toggleHudKey.wasPressed()) {
                hudEnabled = !hudEnabled;
            }
        });

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (!hudEnabled || client.player == null || client.options.hudHidden) {
                return;
            }

            drawContext.drawTextWithShadow(
                    client.textRenderer,
                    Text.literal("LunarHavenX"),
                    8,
                    8,
                    0x55D7FF
            );
            drawContext.drawTextWithShadow(
                    client.textRenderer,
                    Text.literal("HUD ativo  •  SHIFT DIREITO: alternar"),
                    8,
                    20,
                    0xFFFFFF
            );
        });
    }
}
