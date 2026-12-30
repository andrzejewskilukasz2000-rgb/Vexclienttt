package dev.vex.client.gui;

import dev.vex.client.VexClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class VexHudScreen extends Screen {
    private final Screen parent;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private boolean draggingHud;
    private int selectedHudElement;
    private boolean moveWholeHud;
    private int dragAreaLeft;
    private int dragAreaTop;
    private int dragAreaRight;
    private int dragAreaBottom;
    private int previewX;
    private int previewY;
    private int previewWidth = 42;
    private int previewHeight = 12;

    public VexHudScreen(Screen parent) {
        super(Text.literal("Vex HUD Editor"));
        this.parent = parent;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    @Override
    protected void init() {
        clearChildren();
        panelWidth = Math.min(470, Math.max(280, width - 24));
        panelHeight = Math.min(440, Math.max(390, height - 18));
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;

        int innerWidth = panelWidth - 40;
        int gap = 8;
        int buttonWidth = (innerWidth - gap) / 2;
        int left = panelLeft + 20;
        int right = left + buttonWidth + gap;
        int firstY = panelTop + 112;
        int rowGap = 36;

        addToggle("MASTER HUD", VexClient.isHudEnabled(), left, firstY, buttonWidth,
                value -> VexClient.setHudEnabled(value), button -> button.setMessage(label("MASTER HUD", VexClient.isHudEnabled())));
        addToggle("FPS COUNTER", VexClient.isFpsEnabled(), right, firstY, buttonWidth,
                value -> VexClient.setFpsEnabled(value), button -> button.setMessage(label("FPS COUNTER", VexClient.isFpsEnabled())));
        addToggle("SERVER PING", VexClient.isPingEnabled(), left, firstY + rowGap, buttonWidth,
                value -> VexClient.setPingEnabled(value), button -> button.setMessage(label("SERVER PING", VexClient.isPingEnabled())));
        addToggle("COORDINATES", VexClient.areCoordinatesEnabled(), right, firstY + rowGap, buttonWidth,
                value -> VexClient.setCoordinatesEnabled(value), button -> button.setMessage(label("COORDINATES", VexClient.areCoordinatesEnabled())));
        addToggle("ARMOR STATUS", VexClient.isArmorHudEnabled(), left, firstY + rowGap * 2, buttonWidth,
                value -> VexClient.setArmorHudEnabled(value), button -> button.setMessage(label("ARMOR STATUS", VexClient.isArmorHudEnabled())));
        addToggle("POTION EFFECTS", VexClient.isPotionHudEnabled(), right, firstY + rowGap * 2, buttonWidth,
                value -> VexClient.setPotionHudEnabled(value), button -> button.setMessage(label("POTION EFFECTS", VexClient.isPotionHudEnabled())));

        int moveY = panelTop + 220;
        addDrawableChild(ButtonWidget.builder(selectedElementLabel(), button -> {
            selectedHudElement = (selectedHudElement + 1) % 5;
            button.setMessage(selectedElementLabel());
        }).dimensions(left, moveY, buttonWidth, 26).build());
        addDrawableChild(ButtonWidget.builder(accentLabel(), button -> {
            VexClient.cycleHudAccent();
            button.setMessage(accentLabel());
        }).dimensions(right, moveY, buttonWidth, 26).build());

        int moveGap = 6;
        int moveWidth = (innerWidth - moveGap * 3) / 4;
        addDrawableChild(ButtonWidget.builder(Text.literal("←"), button -> moveSelected(-10, 0))
                .dimensions(left, moveY + 32, moveWidth, 27).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("↑"), button -> moveSelected(0, -10))
                .dimensions(left + moveWidth + moveGap, moveY + 32, moveWidth, 27).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("↓"), button -> moveSelected(0, 10))
                .dimensions(left + (moveWidth + moveGap) * 2, moveY + 32, moveWidth, 27).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("→"), button -> moveSelected(10, 0))
                .dimensions(left + (moveWidth + moveGap) * 3, moveY + 32, moveWidth, 27).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("RESET SELECTED"), button -> {
            if (moveWholeHud) VexClient.resetHudPosition();
            else VexClient.resetHudElement(selectedHudElement);
        }).dimensions(left, moveY + 66, buttonWidth, 27).build());
        addDrawableChild(ButtonWidget.builder(moveModeLabel(), button -> {
            moveWholeHud = !moveWholeHud;
            button.setMessage(moveModeLabel());
        }).dimensions(right, moveY + 66, buttonWidth, 27).build());

        dragAreaLeft = left;
        dragAreaRight = left + innerWidth;
        dragAreaTop = panelTop + 326;
        dragAreaBottom = panelTop + panelHeight - 48;

        addDrawableChild(ButtonWidget.builder(Text.literal("DONE  /  BACK"), button -> close())
                .dimensions(left, panelTop + panelHeight - 38, innerWidth, 24).build());
    }

    private static Text accentLabel() {
        String[] names = {"LAVENDER", "CYAN", "PINK", "MINT"};
        return Text.literal("COLOR  •  " + names[VexClient.getHudAccentIndex()]);
    }

    private static final String[] HUD_ELEMENT_NAMES = {"FPS", "PING", "COORDINATES", "ARMOR", "POTIONS"};

    private Text selectedElementLabel() {
        return Text.literal("EDIT MODULE  •  " + HUD_ELEMENT_NAMES[selectedHudElement]);
    }

    private Text moveModeLabel() {
        return Text.literal(moveWholeHud ? "MOVE MODE  •  WHOLE HUD" : "MOVE MODE  •  SELECTED");
    }

    private void moveSelected(int deltaX, int deltaY) {
        if (moveWholeHud) VexClient.moveHud(deltaX, deltaY);
        else VexClient.moveHudElement(selectedHudElement, deltaX, deltaY);
    }

    private void addToggle(String name, boolean initial, int x, int y, int buttonWidth,
                           java.util.function.Consumer<Boolean> setter,
                           java.util.function.Consumer<ButtonWidget> refresh) {
        final boolean[] enabled = {initial};
        ButtonWidget widget = ButtonWidget.builder(label(name, initial), button -> {
            enabled[0] = !enabled[0];
            setter.accept(enabled[0]);
            refresh.accept(button);
        }).dimensions(x, y, buttonWidth, 29).build();
        addDrawableChild(widget);
    }

    private static Text label(String name, boolean enabled) {
        return Text.literal(name + "   " + (enabled ? "● ON" : "○ OFF"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.fill(0, 0, width, height, 0xA9060410);
        context.fill(panelLeft - 1, panelTop - 1, panelLeft + panelWidth + 1,
                panelTop + panelHeight + 1, 0xFF68449A);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth,
                panelTop + panelHeight, 0xF00E0A18);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 3, 0xFFB58CFF);
        context.drawTextWithShadow(textRenderer, "VEX CLIENT", panelLeft + 20,
                panelTop + 18, 0xFFF7F1FF);
        context.drawTextWithShadow(textRenderer, "HUD MODULE SELECTOR", panelLeft + 20,
                panelTop + 38, 0xFFB58CFF);
        context.drawTextWithShadow(textRenderer, "PICK THE OVERLAYS YOU WANT ON YOUR SCREEN",
                panelLeft + 20, panelTop + 65, 0xFFAA9BBF);
        context.fill(panelLeft + 20, panelTop + 84, panelLeft + panelWidth - 20,
                panelTop + 85, 0xFF38264D);
        context.drawTextWithShadow(textRenderer, "FPS  /  PING  /  XYZ  /  ARMOR  /  POTION EFFECTS",
                panelLeft + 20, panelTop + 96, 0xFFD8C8F0);
        context.drawTextWithShadow(textRenderer,
                moveWholeHud
                        ? "WHOLE HUD POSITION  X: " + VexClient.getHudX() + "  Y: " + VexClient.getHudY()
                        : HUD_ELEMENT_NAMES[selectedHudElement] + " OFFSET  X: "
                                + VexClient.getHudElementX(selectedHudElement) + "  Y: "
                                + VexClient.getHudElementY(selectedHudElement),
                panelLeft + 20, panelTop + 205, 0xFFAA9BBF);
        context.fill(dragAreaLeft, dragAreaTop, dragAreaRight, dragAreaBottom, 0xA51A1226);
        context.fill(dragAreaLeft, dragAreaTop, dragAreaRight, dragAreaTop + 1, 0xFF68449A);
        context.drawTextWithShadow(textRenderer,
                moveWholeHud ? "DRAG TO MOVE WHOLE HUD" : "DRAG TO MOVE " + HUD_ELEMENT_NAMES[selectedHudElement],
                dragAreaLeft + 10, dragAreaTop + 8, 0xFFB58CFF);
        int previewTravelX = Math.max(1, dragAreaRight - dragAreaLeft - previewWidth - 24);
        int previewTravelY = Math.max(1, dragAreaBottom - dragAreaTop - previewHeight - 36);
        int gameTravelX = Math.max(1, MinecraftClient.getInstance().getWindow().getScaledWidth() - previewWidth - 10);
        int gameTravelY = Math.max(1, MinecraftClient.getInstance().getWindow().getScaledHeight() - previewHeight - 10);
        int elementX = moveWholeHud ? 0 : VexClient.getHudElementX(selectedHudElement);
        int elementY = moveWholeHud ? 0 : VexClient.getHudElementY(selectedHudElement);
        int effectiveX = Math.max(0, Math.min(gameTravelX, VexClient.getHudX() + elementX));
        int effectiveY = Math.max(0, Math.min(gameTravelY, VexClient.getHudY() + elementY));
        previewX = dragAreaLeft + 12 + Math.round((float) effectiveX / gameTravelX * previewTravelX);
        previewY = dragAreaTop + 24 + Math.round((float) effectiveY / gameTravelY * previewTravelY);
        context.fill(previewX, previewY, previewX + 42, previewY + 12, VexClient.getHudAccent());
        context.drawTextWithShadow(textRenderer, "VEX", previewX + 5, previewY + 2, 0xFF160D20);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        if (button == 0 && mouseX >= previewX && mouseX <= previewX + previewWidth
                && mouseY >= previewY && mouseY <= previewY + previewHeight) {
            draggingHud = true;
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (click.button() == 0 && draggingHud) {
            draggingHud = false;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (draggingHud && click.button() == 0) {
            int previewTravelX = Math.max(1, dragAreaRight - dragAreaLeft - previewWidth - 24);
            int previewTravelY = Math.max(1, dragAreaBottom - dragAreaTop - previewHeight - 36);
            int gameTravelX = Math.max(1, MinecraftClient.getInstance().getWindow().getScaledWidth() - previewWidth - 10);
            int gameTravelY = Math.max(1, MinecraftClient.getInstance().getWindow().getScaledHeight() - previewHeight - 10);
            int moveX = (int) Math.round(deltaX * gameTravelX / (double) previewTravelX);
            int moveY = (int) Math.round(deltaY * gameTravelY / (double) previewTravelY);
            moveSelected(moveX, moveY);
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
