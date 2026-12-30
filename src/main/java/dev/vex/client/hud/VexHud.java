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
    private static final long MODULE_ENTERED_AT = System.currentTimeMillis();
    private VexHud() {}

    public static void register() {
        HudRenderCallback.EVENT.register(VexHud::render);
    }

    private static void drawModule(DrawContext context, MinecraftClient client, String label, int x, int y, int textColor) {
        int width = Math.min(client.getWindow().getScaledWidth() - 10,
                client.textRenderer.getWidth(label) + 16);
        int safeX = Math.max(5, Math.min(x, client.getWindow().getScaledWidth() - width - 5));
        int safeY = Math.max(5, Math.min(y, client.getWindow().getScaledHeight() - 18));

        // Short ease-out entrance: cards glide in and fade without affecting game input.
        long elapsed = Math.max(0L, System.currentTimeMillis() - MODULE_ENTERED_AT);
        float progress = Math.min(1.0F, elapsed / 280.0F);
        float eased = 1.0F - (1.0F - progress) * (1.0F - progress);
        int slide = Math.round((1.0F - eased) * 9.0F);
        int alpha = Math.round(eased * 255.0F);
        int background = (Math.round(0xB8 * eased) << 24) | 0x000D0917;
        int accent = (alpha << 24) | (VexClient.getHudAccent() & 0x00FFFFFF);
        int foreground = (alpha << 24) | (textColor & 0x00FFFFFF);

        context.fill(safeX - 1 + slide, safeY - 2, safeX + width + slide, safeY + 13, background);
        context.fill(safeX - 1 + slide, safeY - 2, safeX + 1 + slide, safeY + 13, accent);
        context.drawTextWithShadow(client.textRenderer, label, safeX + 5 + slide, safeY, foreground);
    }

    private static void render(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden || !VexClient.isHudEnabled()) {
            return;
        }

        int x = VexClient.getHudX();
        int top = VexClient.getHudY();
        int row = top + 5;
        int accent = VexClient.getHudAccent();
        x = Math.max(5, Math.min(x, client.getWindow().getScaledWidth() - 70));
        top = Math.max(5, Math.min(top, client.getWindow().getScaledHeight() - 22));
        drawModule(context, client, "VEX CLIENT", x, top, accent);
        row = top + 22;
        String coordinates = String.format("%.1f %.1f %.1f",
                client.player.getX(), client.player.getY(), client.player.getZ());

        if (VexClient.isFpsEnabled()) {
            drawModule(context, client, "FPS " + client.getCurrentFps(),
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
            drawModule(context, client, "PING " + pingLabel,
                    x + VexClient.getHudElementX(1), row + VexClient.getHudElementY(1), 0xFFF5EEFF);
            row += 12;
        }

        if (VexClient.areCoordinatesEnabled()) {
            drawModule(context, client, "XYZ " + coordinates,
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
            drawModule(context, client, armor.toString(),
                    x + VexClient.getHudElementX(3), row + VexClient.getHudElementY(3), 0xFFF5EEFF);
            row += 12;
        }

        if (VexClient.isPotionHudEnabled()) {
            int shown = 0;
            for (StatusEffectInstance effect : client.player.getStatusEffects()) {
                if (shown >= 3) break;
                String name = effect.getEffectType().value().getName().getString();
                String amplifier = effect.getAmplifier() > 0
                        ? " " + (effect.getAmplifier() + 1) : "";
                drawModule(context, client, name + amplifier,
                        x + VexClient.getHudElementX(4), row + VexClient.getHudElementY(4) + shown * 15, 0xFFF5EEFF);
                row += 12;
                shown++;
            }
        }
    }
}
