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
        int row = 10;
        context.fill(x - 5, row - 5, x + 116, row + 54, 0x68120B1D);
        context.fill(x - 5, row - 5, x + 116, row - 3, 0xFF9B6BDF);
        context.drawTextWithShadow(client.textRenderer, "VEX CLIENT", x, row, 0xFFB58CFF);
        row += 14;

        if (VexClient.isFpsEnabled()) {
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + "FPS " + Formatting.WHITE + client.getCurrentFps(),
                    x, row, 0xFFF5EEFF);
            row += 12;
        }

        if (VexClient.isPingEnabled()) {
            int ping = client.player.networkHandler == null ? 0
                    : client.player.networkHandler.getPlayerListEntry(client.player.getUuid()) == null ? 0
                    : client.player.networkHandler.getPlayerListEntry(client.player.getUuid()).getLatency();
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + "PING " + Formatting.WHITE + ping + "ms",
                    x, row, 0xFFF5EEFF);
            row += 12;
        }

        if (VexClient.areCoordinatesEnabled()) {
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + "XYZ " + Formatting.WHITE
                            + String.format("%.1f %.1f %.1f",
                            client.player.getX(), client.player.getY(), client.player.getZ()),
                    x, row, 0xFFF5EEFF);
        }
    }
}
