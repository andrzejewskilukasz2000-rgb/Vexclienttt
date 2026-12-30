package dev.vex.client.gui;

import dev.vex.client.optimization.VexOptimizations;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class VexOptimizationScreen extends Screen {
    private static final int PANEL_COLOR = 0xF00E0A18;
    private final Screen parent;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private String status = "Choose a profile. Vex saves your current settings first.";

    public VexOptimizationScreen(Screen parent) {
        super(Text.literal("Vex Performance"));
        this.parent = parent;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    @Override
    protected void init() {
        clearChildren();

        panelWidth = Math.min(500, Math.max(280, width - 24));
        panelHeight = Math.min(360, Math.max(250, height - 20));
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;

        int innerLeft = panelLeft + 22;
        int innerWidth = panelWidth - 44;
        int compactLayout = panelHeight < 330 ? 1 : 0;
        int compactGap = panelHeight < 280 ? 28 : (compactLayout == 1 ? 32 : 43);
        int buttonHeight = panelHeight < 280 ? 22 : (compactLayout == 1 ? 26 : 34);
        int firstY = panelTop + (panelHeight < 280 ? 80 : (compactLayout == 1 ? 92 : 112));

        addDrawableChild(ButtonWidget.builder(Text.literal("BALANCED PROFILE"), button -> {
            status = VexOptimizations.applyBalanced();
        }).dimensions(innerLeft, firstY, innerWidth, buttonHeight).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("FPS BOOST PROFILE"), button -> {
            status = VexOptimizations.applyFpsBoost();
        }).dimensions(innerLeft, firstY + compactGap, innerWidth, buttonHeight).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("RESTORE ORIGINAL SETTINGS"), button -> {
            status = VexOptimizations.restoreOriginal();
        }).dimensions(innerLeft, firstY + compactGap * 2, innerWidth, buttonHeight).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("BACK TO VEX MENU"), button -> close())
                .dimensions(innerLeft, panelTop + panelHeight - 42, innerWidth, 26).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.fill(0, 0, width, height, 0xA9060410);
        context.fill(panelLeft - 1, panelTop - 1, panelLeft + panelWidth + 1,
                panelTop + panelHeight + 1, 0xFF68449A);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth,
                panelTop + panelHeight, PANEL_COLOR);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 3, 0xFFB58CFF);

        context.drawTextWithShadow(textRenderer, "VEX CLIENT", panelLeft + 22,
                panelTop + 18, 0xFFF7F1FF);
        context.drawTextWithShadow(textRenderer, "PERFORMANCE ENGINE", panelLeft + 22,
                panelTop + 37, 0xFFB58CFF);
        context.drawTextWithShadow(textRenderer, "REAL MINECRAFT SETTINGS  /  REVERSIBLE",
                panelLeft + 22, panelTop + 61, 0xFFAA9BBF);

        if (panelHeight >= 280) {
            context.drawTextWithShadow(textRenderer,
                    textRenderer.trimToWidth("BALANCED  10 view / 6 simulation • reduced particles",
                            panelWidth - 44),
                    panelLeft + 22, panelTop + 82, 0xFF9B8CAC);
            context.drawTextWithShadow(textRenderer,
                    textRenderer.trimToWidth("FPS BOOST  8 view / 4 simulation • minimal effects",
                            panelWidth - 44),
                    panelLeft + 22, panelTop + 96, 0xFF9B8CAC);
        }
        context.fill(panelLeft + 22, panelTop + 75, panelLeft + panelWidth - 22,
                panelTop + 76, 0xFF38264D);

        int statusY = panelTop + panelHeight - 78;
        context.fill(panelLeft + 22, statusY - 7, panelLeft + panelWidth - 22,
                statusY + 30, 0xFF1A1426);
        context.fill(panelLeft + 22, statusY - 7, panelLeft + 24,
                statusY + 30, 0xFF9B6BDF);
        context.drawTextWithShadow(textRenderer,
                textRenderer.trimToWidth("ACTIVE  /  " + VexOptimizations.getActiveProfile(),
                        panelWidth - 66),
                panelLeft + 32, statusY, 0xFFD8C8F0);
        context.drawTextWithShadow(textRenderer,
                textRenderer.trimToWidth(status, panelWidth - 66),
                panelLeft + 32, statusY + 14, 0xFFAA9BBF);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
