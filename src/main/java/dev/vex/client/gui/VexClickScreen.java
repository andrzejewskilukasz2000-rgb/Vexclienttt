package dev.vex.client.gui;

import dev.vex.client.VexClient;
import dev.vex.client.gui.VexOptimizationScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class VexClickScreen extends Screen {
    private static final int PANEL_WIDTH = 390;
    private static final int PANEL_HEIGHT = 410;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private boolean compact;
    private long openedAt;
    private int[][] buttonBounds = new int[0][0];

    private final Screen parent;

    public VexClickScreen() {
        this(null);
    }

    public VexClickScreen(Screen parent) {
        super(Text.literal("Vex Client"));
        this.parent = parent;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    @Override
    protected void init() {
        openedAt = System.nanoTime();
        clearChildren();
        panelWidth = Math.min(PANEL_WIDTH, Math.max(280, width - 24));
        compact = panelWidth < 350;
        int panelHeight = compact ? 410 : PANEL_HEIGHT;
        panelTop = Math.max(8, (height - panelHeight) / 2);
        panelLeft = (width - panelWidth) / 2;

        int innerWidth = panelWidth - 40;
        int gap = compact ? 0 : 10;
        int columnWidth = compact ? innerWidth : (innerWidth - gap) / 2;
        int firstX = panelLeft + 20;
        int secondX = compact ? firstX : firstX + columnWidth + gap;
        int firstY = panelTop + 112;
        int rowGap = 34;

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

        int performanceY = compact ? secondRowY + 38 : panelTop + 202;
        int modsY = compact ? performanceY + 30 : panelTop + 232;
        int hudEditorY = compact ? modsY + 30 : panelTop + 264;
        int animationY = compact ? hudEditorY + 30 : panelTop + 298;
        int doneY = compact ? animationY + 30 : panelTop + 334;
        addDrawableChild(ButtonWidget.builder(Text.literal("OPEN PERFORMANCE ENGINE"), button ->
                MinecraftClient.getInstance().setScreen(new VexOptimizationScreen(this)))
                .dimensions(firstX, performanceY, innerWidth, 27).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("OPEN MOD MENU"), button ->
                MinecraftClient.getInstance().setScreen(new VexModsScreen(this)))
                .dimensions(firstX, modsY, innerWidth, 27).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("OPEN HUD EDITOR"), button ->
                MinecraftClient.getInstance().setScreen(new VexHudScreen(this)))
                .dimensions(firstX, hudEditorY, innerWidth, 27).build());
        addDrawableChild(ButtonWidget.builder(animationSpeedLabel(), button -> {
            VexClient.setAnimationSpeed(VexClient.getAnimationSpeed() % 4 + 1);
            button.setMessage(animationSpeedLabel());
        }).dimensions(firstX, animationY, innerWidth, 27).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("DONE  /  BACK"), button -> close())
                .dimensions(firstX, doneY, innerWidth, 24).build());
        buttonBounds = new int[][] {
                {firstX, firstY, columnWidth, 27},
                {secondX, firstY, columnWidth, 27},
                {firstX, secondRowY, columnWidth, 27},
                {secondX, secondRowY, columnWidth, 27},
                {firstX, performanceY, innerWidth, 27},
                {firstX, modsY, innerWidth, 27},
                {firstX, hudEditorY, innerWidth, 27},
                {firstX, animationY, innerWidth, 27},
                {firstX, doneY, innerWidth, 24}
        };
    }

    private ButtonWidget toggleButton(Text label, int x, int y, int buttonWidth,
                                      java.util.function.Consumer<ButtonWidget> action) {
        return ButtonWidget.builder(label, action::accept)
                .dimensions(x, y, buttonWidth, 27).build();
    }

    private static Text hudLabel() { return toggleLabel("MASTER HUD", VexClient.isHudEnabled()); }
    private static Text fpsLabel() { return toggleLabel("FPS COUNTER", VexClient.isFpsEnabled()); }
    private static Text pingLabel() { return toggleLabel("SERVER PING", VexClient.isPingEnabled()); }
    private static Text coordsLabel() { return toggleLabel("COORDINATES", VexClient.areCoordinatesEnabled()); }
    private static Text animationSpeedLabel() {
        return Text.literal("UI ANIMATION SPEED  •  " + VexClient.getAnimationSpeed() + " / 4");
    }

    private static Text toggleLabel(String name, boolean enabled) {
        return Text.literal(name + "   " + (enabled ? "● ON" : "○ OFF"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int panelHeight = PANEL_HEIGHT;
        int bottom = Math.min(height - 6, panelTop + panelHeight);
        context.fill(0, 0, width, height, 0x9906000D);

        long elapsed = Math.max(0L, System.nanoTime() - openedAt);
        float duration = 520_000_000.0F - (VexClient.getAnimationSpeed() - 1) * 105_000_000.0F;
        float progress = Math.min(1.0F, elapsed / duration);
        float eased = 1.0F - (float) Math.pow(1.0F - progress, 3.0F);
        double slideOffset = (1.0F - eased) * 16.0F;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0.0F, (float) slideOffset);

        // Soft purple frame with a moving highlight during the entrance.
        context.fill(panelLeft - 1, panelTop - 1, panelLeft + panelWidth + 1, bottom + 1, 0xFF5C3A86);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth, bottom, 0xF0120C20);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 3, 0xFFB58CFF);
        int glowWidth = Math.max(0, Math.min(panelWidth, Math.round(panelWidth * eased)));
        context.fill(panelLeft, panelTop + 3, panelLeft + glowWidth, panelTop + 5, 0xAA8B5CF6);

        // A restrained moving highlight gives the control center a live client feel.
        int sweepWidth = Math.max(24, panelWidth / 5);
        int sweepTravel = panelWidth + sweepWidth;
        int sweepX = panelLeft - sweepWidth
                + (int) ((elapsed / 3_000_000L) % Math.max(1, sweepTravel));
        int sweepLeft = Math.max(panelLeft, sweepX);
        int sweepRight = Math.min(panelLeft + panelWidth, sweepX + sweepWidth);
        if (sweepRight > sweepLeft) {
            context.fill(sweepLeft, panelTop + 1, sweepRight, panelTop + 2, 0x665F43A0);
        }

        // Tiny status lights are decorative only; module states remain controlled below.
        int statusY = panelTop + 22;
        for (int i = 0; i < 3; i++) {
            int lightX = panelLeft + panelWidth - 68 + i * 14;
            int lightAlpha = 125 + (int) (Math.sin(elapsed / 220_000_000.0 + i) * 55);
            int lightColor = (lightAlpha << 24) | (i == 0 ? 0xB58CFF : (i == 1 ? 0x8B6BEA : 0xD6B8FF));
            context.fill(lightX, statusY, lightX + 5, statusY + 5, lightColor);
        }

        context.drawTextWithShadow(textRenderer, "VEX CLIENT", panelLeft + 20,
                panelTop + 19, 0xFFF7F1FF);
        context.drawTextWithShadow(textRenderer, "CONTROL CENTER", panelLeft + 20,
                panelTop + 37, 0xFFB58CFF);
        context.fill(panelLeft + 20, panelTop + 58, panelLeft + panelWidth - 20,
                panelTop + 59, 0xFF493064);

        context.drawTextWithShadow(textRenderer, "VISUAL MODULES", panelLeft + 20,
                panelTop + 72, 0xFFF4EDFF);
        context.drawTextWithShadow(textRenderer, "MOD MENU  •  HUD EDITOR  •  ZOOM  •  PERFORMANCE",
                panelLeft + 20, panelTop + 88, 0xFFAA9BBF);
        context.drawTextWithShadow(textRenderer, "VEX  /  SETTINGS SAVED AUTOMATICALLY",
                panelLeft + 20, panelTop + 378, 0xFFAA9BBF);
        context.drawTextWithShadow(textRenderer, "CORE ONLINE",
                panelLeft + panelWidth - 94, panelTop + 378, 0xFFBFA2FF);
        context.fill(panelLeft + 20, panelTop + 396, panelLeft + panelWidth - 20,
                panelTop + 397, 0xFF38264D);
        int footerProgress = 24 + (int) ((elapsed / 8_000_000L) % Math.max(1, panelWidth - 48));
        context.fill(panelLeft + 20, panelTop + 396,
                Math.min(panelLeft + panelWidth - 20, panelLeft + 20 + footerProgress),
                panelTop + 397, 0xFF9A6BEA);

        super.render(context, mouseX, mouseY, delta);

        // Thin purple outline gives buttons a client-style hover response
        // without replacing Minecraft's native click and focus handling.
        for (int[] bounds : buttonBounds) {
            int x = bounds[0];
            int y = bounds[1];
            int w = bounds[2];
            int h = bounds[3];
            if (mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h) {
                int glow = 0xFFE0C8FF;
                context.fill(x, y, x + w, y + 1, glow);
                context.fill(x, y + h - 1, x + w, y + h, glow);
                context.fill(x, y, x + 1, y + h, glow);
                context.fill(x + w - 1, y, x + w, y + h, glow);
            }
        }
        context.getMatrices().popMatrix();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
