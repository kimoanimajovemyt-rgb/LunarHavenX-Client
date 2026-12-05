package com.lunarhavenx.legacy;

/**
 * Controlador independente de arrasto para widgets do HUD legado.
 * A camada de renderização fornece coordenadas já convertidas para pixels GUI.
 */
public final class LegacyHudEditorController {
    private String draggingWidget;
    private int pointerOffsetX;
    private int pointerOffsetY;

    public synchronized boolean beginDrag(LegacyHudLayout layout, String widgetId,
            int mouseX, int mouseY, int widgetWidth, int widgetHeight) {
        if (layout == null || widgetId == null || widgetWidth < 1 || widgetHeight < 1) return false;
        LegacyHudLayout.Position position = layout.getPosition(widgetId, 8, 8);
        int left = position.getX();
        int top = position.getY();
        if (mouseX < left || mouseY < top
                || mouseX >= left + widgetWidth || mouseY >= top + widgetHeight) return false;
        draggingWidget = widgetId;
        pointerOffsetX = mouseX - left;
        pointerOffsetY = mouseY - top;
        return true;
    }

    public synchronized boolean dragTo(LegacyHudLayout layout, int mouseX, int mouseY,
            int screenWidth, int screenHeight, int widgetWidth, int widgetHeight) {
        if (draggingWidget == null || layout == null) return false;
        int maxX = Math.max(0, screenWidth - Math.max(1, widgetWidth));
        int maxY = Math.max(0, screenHeight - Math.max(1, widgetHeight));
        int x = clamp(mouseX - pointerOffsetX, 0, maxX);
        int y = clamp(mouseY - pointerOffsetY, 0, maxY);
        layout.setPosition(draggingWidget, x, y);
        return true;
    }

    public synchronized void endDrag() {
        draggingWidget = null;
        pointerOffsetX = 0;
        pointerOffsetY = 0;
    }

    public synchronized boolean isDragging() { return draggingWidget != null; }
    public synchronized String getDraggingWidget() { return draggingWidget; }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
