package dev.vex.client.gui;

import dev.vex.client.VexClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class VexClickScreen extends Screen {
    private static final int PANEL_WIDTH = 360;
    private static final int PANEL_HEIGHT = 258;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private boolean compact;

    public VexClickScreen() {
        super(Text.literal("Vex Client"));
    }

    @Override
    protected void init() {
        clearChildren();
        panelWidth = Math.min(PANEL_WIDTH, Math.max(280, width - 24));
        panelLeft = (width - panelWidth) / 2;
        panelTop = Math.max(12, (height - PANEL_HEIGHT) / 2);
        compact = panelWidth < 340;

        int innerWidth = panelWidth - 40;
        int gap = compact ? 0 : 10;
        int columnWidth = compact ? innerWidth : (innerWidth - gap) / 2;
        int firstX = panelLeft + 20;
        int secondX = compact ? firstX : firstX + columnWidth + gap;
        int firstY = panelTop + 92;
        int rowGap = 33;

        addDrawableChild(toggleButton(hudLabel(), firstX, firstY, columnWidth, button -> {
            VexClient.setHudEnabled(!VexClient.isHudEnabled());
            button.setMessage(hudLabel());
        }));

        addDrawableChild(toggleButton(fpsLabel(), secondX, firstY, columnWidth, button -> {
            VexClient.setFpsEnabled(!VexClient.isFpsEnabled());
            button.setMessage(fpsLabel());
        }));

        int secondRowY = firstY + rowGap;
        addDrawableChild(toggleButton(pingLabel(), firstX, secondRowY, columnWidth, button -> {
            VexClient.setPingEnabled(!VexClient.isPingEnabled());
            button.setMessage(pingLabel());
        }));

        addDrawableChild(toggleButton(coordsLabel(), secondX, secondRowY, columnWidth, button -> {
            VexClient.setCoordinatesEnabled(!VexClient.areCoordinatesEnabled());
            button.setMessage(coordsLabel());
        }));

        int zoomY = compact ? secondRowY + 36 : panelTop + 169;
        int doneY = compact ? zoomY + 34 : panelTop + 214;
        addDrawableChild(ButtonWidget.builder(Text.literal("DONE"), button -> close())
                .dimensions(firstX, doneY, innerWidth, 24).build());
    }

    private ButtonWidget toggleButton(Text label, int x, int y, int buttonWidth,
                                      java.util.function.Consumer<ButtonWidget> action) {
        return ButtonWidget.builder(label, action::accept)
                .dimensions(x, y, buttonWidth, 25).build();
    }

    private static Text hudLabel() { return toggleLabel("HUD", VexClient.isHudEnabled()); }
    private static Text fpsLabel() { return toggleLabel("FPS", VexClient.isFpsEnabled()); }
    private static Text pingLabel() { return toggleLabel("PING", VexClient.isPingEnabled()); }
    private static Text coordsLabel() { return toggleLabel("COORDINATES", VexClient.areCoordinatesEnabled()); }

    private static Text toggleLabel(String name, boolean enabled) {
        return Text.literal(name + "  ·  " + (enabled ? "ON" : "OFF"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int panelHeight = compact ? 270 : PANEL_HEIGHT;
        int bottom = Math.min(height - 8, panelTop + panelHeight);
        context.fill(0, 0, width, height, 0x77090013);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth, bottom, 0xF0181226);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 3, 0xFFB58CFF);
        context.fill(panelLeft + 18, panelTop + 60, panelLeft + panelWidth - 18, panelTop + 61, 0xFF493064);
        context.drawTextWithShadow(textRenderer, "VEX CLIENT", panelLeft + 20, panelTop + 20, 0xFFB58CFF);
        context.drawTextWithShadow(textRenderer, "CUSTOM CLIENT  /  1.21.11", panelLeft + 20, panelTop + 38, 0xFFC9B9E8);
        context.drawTextWithShadow(textRenderer, "HUD MODULES", panelLeft + 20, panelTop + 73, 0xFFF4EDFF);
        int zoomInfoY = compact ? panelTop + 161 : panelTop + 169;
        context.fill(panelLeft + 20, zoomInfoY, panelLeft + panelWidth - 20, zoomInfoY + 24, 0xFF2A203B);
        context.drawTextWithShadow(textRenderer, "H  ·  HUD     C  ·  ZOOM", panelLeft + 30, zoomInfoY + 8, 0xFFC9B9E8);
        context.drawTextWithShadow(textRenderer, "Changes save automatically", panelLeft + 20,
                panelTop + (compact ? 250 : 242), 0xFFAA9BBF);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
