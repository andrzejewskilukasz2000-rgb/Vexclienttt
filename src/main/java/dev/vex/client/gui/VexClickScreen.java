package dev.vex.client.gui;

import dev.vex.client.VexClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class VexClickScreen extends Screen {
    private static final int PANEL_WIDTH = 340;
    private static final int PANEL_HEIGHT = 238;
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
        }).dimensions(left + 20, top + 92, 145, 24).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Zoom  ·  Hold C"), button -> {})
                .dimensions(left + 175, top + 92, 145, 24).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> close())
                .dimensions(left + 20, top + 190, 300, 24).build());
    }

    private static Text hudLabel() {
        return Text.literal("HUD  ·  " + (VexClient.isHudEnabled() ? "ON" : "OFF"));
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
        context.drawTextWithShadow(textRenderer, "VEX CLIENT", left + 20, top + 20 + slide, 0xFF38BDF8);
        context.drawTextWithShadow(textRenderer, "CUSTOM CLIENT  /  1.21.11", left + 20, top + 38 + slide, 0xFFC9B9E8);
        context.drawTextWithShadow(textRenderer, "VISUALS", left + 20, top + 73 + slide, 0xFFF4EDFF);
        context.drawTextWithShadow(textRenderer, "Lightweight client modules", left + 20, top + 164 + slide, 0xFFAA9BBF);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
