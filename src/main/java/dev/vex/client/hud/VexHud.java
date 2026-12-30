package dev.vex.client.hud;

import dev.vex.client.VexClient;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Formatting;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;

import java.util.List;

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

        int x = VexClient.getHudX();
        int top = VexClient.getHudY();
        int row = top + 5;
        int enabledRows = (VexClient.isFpsEnabled() ? 1 : 0)
                + (VexClient.isPingEnabled() ? 1 : 0)
                + (VexClient.areCoordinatesEnabled() ? 1 : 0)
                + (VexClient.isArmorHudEnabled() ? 1 : 0)
                + (VexClient.isPotionHudEnabled() ? Math.min(3, client.player.getStatusEffects().size()) : 0);
        int panelWidth = 125;
        String coordinates = String.format("%.1f %.1f %.1f",
                client.player.getX(), client.player.getY(), client.player.getZ());
        if (VexClient.areCoordinatesEnabled()) {
            panelWidth = Math.max(panelWidth,
                    client.textRenderer.getWidth("XYZ " + coordinates) + 18);
        }
        if (VexClient.isArmorHudEnabled()) {
            panelWidth = Math.max(panelWidth, client.textRenderer.getWidth("ARMOR 100%  100%  100%  100%") + 18);
        }
        if (VexClient.isPotionHudEnabled()) {
            for (StatusEffectInstance effect : client.player.getStatusEffects()) {
                panelWidth = Math.max(panelWidth,
                        client.textRenderer.getWidth("EFFECT " + effect.getEffectType().value().getName().getString() + " VIII") + 18);
            }
        }
        int panelHeight = 23 + enabledRows * 12;
        x = Math.max(5, Math.min(x, Math.max(5, client.getWindow().getScaledWidth() - panelWidth - 5)));
        top = Math.max(5, Math.min(top, Math.max(5, client.getWindow().getScaledHeight() - panelHeight - 5)));
        row = top + 5;
        int accent = VexClient.getHudAccent();

        context.fill(x - 5, top, x - 5 + panelWidth, top + panelHeight, 0x68120B1D);
        context.fill(x - 5, top, x - 5 + panelWidth, top + 2, accent);
        context.drawTextWithShadow(client.textRenderer, "VEX CLIENT", x, row, accent);
        row += 14;

        if (VexClient.isFpsEnabled()) {
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + "FPS " + Formatting.WHITE + client.getCurrentFps(),
                    x + VexClient.getHudElementX(0), row + VexClient.getHudElementY(0), 0xFFF5EEFF);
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
                    x + VexClient.getHudElementX(1), row + VexClient.getHudElementY(1), 0xFFF5EEFF);
            row += 12;
        }

        if (VexClient.areCoordinatesEnabled()) {
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + "XYZ " + Formatting.WHITE + coordinates,
                    x + VexClient.getHudElementX(2), row + VexClient.getHudElementY(2), 0xFFF5EEFF);
            row += 12;
        }

        if (VexClient.isArmorHudEnabled()) {
            StringBuilder armor = new StringBuilder("ARMOR ");
            for (EquipmentSlot slot : List.of(
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                ItemStack stack = client.player.getEquippedStack(slot);
                if (stack.isEmpty()) {
                    armor.append("--  ");
                } else {
                    int remaining = stack.getMaxDamage() - stack.getDamage();
                    int percent = stack.getMaxDamage() == 0 ? 100
                            : Math.round(remaining * 100.0f / stack.getMaxDamage());
                    armor.append(percent).append("%  ");
                }
            }
            context.drawTextWithShadow(client.textRenderer,
                    Formatting.GRAY + armor.toString(), x + VexClient.getHudElementX(3), row + VexClient.getHudElementY(3), 0xFFF5EEFF);
            row += 12;
        }

        if (VexClient.isPotionHudEnabled()) {
            int shown = 0;
            for (StatusEffectInstance effect : client.player.getStatusEffects()) {
                if (shown >= 3) break;
                String name = effect.getEffectType().value().getName().getString();
                String amplifier = effect.getAmplifier() > 0
                        ? " " + (effect.getAmplifier() + 1) : "";
                context.drawTextWithShadow(client.textRenderer,
                        Formatting.GRAY + "EFFECT " + Formatting.WHITE + name + amplifier,
                        x + VexClient.getHudElementX(4), row + VexClient.getHudElementY(4), 0xFFF5EEFF);
                row += 12;
                shown++;
            }
        }
    }
}
