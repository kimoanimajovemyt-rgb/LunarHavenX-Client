package com.lunarhavenx.fabric;

import com.lunarhavenx.client.core.ClientSettings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Primeira tela nativa de configurações do HUD LunarHavenX. */
public final class LunarHavenXHudEditorScreen extends Screen {
    private final Screen parent;

    public LunarHavenXHudEditorScreen(Screen parent) {
        super(Text.translatable("screen.lunarhavenx.hud_editor"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClientSettings settings = LunarHavenXFabricClient.settings();
        int center = this.width / 2;
        int top = this.height / 2 - 66;
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("HUD: " + (settings.isHudEnabled() ? "ATIVADO" : "DESATIVADO")),
                button -> {
                    settings.setHudEnabled(!settings.isHudEnabled());
                    button.setMessage(Text.literal("HUD: " + (settings.isHudEnabled() ? "ATIVADO" : "DESATIVADO")));
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center - 100, top, 200, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Aumentar escala"),
                button -> {
                    settings.setHudScale(settings.getHudScale() + 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center - 100, top + 26, 98, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Diminuir escala"),
                button -> {
                    settings.setHudScale(settings.getHudScale() - 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center + 2, top + 26, 98, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Mais opacidade"),
                button -> {
                    settings.setHudOpacity(settings.getHudOpacity() + 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center - 100, top + 52, 98, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Menos opacidade"),
                button -> {
                    settings.setHudOpacity(settings.getHudOpacity() - 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center + 2, top + 52, 98, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"),
                button -> this.close()).dimensions(center - 100, top + 82, 200, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.height / 2 - 96, 0xFFD92735);
        ClientSettings settings = LunarHavenXFabricClient.settings();
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Escala: " + settings.getHudScale() + "%   •   Opacidade: " + settings.getHudOpacity() + "%"),
                this.width / 2, this.height / 2 + 38, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("SHIFT DIREITO: alternar HUD   |   CTRL DIREITO: abrir editor"),
                this.width / 2, this.height - 24, 0xFFB8C4D8);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        LunarHavenXFabricClient.saveSettings();
        if (this.client != null) this.client.setScreen(this.parent);
    }

    @Override
    public boolean shouldPause() { return false; }
}
