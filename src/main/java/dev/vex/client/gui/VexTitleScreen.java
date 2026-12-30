package dev.vex.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Full Vex Client replacement for the vanilla title screen.
 * All actions still open the real Minecraft screens.
 */
public final class VexTitleScreen extends Screen {
    private static final int PURPLE = 0xFF9B6BDF;
    private static final int PANEL = 0xE90D0917;
    private final List<MenuButton> vexButtons = new ArrayList<>();
    private long openedAt;

    public VexTitleScreen() {
        super(Text.literal("Vex Client"));
    }

    @Override
    protected void init() {
        openedAt = System.nanoTime();
        clearChildren();
        vexButtons.clear();

        boolean wide = width >= 760 && height >= 340;
        int buttonHeight = height < 240 ? 23 : (wide ? 42 : 32);
        int gap = height < 240 ? 4 : (wide ? 8 : 7);

        if (wide) {
            int left = 46;
            int contentWidth = Math.min(560, width - 330);
            int buttonWidth = (contentWidth - gap * 2) / 3;
            int y = height / 2 + 28;

            addVexButton("SINGLEPLAYER", left, y, buttonWidth, buttonHeight, true,
                    () -> client.setScreen(new SelectWorldScreen(this)));
            addVexButton("MULTIPLAYER", left + buttonWidth + gap, y, buttonWidth,
                    buttonHeight, false,
                    () -> client.setScreen(new MultiplayerScreen(this)));
            addVexButton("VEX MENU", left + (buttonWidth + gap) * 2, y,
                    buttonWidth, buttonHeight, false,
                    () -> client.setScreen(new VexClickScreen(this)));

        } else {
            int left = Math.max(14, (width - Math.min(360, width - 28)) / 2);
            int buttonWidth = Math.min(360, width - 28);
            int totalHeight = buttonHeight * 3 + gap * 2;
            int y;
            if (height < 240) {
                y = Math.max(40, Math.min((height - totalHeight) / 2 + 25,
                        height - totalHeight - 30));
            } else if (height < 340) {
                y = Math.max(112, (height - totalHeight) / 2 + 33);
            } else {
                y = Math.max(182, height / 2 + 20);
            }

            addVexButton("SINGLEPLAYER", left, y, buttonWidth, buttonHeight, true,
                    () -> client.setScreen(new SelectWorldScreen(this)));
            addVexButton("MULTIPLAYER", left, y + buttonHeight + gap,
                    buttonWidth, buttonHeight, false,
                    () -> client.setScreen(new MultiplayerScreen(this)));
            addVexButton("OPEN VEX CONTROL CENTER", left,
                    y + (buttonHeight + gap) * 2, buttonWidth, buttonHeight, false,
                    () -> client.setScreen(new VexClickScreen()));
        }

        int utilityWidth = width < 430 ? 62 : 82;
        int exitWidth = width < 430 ? 44 : 58;
        int right = width - 14;
        addVexButton(width < 430 ? "OPT" : "SETTINGS",
                right - exitWidth - 7 - utilityWidth, 14, utilityWidth, 23, false,
                () -> client.setScreen(new OptionsScreen(this, client.options)));
        addVexButton("EXIT", right - exitWidth, 14, exitWidth, 23, false,
                () -> client.scheduleStop());
    }

    private void addVexButton(String label, int x, int y, int buttonWidth, int buttonHeight,
                              boolean primary, Runnable action) {
        ButtonWidget widget = ButtonWidget.builder(Text.literal(label), button -> action.run())
                .dimensions(x, y, buttonWidth, buttonHeight)
                .build();
        addDrawableChild(widget);
        vexButtons.add(new MenuButton(label, x, y, buttonWidth, buttonHeight, primary));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        long now = System.nanoTime();
        float pulse = (float) ((Math.sin(now / 520_000_000.0) + 1.0) * 0.5);

        context.fill(0, 0, width, height, 0xD9080610);
        context.fill(0, 0, width, 54, 0xEF0B0813);
        context.fill(0, 52, width, 54, 0xFF2B1C3C);

        int scanX = (int) ((now / 8_000_000L) % Math.max(1, width + 140)) - 140;
        context.fill(scanX, 52, scanX + 140, 54, blendPurple(pulse));
        // A subtle animated accent under the brand keeps the title screen alive.
        int accentWidth = Math.round(width * (0.18F + pulse * 0.12F));
        context.fill(0, 54, accentWidth, 55, 0x553F2B5B);

        drawBrand(context);

        long elapsed = Math.max(0L, now - openedAt);
        float entrance = Math.min(1.0F, elapsed / 480_000_000.0F);
        float easedEntrance = 1.0F - (float) Math.pow(1.0F - entrance, 3.0F);
        float heroOffset = (1.0F - easedEntrance) * 13.0F;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0.0F, heroOffset);
        drawHero(context, pulse);
        drawStatusPanel(context, pulse);
        context.getMatrices().popMatrix();
        drawFooter(context);

        super.render(context, mouseX, mouseY, delta);

        for (MenuButton button : vexButtons) {
            drawButtonFace(context, button, mouseX, mouseY, pulse);
        }

    }

    private void drawBrand(DrawContext context) {
        context.fill(18, 14, 46, 42, 0xFF251737);
        context.fill(18, 14, 46, 17, PURPLE);
        context.fill(18, 39, 46, 42, 0xFF6D49A7);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("V"),
                32, 21, 0xFFFFFFFF);
        context.drawTextWithShadow(textRenderer, "VEX CLIENT", 56, 17, 0xFFF7F1FF);
        context.drawTextWithShadow(textRenderer, "PURPLE EDITION", 56, 31, 0xFFBFA9DD);
        if (width >= 430) {
            context.drawTextWithShadow(textRenderer, "FABRIC CLIENT", 170, 23, 0xFFB9A8D0);
        }
    }

    private void drawHero(DrawContext context, float pulse) {
        int left = width >= 760 && height >= 340 ? 46 : Math.max(18, (width - 360) / 2);
        int top = height >= 340 ? Math.max(76, height / 2 - 112) : 42;

        context.fill(left, top - 8, left + 36, top - 6, blendPurple(pulse));
        if (height >= 340) {
            context.drawTextWithShadow(textRenderer, "WELCOME TO YOUR CLIENT",
                    left, top, 0xFFBFA9DD);
            context.drawTextWithShadow(textRenderer, "VEX CLIENT",
                    left, top + 20, 0xFFFFFFFF);
            context.drawTextWithShadow(textRenderer, "YOUR WORLD. YOUR SPACE.",
                    left + 1, top + 43, 0xFFD0C3E2);
            context.drawTextWithShadow(textRenderer, "A cleaner way to play Minecraft.",
                    left + 1, top + 59, 0xFF9889AA);

            int pillY = top + 82;
            context.fill(left, pillY, left + 150, pillY + 19, 0xC51B1428);
            context.fill(left, pillY, left + 2, pillY + 19, PURPLE);
            context.drawTextWithShadow(textRenderer, "1.21.11  •  CUSTOM UI",
                    left + 10, pillY + 6, 0xFFDCCCF4);
        } else {
            context.drawTextWithShadow(textRenderer, "VEX CLIENT",
                    left, top + 8, 0xFFFFFFFF);
            context.drawTextWithShadow(textRenderer, "YOUR WORLD. YOUR SPACE.",
                    left + 1, top + 25, 0xFFBFA9DD);
        }
    }

    private void drawStatusPanel(DrawContext context, float pulse) {
        if (width < 760 || height < 340) return;

        int panelWidth = 224;
        int panelHeight = 212;
        int x = width - panelWidth - 42;
        int y = Math.max(78, height / 2 - 116);

        context.fill(x - 1, y - 1, x + panelWidth + 1, y + panelHeight + 1,
                0xFF473064);
        context.fill(x, y, x + panelWidth, y + panelHeight, PANEL);
        context.fill(x, y, x + panelWidth, y + 2, PURPLE);
        context.drawTextWithShadow(textRenderer, "CLIENT SNAPSHOT",
                x + 16, y + 17, 0xFFF3EBFF);
        context.drawTextWithShadow(textRenderer, "YOUR SESSION",
                x + 16, y + 43, 0xFF9F8CAF);
        context.drawTextWithShadow(textRenderer,
                MinecraftClient.getInstance().getSession().getUsername(),
                x + 16, y + 58, 0xFFE7DDF8);

        context.fill(x + 16, y + 83, x + panelWidth - 16, y + 84, 0xFF38264D);
        drawStatusRow(context, x + 16, y + 98, "GAME VERSION", "1.21.11");
        drawStatusRow(context, x + 16, y + 127, "MOD LOADER", "FABRIC");
        drawStatusRow(context, x + 16, y + 156, "INTERFACE", "VEX PURPLE");

        int dot = pulse > 0.5f ? 0xFF9C7AFF : 0xFF6E4DA8;
        context.fill(x + 16, y + 184, x + 22, y + 190, dot);
        context.drawTextWithShadow(textRenderer, "CLIENT UI ACTIVE",
                x + 30, y + 183, 0xFFBDAED0);
    }

    private void drawStatusRow(DrawContext context, int x, int y, String label, String value) {
        context.drawTextWithShadow(textRenderer, label, x, y, 0xFF9889AA);
        int valueWidth = textRenderer.getWidth(value);
        context.drawTextWithShadow(textRenderer, value,
                x + 192 - valueWidth, y, 0xFFE5D9F5);
    }

    private void drawFooter(DrawContext context) {
        context.fill(0, height - 23, width, height, 0xE90A0711);
        context.fill(0, height - 24, width, height - 23, 0xFF332246);
        context.drawTextWithShadow(textRenderer, "VEX CLIENT  •  PURPLE EDITION",
                16, height - 15, 0xFFB9A8D0);
        String hint = "RIGHT SHIFT  /  CONTROL CENTER";
        int hintWidth = textRenderer.getWidth(hint);
        context.drawTextWithShadow(textRenderer, hint,
                Math.max(16, width - hintWidth - 16), height - 15, 0xFF8F80A3);
    }

    private void drawButtonFace(DrawContext context, MenuButton button,
                                int mouseX, int mouseY, float pulse) {
        boolean hovered = mouseX >= button.x && mouseX < button.x + button.width
                && mouseY >= button.y && mouseY < button.y + button.height;
        int background;
        if (button.primary) {
            background = hovered ? 0xFF6843A0 : 0xFF4A2F75;
        } else {
            background = hovered ? 0xFF30203F : 0xFF171120;
        }

        int hoverGlow = hovered ? blendPurple(0.55F + pulse * 0.45F) : 0xFF493360;
        context.fill(button.x - 1, button.y - 1,
                button.x + button.width + 1, button.y + button.height + 1,
                hoverGlow);
        context.fill(button.x, button.y,
                button.x + button.width, button.y + button.height, background);
        context.fill(button.x, button.y, button.x + 3,
                button.y + button.height, button.primary ? blendPurple(pulse) : 0xFF76559F);

        int textColor = button.primary || hovered ? 0xFFFFFFFF : 0xFFD6C9E8;
        int textWidth = textRenderer.getWidth(button.label);
        context.drawTextWithShadow(textRenderer, button.label,
                button.x + (button.width - textWidth) / 2,
                button.y + (button.height - 8) / 2, textColor);
        if (hovered) {
            context.fill(button.x + 10, button.y + button.height - 2,
                    button.x + button.width - 10, button.y + button.height - 1,
                    0xFFCEB6FF);
        }
    }

    private int blendPurple(float pulse) {
        int red = 133 + (int) (pulse * 54);
        int green = 83 + (int) (pulse * 39);
        int blue = 222 + (int) (pulse * 28);
        return 0xFF000000 | red << 16 | green << 8 | Math.min(255, blue);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private record MenuButton(String label, int x, int y, int width, int height,
                              boolean primary) {
    }
}
