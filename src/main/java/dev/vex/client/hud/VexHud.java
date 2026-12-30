package dev.vex.client.hud;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import dev.vex.client.VexClient;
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

        int x = 8;
        int y = 8;
        context.drawTextWithShadow(client.textRenderer, "VEX", x, y, 0xFFB58CFF);
        context.drawTextWithShadow(client.textRenderer,
                Formatting.GRAY + "FPS " + Formatting.WHITE + client.getCurrentFps(),
                x, y + 12, 0xFFF5EEFF);

        int ping = client.player.networkHandler == null ? 0
                : client.player.networkHandler.getPlayerListEntry(client.player.getUuid()) == null ? 0
                : client.player.networkHandler.getPlayerListEntry(client.player.getUuid()).getLatency();
        if (VexClient.isPingEnabled()) {
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + "PING " + Formatting.WHITE + ping + "ms",
                    x, row, 0xFFFFFFFF);
            row += 12;
        }

        if (VexClient.areCoordinatesEnabled()) {
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + "XYZ " + Formatting.WHITE
                            + String.format("%.1f %.1f %.1f",
                            client.player.getX(), client.player.getY(), client.player.getZ()),
                    x, row, 0xFFFFFFFF);
        }
    }
}
