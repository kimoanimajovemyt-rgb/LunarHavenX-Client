package com.lunarhavenx.fabric;

import com.lunarhavenx.client.core.ClientSettings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Editor nativo de prévia: seleciona e arrasta cada widget para uma posição independente. */
public final class LunarHavenXHudEditorScreen extends Screen {
    private static final String[] WIDGET_IDS = {
            "fps", "ping", "cps", "keystrokes", "coordinates", "armor", "effects", "session"
    };
    private static final String[] WIDGET_NAMES = {
            "FPS", "Ping", "CPS", "Teclas", "Coordenadas", "Armadura", "Efeitos", "Sessão"
    };
    private static final int PREVIEW_WIDTH = 174;
    private static final int PREVIEW_HEIGHT = 28;

    private final Screen parent;
    private int selectedWidget;
    private boolean dragging;
    private double dragOffsetX;
    private double dragOffsetY;

    public LunarHavenXHudEditorScreen(Screen parent) {
        super(Text.literal("LunarHavenX • Editor de HUD"));
        this.parent = parent;
    }

    private String selectedId() { return WIDGET_IDS[selectedWidget]; }
    private int defaultX() { return 8; }
    private int defaultY() { return 8 + selectedWidget * 24; }

    @Override
    protected void init() {
        ClientSettings settings = LunarHavenXFabricClient.settings();
        int center = this.width / 2;
        int top = this.height - 142;

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Widget: " + WIDGET_NAMES[selectedWidget] + "  ◀"),
                button -> {
                    selectedWidget = (selectedWidget + WIDGET_IDS.length - 1) % WIDGET_IDS.length;
                    button.setMessage(Text.literal("Widget: " + WIDGET_NAMES[selectedWidget] + "  ◀"));
                }).dimensions(center - 100, top, 98, 20).build());
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Próximo ▶"),
                button -> {
                    selectedWidget = (selectedWidget + 1) % WIDGET_IDS.length;
                    button.setMessage(Text.literal("Próximo: " + WIDGET_NAMES[selectedWidget] + " ▶"));
                }).dimensions(center + 2, top, 98, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("HUD: " + (settings.isHudEnabled() ? "ATIVADO" : "DESATIVADO")),
                button -> {
                    settings.setHudEnabled(!settings.isHudEnabled());
                    button.setMessage(Text.literal("HUD: " + (settings.isHudEnabled() ? "ATIVADO" : "DESATIVADO")));
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center - 100, top + 24, 200, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Aumentar escala"),
                button -> {
                    settings.setHudScale(settings.getHudScale() + 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center - 100, top + 48, 98, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Diminuir escala"),
                button -> {
                    settings.setHudScale(settings.getHudScale() - 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center + 2, top + 48, 98, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Mais opacidade"),
                button -> {
                    settings.setHudOpacity(settings.getHudOpacity() + 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center - 100, top + 72, 98, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Menos opacidade"),
                button -> {
                    settings.setHudOpacity(settings.getHudOpacity() - 10);
                    LunarHavenXFabricClient.saveSettings();
                }).dimensions(center + 2, top + 72, 98, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"),
                button -> this.close()).dimensions(center - 100, top + 96, 200, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
                this.width / 2, 18, 0xFFD92735);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Selecione um widget e arraste sua prévia para posicioná-lo"),
                this.width / 2, 34, 0xFFFFFFFF);

        ClientSettings settings = LunarHavenXFabricClient.settings();
        var position = settings.getWidgetPosition(selectedId(), defaultX(), defaultY());
        int previewX = clamp(position.x(), 4, Math.max(4, this.width - PREVIEW_WIDTH - 4));
        int previewY = clamp(position.y(), 54, Math.max(54, this.height - 166));
        int alpha = settings.getHudOpacity() * 255 / 100;
        context.fill(previewX, previewY, previewX + PREVIEW_WIDTH, previewY + PREVIEW_HEIGHT,
                (alpha << 24) | 0x07101C);
        context.fill(previewX, previewY, previewX + 2, previewY + PREVIEW_HEIGHT, 0xFFD92735);
        context.drawTextWithShadow(this.textRenderer,
                Text.literal("LHX  •  " + previewLabel(selectedWidget)),
                previewX + 8, previewY + 10, 0xFFFFFFFF);

        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Widget: " + WIDGET_NAMES[selectedWidget] + "  •  Escala: "
                        + settings.getHudScale() + "%  •  Opacidade: "
                        + settings.getHudOpacity() + "%  •  Posição: "
                        + position.x() + ", " + position.y()),
                this.width / 2, this.height - 158, 0xFFB8C4D8);
        super.render(context, mouseX, mouseY, delta);
    }

    private static String previewLabel(int index) {
        return switch (index) {
            case 0 -> "FPS 144";
            case 1 -> "PING 32 ms";
            case 2 -> "CPS L 6  R 4";
            case 3 -> "W  A  S  D  J";
            case 4 -> "XYZ 120 64 -32";
            case 5 -> "ARMADURA 20";
            case 6 -> "EFEITOS 2 ativos";
            default -> "HP 20 / 20";
        };
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            ClientSettings settings = LunarHavenXFabricClient.settings();
            var position = settings.getWidgetPosition(selectedId(), defaultX(), defaultY());
            int x = clamp(position.x(), 4, Math.max(4, this.width - PREVIEW_WIDTH - 4));
            int y = clamp(position.y(), 54, Math.max(54, this.height - 166));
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
            settings.setWidgetPosition(selectedId(),
                    clamp((int) (mouseX - dragOffsetX), 4,
                            Math.max(4, this.width - PREVIEW_WIDTH - 4)),
                    clamp((int) (mouseY - dragOffsetY), 54,
                            Math.max(54, this.height - 166)));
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
