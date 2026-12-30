package dev.vex.client.gui;

import dev.vex.client.VexMotionBlurBridge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class VexMotionBlurScreen extends Screen {
    private final Screen parent;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int selectedLevel;

    public VexMotionBlurScreen(Screen parent) {
        super(Text.literal("Vex Motion Blur"));
        this.parent = parent;
        this.selectedLevel = VexMotionBlurBridge.getLevel();
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    @Override
    protected void init() {
        clearChildren();
        panelWidth = Math.min(440, Math.max(290, width - 24));
        panelHeight = Math.min(300, Math.max(260, height - 18));
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        int innerLeft = panelLeft + 20;
        int innerWidth = panelWidth - 40;
        int gap = 7;
        int buttonWidth = (innerWidth - gap * 3) / 4;
        int y = panelTop + 126;

        for (int level = 1; level <= 4; level++) {
            final int selected = level;
            addDrawableChild(ButtonWidget.builder(levelLabel(level), button -> {
                if (VexMotionBlurBridge.setLevel(selected)) {
                    selectedLevel = selected;
                    clearAndInit();
                }
            }).dimensions(innerLeft + (level - 1) * (buttonWidth + gap), y,
                    buttonWidth, 32).build());
        }

        addDrawableChild(ButtonWidget.builder(Text.literal(
                VexMotionBlurBridge.isEnabled() ? "DISABLE MOTION BLUR" : "ENABLE MOTION BLUR"), button -> {
            boolean enabled = !VexMotionBlurBridge.isEnabled();
            if (VexMotionBlurBridge.setEnabled(enabled)) {
                clearAndInit();
            }
        }).dimensions(innerLeft, y + 52, innerWidth, 28).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("BACK TO MOD MENU"), button -> close())
                .dimensions(innerLeft, panelTop + panelHeight - 40, innerWidth, 24).build());
    }

    private Text levelLabel(int level) {
        return Text.literal((selectedLevel == level ? "● " : "") + level);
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
        context.drawTextWithShadow(textRenderer, "MOTION BLUR SETTINGS", panelLeft + 20,
                panelTop + 38, 0xFFB58CFF);
        context.drawTextWithShadow(textRenderer, "STRENGTH LEVEL 1 - 4", panelLeft + 20,
                panelTop + 80, 0xFFF0E8FF);
        context.drawTextWithShadow(textRenderer, "1 = subtle     2 = normal     3 = strong     4 = max",
                panelLeft + 20, panelTop + 98, 0xFFAA9BBF);
        context.drawTextWithShadow(textRenderer,
                "Uses Natural Motion Blur's real strength setting (0.50 - 2.00).",
                panelLeft + 20, panelTop + 171, 0xFFAA9BBF);
        context.drawTextWithShadow(textRenderer,
                "Recommended: level 2. Higher levels may affect smoothness.",
                panelLeft + 20, panelTop + 188, 0xFFAA9BBF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
