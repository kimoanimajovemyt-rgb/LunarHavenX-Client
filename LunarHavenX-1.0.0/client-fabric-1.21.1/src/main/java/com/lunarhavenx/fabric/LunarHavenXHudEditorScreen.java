package com.lunarhavenx.fabric;

import com.lunarhavenx.client.core.ClientSettings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Editor nativo: arraste a prévia para escolher a posição do HUD. */
public final class LunarHavenXHudEditorScreen extends Screen {
    private final Screen parent;
    private boolean dragging;
    private double dragOffsetX;
    private double dragOffsetY;
    private static final int PREVIEW_WIDTH = 154;
    private static final int PREVIEW_HEIGHT = 52;

    public LunarHavenXHudEditorScreen(Screen parent) {
        super(Text.literal("LunarHavenX • Editor de HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClientSettings settings = LunarHavenXFabricClient.settings();
        int center = this.width / 2;
        int top = this.height - 94;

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
                }).dimensions(center - 100, top + 24, 98, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Diminuir escala"),
                button -> {
                    settings.setHudScale(settings.getHudScale() - 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center + 2, top + 24, 98, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Mais opacidade"),
                button -> {
                    settings.setHudOpacity(settings.getHudOpacity() + 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center - 100, top + 48, 98, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Menos opacidade"),
                button -> {
                    settings.setHudOpacity(settings.getHudOpacity() - 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center + 2, top + 48, 98, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"),
                button -> this.close()).dimensions(center - 100, top + 72, 200, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
                this.width / 2, 18, 0xFFD92735);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Arraste o painel de prévia para posicionar seu HUD"),
                this.width / 2, 34, 0xFFFFFFFF);

        ClientSettings settings = LunarHavenXFabricClient.settings();
        int previewX = clamp(settings.getHudX(), 4, Math.max(4, this.width - PREVIEW_WIDTH - 4));
        int previewY = clamp(settings.getHudY(), 54, Math.max(54, this.height - 112));
        int alpha = settings.getHudOpacity() * 255 / 100;
        context.fill(previewX, previewY, previewX + PREVIEW_WIDTH, previewY + PREVIEW_HEIGHT,
                (alpha << 24) | 0x07101C);
        context.fill(previewX, previewY, previewX + PREVIEW_WIDTH, previewY + 2, 0xFFD92735);
        context.drawTextWithShadow(this.textRenderer, Text.literal("LUNARHAVENX • PvP"),
                previewX + 7, previewY + 7, 0xFFD92735);
        context.drawTextWithShadow(this.textRenderer, Text.literal("FPS 144   PING 32 ms"),
                previewX + 7, previewY + 20, 0xFFFFFFFF);
        context.drawTextWithShadow(this.textRenderer, Text.literal("CPS L 6  R 4   W A S D"),
                previewX + 7, previewY + 33, 0xFFBBD6FF);

        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Escala: " + settings.getHudScale() + "%  •  Opacidade: "
                        + settings.getHudOpacity() + "%  •  Posição: " + settings.getHudX()
                        + ", " + settings.getHudY()),
                this.width / 2, this.height - 108, 0xFFB8C4D8);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            ClientSettings settings = LunarHavenXFabricClient.settings();
            int x = clamp(settings.getHudX(), 4, Math.max(4, this.width - PREVIEW_WIDTH - 4));
            int y = clamp(settings.getHudY(), 54, Math.max(54, this.height - 112));
            if (mouseX >= x && mouseX <= x + PREVIEW_WIDTH
                    && mouseY >= y && mouseY <= y + PREVIEW_HEIGHT) {
                dragging = true;
                dragOffsetX = mouseX - x;
                dragOffsetY = mouseY - y;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double deltaX, double deltaY) {
        if (dragging && button == 0) {
            ClientSettings settings = LunarHavenXFabricClient.settings();
            settings.setHudX(clamp((int) (mouseX - dragOffsetX), 4,
                    Math.max(4, this.width - PREVIEW_WIDTH - 4)));
            settings.setHudY(clamp((int) (mouseY - dragOffsetY), 54,
                    Math.max(54, this.height - 112)));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && dragging) {
            dragging = false;
            LunarHavenXFabricClient.saveSettings();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void close() {
        dragging = false;
        LunarHavenXFabricClient.saveSettings();
        if (this.client != null) this.client.setScreen(this.parent);
    }

    @Override
    public boolean shouldPause() { return false; }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
