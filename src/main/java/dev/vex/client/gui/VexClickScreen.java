package dev.vex.client.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class VexClickScreen extends Screen {
    private static final int PANEL_WIDTH = 260;
    private static final int PANEL_HEIGHT = 190;

    public VexClickScreen() {
        super(Text.literal("Vex Client"));
    }

    @Override
    protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;

        addDrawableChild(ButtonWidget.builder(Text.literal("HUD: enabled"), button -> {
            button.setMessage(Text.literal("HUD: enabled"));
        }).dimensions(left + 18, top + 58, 224, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Zoom: hold C"), button -> {})
                .dimensions(left + 18, top + 84, 224, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> close())
                .dimensions(left + 18, top + 136, 224, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;

        context.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xE8171B25);
        context.fill(left, top, left + PANEL_WIDTH, top + 2, 0xFF38BDF8);
        context.drawTextWithShadow(textRenderer, "VEX CLIENT", left + 18, top + 18, 0xFF38BDF8);
        context.drawTextWithShadow(textRenderer, "Client utilities", left + 18, top + 34, 0xFFB8C2D1);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
