package dev.vex.client.hud;

import dev.vex.client.VexClient;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Formatting;

public final class VexHud {
    private VexHud() {}

    public static void register() {
        HudRenderCallback.EVENT.register(VexHud::render);
    }

    private static void render(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden || !VexClient.isHudEnabled()) {
            return;
        }

        int x = 9;
        int top = 5;
        int row = 10;
        int enabledRows = (VexClient.isFpsEnabled() ? 1 : 0)
                + (VexClient.isPingEnabled() ? 1 : 0)
                + (VexClient.areCoordinatesEnabled() ? 1 : 0);
        int panelWidth = 125;
        String coordinates = String.format("%.1f %.1f %.1f",
                client.player.getX(), client.player.getY(), client.player.getZ());
        if (VexClient.areCoordinatesEnabled()) {
            panelWidth = Math.max(panelWidth,
                    client.textRenderer.getWidth("XYZ " + coordinates) + 18);
        }
        int panelHeight = 23 + enabledRows * 12;

        context.fill(x - 5, top, x - 5 + panelWidth, top + panelHeight, 0x68120B1D);
        context.fill(x - 5, top, x - 5 + panelWidth, top + 2, 0xFF9B6BDF);
        context.drawTextWithShadow(client.textRenderer, "VEX CLIENT", x, row, 0xFFB58CFF);
        row += 14;

        if (VexClient.isFpsEnabled()) {
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + "FPS " + Formatting.WHITE + client.getCurrentFps(),
                    x, row, 0xFFF5EEFF);
            row += 12;
        }

        if (VexClient.isPingEnabled()) {
            String pingLabel;
            if (client.isInSingleplayer()) {
                pingLabel = "LOCAL";
            } else if (client.player.networkHandler == null) {
                pingLabel = "N/A";
            } else {
                var playerEntry = client.player.networkHandler.getPlayerListEntry(client.player.getUuid());
                pingLabel = playerEntry == null ? "N/A" : playerEntry.getLatency() + "ms";
            }
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + "PING " + Formatting.WHITE + pingLabel,
                    x, row, 0xFFF5EEFF);
            row += 12;
        }

        if (VexClient.areCoordinatesEnabled()) {
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + "XYZ " + Formatting.WHITE + coordinates,
                    x, row, 0xFFF5EEFF);
        }
    }
}
