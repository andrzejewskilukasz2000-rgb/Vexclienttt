package dev.vex.client.mixin;

import dev.vex.client.VexClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds Vex client chrome to the vanilla world and multiplayer selection screens.
 * Vanilla widgets remain intact and clickable.
 */
@Mixin(Screen.class)
public abstract class ClientMenuMixin {
    @Unique
    private long vex$menuChromeStartedAt;

    @Inject(method = "init", at = @At("HEAD"))
    private void vex$startMenuChrome(CallbackInfo ci) {
        vex$menuChromeStartedAt = System.nanoTime();
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void vex$drawControlCards(DrawContext context, int mouseX, int mouseY,
                                      float delta, CallbackInfo ci) {
        Screen screen = (Screen) (Object) this;
        String screenName = screen.getClass().getSimpleName();
        if (!screenName.equals("MultiplayerScreen") && !screenName.equals("SelectWorldScreen")) return;

        int contentStart = Math.min(150, screen.width / 5);
        long elapsed = Math.max(0L, System.nanoTime() - vex$menuChromeStartedAt);
        float cardDuration = 520_000_000.0F - (VexClient.getAnimationSpeed() - 1) * 105_000_000.0F;
        float progress = Math.min(1.0F, elapsed / cardDuration);
        float eased = 1.0F - (float) Math.pow(1.0F - progress, 3.0F);
        int alpha = Math.round(24.0F * eased);

        // Paint soft Vex cards before Minecraft draws the real controls on top.
        // This keeps every original button and list interaction intact.
        for (var child : screen.children()) {
            if (child instanceof ClickableWidget widget) {
                int x = widget.getX();
                int y = widget.getY();
                int w = widget.getWidth();
                int h = widget.getHeight();
                boolean contentControl = x >= contentStart && y >= 36
                        && y + h <= screen.height - 24 && w > 35 && h > 10;
                if (!contentControl) continue;

                int left = Math.max(contentStart, x - 5);
                int top = Math.max(36, y - 3);
                int right = Math.min(screen.width - 8, x + w + 5);
                int bottom = Math.min(screen.height - 24, y + h + 3);
                context.fill(left, top, right, bottom, (alpha << 24) | 0x171020);
                context.fill(left, top, left + 2, bottom, (Math.min(70, alpha + 24) << 24) | 0xA77BFF);
            }
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void vex$renderClientFrame(DrawContext context, int mouseX, int mouseY,
                                       float delta, CallbackInfo ci) {
        Screen screen = (Screen) (Object) this;
        String screenName = screen.getClass().getSimpleName();
        boolean multiplayer = screenName.equals("MultiplayerScreen");
        boolean worlds = screenName.equals("SelectWorldScreen");
        if (!multiplayer && !worlds) return;

        MinecraftClient client = MinecraftClient.getInstance();
        int width = screen.width;
        int height = screen.height;
        long now = System.nanoTime();
        float wave = (float) ((Math.sin(now / 650_000_000.0) + 1.0) * 0.5);
        float enter = Math.min(1.0F, Math.max(0.0F,
                (now - vex$menuChromeStartedAt) / (820_000_000.0F - (VexClient.getAnimationSpeed() - 1) * 175_000_000.0F)));
        float eased = 1.0F - (float)Math.pow(1.0F - enter, 3.0);
        int accent = 0xFF000000 | (0x8B + (int)(wave * 45) << 16)
                | (0x5C + (int)(wave * 35) << 8) | 0xF6;

        // Slim top navigation bar and animated accent.
        context.fill(0, 0, width, 34, 0xE90B0912);
        context.fill(0, 33, width, 35, 0xFF251638);
        int lineWidth = 90 + (int)(wave * Math.max(0, width - 110));
        context.fill(0, 33, Math.min(width, lineWidth), 35, accent);
        context.drawTextWithShadow(client.textRenderer, "VEX", 14, 8, 0xFFFFFFFF);
        context.drawTextWithShadow(client.textRenderer, "CLIENT", 43, 8, 0xFFBFA2FF);
        context.drawTextWithShadow(client.textRenderer,
                multiplayer ? "SERVER BROWSER" : "WORLD LIBRARY",
                112, 8, 0xFFE7DDF8);
        // Active-section marker: a short animated purple underline.
        int markerWidth = multiplayer ? 82 : 78;
        int markerX = multiplayer ? 112 : 112;
        int markerProgress = Math.round(markerWidth * eased);
        context.fill(markerX, 29, markerX + markerProgress, 31, accent);
        context.drawTextWithShadow(client.textRenderer, "1.21.11  /  FABRIC",
                Math.max(12, width - 112), 12, 0xFFB9A8D0);
        if (width > 420) {
            context.fill(width - 91, 8, width - 12, 26, 0xA51D1429);
            context.fill(width - 91, 8, width - 89, 26, accent);
            context.drawTextWithShadow(client.textRenderer, "VEX ACTIVE",
                    width - 82, 13, 0xFFE8DFFF);
        }

        // Ambient particles live only in the empty lower part of the Vex sidebar.
        // Rendering them here keeps them visible above Minecraft's background while
        // avoiding server rows, world rows and native button hit areas.
        int particleRailWidth = Math.min(132, Math.max(0, width / 5));
        long particleClock = now / 1_000_000L;
        for (int i = 0; i < 18 && particleRailWidth > 18; i++) {
            double seed = i * 2.399963229728653;
            double drift = particleClock * (0.00010 + (i % 4) * 0.000025);
            int px = 8 + Math.floorMod((int) (Math.sin(seed) * 1000
                    + Math.cos(drift + seed) * particleRailWidth * 0.20),
                    Math.max(1, particleRailWidth - 16));
            int py = 174 + Math.floorMod((int) (Math.cos(seed * 1.7) * 1000
                    + Math.sin(drift * 0.8 + seed) * Math.max(1, height - 220)),
                    Math.max(1, height - 190));
            int particleAlpha = 20 + (int) ((Math.sin(drift * 2.0 + seed) + 1.0) * 18);
            int particleSize = i % 6 == 0 ? 2 : 1;
            context.fill(px, py, px + particleSize, py + particleSize,
                    (particleAlpha << 24) | 0xB58CFF);
        }

        // A compact branded rail, kept clear of the vanilla interactive area.
        int railWidth = Math.min(132, Math.max(0, width / 5));
        int railX = -railWidth + Math.round(railWidth * eased);
        if (railWidth > 0 && enter > 0.02F) {
            context.fill(railX, 35, railX + railWidth, height - 22, 0x65100B1B);
            context.fill(railX, 35, railX + 2, height - 22, 0xFF8B5CF6);
            context.drawTextWithShadow(client.textRenderer, "VEX MENU", railX + 12, 52, 0xFFCABCE4);
            context.fill(railX + 12, 69, railX + Math.max(13, railWidth - 12), 70, 0x805B4778);
            context.drawTextWithShadow(client.textRenderer,
                    multiplayer ? "PLAY ONLINE" : "YOUR WORLDS",
                    railX + 12, 82, 0xFFFFFFFF);
            context.drawTextWithShadow(client.textRenderer, "PURPLE EDITION",
                    railX + 12, 98, 0xFFAA91D8);

            // Compact section card reacts to the pointer while leaving vanilla controls untouched.
            int cardTop = 126;
            int cardLeft = railX + 10;
            int cardRight = railX + railWidth - 12;
            boolean cardHovered = mouseX >= cardLeft && mouseX < cardRight
                    && mouseY >= cardTop && mouseY < cardTop + 43;
            int cardFill = cardHovered ? 0xB044315F : 0x80302442;
            context.fill(cardLeft, cardTop, cardRight, cardTop + 43, cardFill);
            context.fill(cardLeft, cardTop, cardLeft + 2, cardTop + 43,
                    cardHovered ? 0xFFE0C8FF : accent);
            if (cardHovered) {
                context.fill(cardLeft, cardTop, cardRight, cardTop + 1, 0xDDB995FF);
                context.fill(cardLeft, cardTop + 42, cardRight, cardTop + 43, 0xDDB995FF);
                context.fill(cardRight - 1, cardTop, cardRight, cardTop + 43, 0xDDB995FF);
            }
            context.drawTextWithShadow(client.textRenderer,
                    multiplayer ? "ONLINE MODE" : "LOCAL MODE",
                    railX + 18, cardTop + 8, cardHovered ? 0xFFFFFFFF : 0xFFF4EDFF);
            context.drawTextWithShadow(client.textRenderer,
                    multiplayer ? "Find your server" : "Pick a world",
                    railX + 18, cardTop + 23, cardHovered ? 0xFFE4D3FF : 0xFFB9A8D0);
            int pulseWidth = (cardHovered ? 30 : 12) + (int)(wave * 24);
            context.fill(railX + 18, cardTop + 36,
                    Math.min(cardRight - 5, railX + 18 + pulseWidth), cardTop + 38,
                    cardHovered ? 0xFFE0C8FF : accent);
        }

        // Give real vanilla buttons a Vex hover frame without changing their hitboxes.
        for (var child : screen.children()) {
            if (child instanceof ClickableWidget widget) {
                int bx = widget.getX();
                int by = widget.getY();
                int bw = widget.getWidth();
                int bh = widget.getHeight();
                boolean inContentArea = bx >= Math.min(150, width / 5)
                        && by >= 36 && by + bh <= height - 24;
                boolean hovered = mouseX >= bx && mouseX < bx + bw
                        && mouseY >= by && mouseY < by + bh;
                if (inContentArea) {
                    // Small corner brackets frame each native control without covering its text.
                    int frameAlpha = hovered ? 0xD8 : 0x72;
                    int frameColor = (frameAlpha << 24) | (accent & 0x00FFFFFF);
                    int arm = Math.min(12, Math.max(5, bw / 8));
                    int thickness = hovered ? 2 : 1;
                    context.fill(bx - 2, by - 2, bx - 2 + arm, by - 2 + thickness, frameColor);
                    context.fill(bx - 2, by - 2, bx - 2 + thickness, by - 2 + arm, frameColor);
                    context.fill(bx + bw + 2 - arm, by - 2, bx + bw + 2, by - 2 + thickness, frameColor);
                    context.fill(bx + bw + 2 - thickness, by - 2, bx + bw + 2, by - 2 + arm, frameColor);
                    context.fill(bx - 2, by + bh + 1 - thickness, bx - 2 + arm, by + bh + 1, frameColor);
                    context.fill(bx - 2, by + bh + 1 - arm, bx - 2 + thickness, by + bh + 1, frameColor);
                    context.fill(bx + bw + 2 - arm, by + bh + 1 - thickness, bx + bw + 2, by + bh + 1, frameColor);
                    context.fill(bx + bw + 2 - thickness, by + bh + 1 - arm, bx + bw + 2, by + bh + 1, frameColor);
                    if (hovered) {
                        int glow = 0xAA000000 | (accent & 0x00FFFFFF);
                        context.fill(bx - 1, by - 1, bx + bw + 1, by, glow);
                        context.fill(bx - 1, by + bh, bx + bw + 1, by + bh + 1, glow);
                        context.fill(bx - 1, by, bx, by + bh, glow);
                        context.fill(bx + bw, by, bx + bw + 1, by + bh, glow);
                    }
                }
            }
        }

        // Footer status strip.
        context.fill(0, height - 22, width, height, 0xD90B0912);
        context.fill(0, height - 22, width, height - 21, 0xFF39234F);
        context.drawTextWithShadow(client.textRenderer,
                multiplayer ? "VEX NETWORK HUB  •  CHOOSE A SERVER"
                            : "VEX WORLD SELECTOR  •  YOUR ADVENTURE STARTS HERE",
                12, height - 14, 0xFFCABCE4);
        context.drawTextWithShadow(client.textRenderer, "UI MOTION",
                Math.max(12, width - 66), height - 14, accent);
    }
}
