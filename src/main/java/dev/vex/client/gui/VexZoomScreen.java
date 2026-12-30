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
        int y = panelTop + 116;

        addDrawableChild(ButtonWidget.builder(Text.literal("ZOOM FOV: " + VexClient.getZoomFov()), button -> {
            VexClient.setZoomFov(VexClient.getZoomFov() <= 15 ? 45 : VexClient.getZoomFov() - 10);
            button.setMessage(Text.literal("ZOOM FOV: " + VexClient.getZoomFov()));
        }).dimensions(left, y, innerWidth, 30).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("BACK TO MOD MENU"), button -> close())
                .dimensions(left, panelTop + panelHeight - 38, innerWidth, 24).build());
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
        context.drawTextWithShadow(textRenderer, "Hold C to zoom. Cycle the FOV value below.",
                panelLeft + 20, panelTop + 78, 0xFFAA9BBF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
