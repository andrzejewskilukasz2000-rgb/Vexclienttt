package dev.vex.client.gui;

import dev.vex.client.VexClient;
import dev.vex.client.VexMotionBlurBridge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class VexModsScreen extends Screen {
    private final Screen parent;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int rowStart;
    private int rowHeight = 48;
    private int[][] rowBounds = new int[0][0];

    public VexModsScreen(Screen parent) {
        super(Text.literal("Vex Modules"));
        this.parent = parent;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    @Override
    protected void init() {
        clearChildren();
        panelWidth = Math.min(520, Math.max(300, width - 24));
        panelHeight = Math.min(370, Math.max(310, height - 18));
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        rowStart = panelTop + 112;
        rowBounds = new int[][] {
                {panelLeft + 14, rowStart - 5, panelWidth - 28, 40},
                {panelLeft + 14, rowStart + rowHeight - 5, panelWidth - 28, 40},
                {panelLeft + 14, rowStart + rowHeight * 2 - 5, panelWidth - 28, 40}
        };

        addModuleRow("MOTION BLUR", VexMotionBlurBridge.isAvailable()
                        ? (VexMotionBlurBridge.isEnabled() ? "● ON" : "○ OFF")
                        : "NOT INSTALLED",
                0, VexMotionBlurBridge.isAvailable(), button -> {
                    VexMotionBlurBridge.setEnabled(!VexMotionBlurBridge.isEnabled());
                    button.setMessage(Text.literal("MOTION BLUR   " +
                            (VexMotionBlurBridge.isEnabled() ? "● ON" : "○ OFF")));
                });

        addModuleRow("VEX HUD", VexClient.isHudEnabled() ? "● ON" : "○ OFF",
                1, true, button -> {
                    VexClient.setHudEnabled(!VexClient.isHudEnabled());
                    button.setMessage(Text.literal("VEX HUD   " +
                            (VexClient.isHudEnabled() ? "● ON" : "○ OFF")));
                });

        addModuleRow("VEX ZOOM", VexClient.isZoomEnabled() ? "● ON" : "○ OFF",
                2, true, button -> {
                    VexClient.setZoomEnabled(!VexClient.isZoomEnabled());
                    button.setMessage(Text.literal("VEX ZOOM   " +
                            (VexClient.isZoomEnabled() ? "● ON" : "○ OFF")));
                });

        addDrawableChild(ButtonWidget.builder(Text.literal("BACK TO VEX MENU"), button -> close())
                .dimensions(panelLeft + 20, panelTop + panelHeight - 38, panelWidth - 40, 24).build());
    }

    private void addModuleRow(String name, String state, int index, boolean available,
                              java.util.function.Consumer<ButtonWidget> toggle) {
        int y = rowStart + index * rowHeight;
        int left = panelLeft + 20;
        int totalWidth = panelWidth - 40;
        int settingsWidth = Math.min(112, totalWidth / 3);
        int gap = 7;
        ButtonWidget module = ButtonWidget.builder(
                Text.literal(name + "   " + state), toggle::accept)
                .dimensions(left, y, totalWidth - settingsWidth - gap, 30).build();
        module.active = available;
        addDrawableChild(module);

        ButtonWidget settings = ButtonWidget.builder(Text.literal("SETTINGS"), button ->
                openSettings(index))
                .dimensions(left + totalWidth - settingsWidth, y, settingsWidth, 30).build();
        settings.active = available || index != 0;
        addDrawableChild(settings);
    }

    private void openSettings(int index) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (index == 0 && VexMotionBlurBridge.isAvailable()) {
            client.setScreen(new VexMotionBlurScreen(this));
        } else if (index == 1) {
            client.setScreen(new VexHudScreen(this));
        } else if (index == 2) {
            client.setScreen(new VexZoomScreen(this));
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 1 && click.x() >= panelLeft && click.x() <= panelLeft + panelWidth) {
            int index = (int) ((click.y() - rowStart) / rowHeight);
            if (index >= 0 && index <= 2 && click.y() >= rowStart + index * rowHeight
                    && click.y() <= rowStart + index * rowHeight + 30) {
                if (index != 0 || VexMotionBlurBridge.isAvailable()) {
                    openSettings(index);
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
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
        context.drawTextWithShadow(textRenderer, "MOD MENU", panelLeft + 20,
                panelTop + 38, 0xFFB58CFF);
        context.drawTextWithShadow(textRenderer, "LEFT CLICK: TOGGLE     RIGHT CLICK: SETTINGS",
                panelLeft + 20, panelTop + 72, 0xFFAA9BBF);
        int availableCount = (VexMotionBlurBridge.isAvailable() ? 1 : 0) + 2;
        context.drawTextWithShadow(textRenderer, availableCount + " VEX MODULES READY",
                panelLeft + panelWidth - 150, panelTop + 38, 0xFFBFA2FF);
        context.fill(panelLeft + 20, panelTop + 91, panelLeft + panelWidth - 20,
                panelTop + 92, 0xFF38264D);
        super.render(context, mouseX, mouseY, delta);

        // Draw subtle module-card outlines after widgets so hover state stays visible.
        for (int i = 0; i < rowBounds.length; i++) {
            int[] bounds = rowBounds[i];
            int x = bounds[0];
            int y = bounds[1];
            int w = bounds[2];
            int h = bounds[3];
            boolean hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
            int edge = hovered ? 0xFFD8B8FF : 0x805B4778;
            context.fill(x, y, x + w, y + 1, edge);
            context.fill(x, y + h - 1, x + w, y + h, edge);
            context.fill(x, y, x + 1, y + h, edge);
            context.fill(x + w - 1, y, x + w, y + h, edge);
            if (hovered) {
                context.fill(x + 2, y + 2, x + 3, y + h - 2, 0xFF9A6BEA);
            }
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
