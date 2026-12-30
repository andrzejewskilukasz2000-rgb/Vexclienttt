package dev.vex.client.gui;

import dev.vex.client.VexClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class VexClickScreen extends Screen {
    private static final int PANEL_WIDTH = 360;
    private static final int PANEL_HEIGHT = 258;
    private int animationTicks;

    public VexClickScreen() {
        super(Text.literal("Vex Client"));
    }

    @Override
    protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;

        addDrawableChild(ButtonWidget.builder(hudLabel(), button -> {
            VexClient.setHudEnabled(!VexClient.isHudEnabled());
            button.setMessage(hudLabel());
        }).dimensions(left + 20, top + 92, 154, 25).build());

        addDrawableChild(ButtonWidget.builder(fpsLabel(), button -> {
            VexClient.setFpsEnabled(!VexClient.isFpsEnabled());
            button.setMessage(fpsLabel());
        }).dimensions(left + 186, top + 92, 154, 25).build());

        addDrawableChild(ButtonWidget.builder(pingLabel(), button -> {
            VexClient.setPingEnabled(!VexClient.isPingEnabled());
            button.setMessage(pingLabel());
        }).dimensions(left + 20, top + 125, 154, 25).build());

        addDrawableChild(ButtonWidget.builder(coordsLabel(), button -> {
            VexClient.setCoordinatesEnabled(!VexClient.areCoordinatesEnabled());
            button.setMessage(coordsLabel());
        }).dimensions(left + 186, top + 125, 154, 25).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("ZOOM  ·  HOLD C"), button -> {})
                .dimensions(left + 20, top + 169, 320, 24).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("DONE"), button -> close())
                .dimensions(left + 20, top + 214, 320, 24).build());
    }

    private static Text hudLabel() { return toggleLabel("HUD", VexClient.isHudEnabled()); }
    private static Text fpsLabel() { return toggleLabel("FPS", VexClient.isFpsEnabled()); }
    private static Text pingLabel() { return toggleLabel("PING", VexClient.isPingEnabled()); }
    private static Text coordsLabel() { return toggleLabel("COORDINATES", VexClient.areCoordinatesEnabled()); }

    private static Text toggleLabel(String name, boolean enabled) {
        return Text.literal(name + "  ·  " + (enabled ? "ON" : "OFF"));
    }

    @Override
    public void tick() {
        super.tick();
        if (animationTicks < 12) animationTicks++;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        float progress = Math.min(1.0f, (animationTicks + delta) / 12.0f);
        int slide = (int) ((1.0f - progress) * 12);

        context.fill(0, 0, width, height, 0x77090013);
        context.fill(left, top + slide, left + PANEL_WIDTH, top + PANEL_HEIGHT + slide, 0xF0181226);
        context.fill(left, top + slide, left + PANEL_WIDTH, top + 3 + slide, 0xFFB58CFF);
        context.fill(left + 18, top + 60 + slide, left + PANEL_WIDTH - 18, top + 61 + slide, 0xFF493064);
        context.drawTextWithShadow(textRenderer, "VEX CLIENT", left + 20, top + 20 + slide, 0xFFB58CFF);
        context.drawTextWithShadow(textRenderer, "CUSTOM CLIENT  /  1.21.11", left + 20, top + 38 + slide, 0xFFC9B9E8);
        context.drawTextWithShadow(textRenderer, "HUD MODULES", left + 20, top + 73 + slide, 0xFFF4EDFF);
        context.drawTextWithShadow(textRenderer, "Toggle each overlay element independently", left + 20, top + 199 + slide, 0xFFAA9BBF);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
