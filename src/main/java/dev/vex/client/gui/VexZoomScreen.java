package dev.vex.client.gui;

import dev.vex.client.VexClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class VexZoomScreen extends Screen {
    private final Screen parent;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;

    public VexZoomScreen(Screen parent) {
        super(Text.literal("Vex Zoom"));
        this.parent = parent;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    @Override
    protected void init() {
        clearChildren();
        panelWidth = Math.min(420, Math.max(280, width - 24));
        panelHeight = Math.min(260, Math.max(230, height - 18));
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        int left = panelLeft + 20;
        int innerWidth = panelWidth - 40;
        int y = panelTop + 105;
        int gap = 8;
        int halfWidth = (innerWidth - gap) / 2;

        addDrawableChild(ButtonWidget.builder(zoomEnabledLabel(), button -> {
            VexClient.setZoomEnabled(!VexClient.isZoomEnabled());
            button.setMessage(zoomEnabledLabel());
        }).dimensions(left, y, innerWidth, 27).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("FOV  −"), button -> {
            VexClient.setZoomFov(VexClient.getZoomFov() - 5);
            refreshFovButtons();
        }).dimensions(left, y + 34, halfWidth, 27).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("FOV  +"), button -> {
            VexClient.setZoomFov(VexClient.getZoomFov() + 5);
            refreshFovButtons();
        }).dimensions(left + halfWidth + gap, y + 34, halfWidth, 27).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("RESET FOV  •  25"), button -> {
            VexClient.setZoomFov(25);
            refreshFovButtons();
        }).dimensions(left, y + 68, innerWidth, 25).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("BACK TO MOD MENU"), button -> close())
                .dimensions(left, panelTop + panelHeight - 34, innerWidth, 22).build());
    }

    private static Text zoomEnabledLabel() {
        return Text.literal("ZOOM MODULE   " + (VexClient.isZoomEnabled() ? "● ON" : "○ OFF"));
    }

    private void refreshFovButtons() {
        if (children().size() >= 4) {
            // The first three controls are the toggle and FOV decrement/increment.
            // The reset control is rebuilt to display the current value in its label.
            clearAndInit();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.fill(0, 0, width, height, 0xA9060410);
        context.fill(panelLeft - 1, panelTop - 1, panelLeft + panelWidth + 1,
                panelTop + panelHeight + 1, 0xFF68449A);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xF00E0A18);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 3, 0xFFB58CFF);
        context.drawTextWithShadow(textRenderer, "VEX CLIENT", panelLeft + 20,
                panelTop + 18, 0xFFF7F1FF);
        context.drawTextWithShadow(textRenderer, "ZOOM SETTINGS", panelLeft + 20,
                panelTop + 38, 0xFFB58CFF);
        context.drawTextWithShadow(textRenderer, "Hold C to zoom. Adjust the field of view below.",
                panelLeft + 20, panelTop + 78, 0xFFAA9BBF);
        context.drawTextWithShadow(textRenderer, "CURRENT FOV  /  " + VexClient.getZoomFov(),
                panelLeft + 20, panelTop + 94, 0xFFD8C8F0);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
