package dev.vex.client.mixin;

import dev.vex.client.VexClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lightweight Vex transition used by every Minecraft screen.
 * A short fade and a moving purple sweep play whenever a screen is opened.
 */
@Mixin(Screen.class)
public abstract class ScreenTransitionMixin {
    @Unique
    private long vex$transitionStartedAt;

    @Inject(method = "init", at = @At("HEAD"))
    private void vex$startScreenTransition(CallbackInfo ci) {
        vex$transitionStartedAt = System.nanoTime();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void vex$renderScreenTransition(DrawContext context, int mouseX, int mouseY,
                                             float delta, CallbackInfo ci) {
        if (vex$transitionStartedAt == 0L) return;

        Screen screen = (Screen) (Object) this;
        long elapsedNanos = Math.max(0L, System.nanoTime() - vex$transitionStartedAt);
        float duration = 700_000_000.0F - (VexClient.getAnimationSpeed() - 1) * 145_000_000.0F;
        float progress = Math.min(1.0F, elapsedNanos / duration);
        if (progress >= 1.0F) return;

        int alpha = Math.max(0, Math.min(72, Math.round((1.0F - progress) * 72.0F)));
        if (alpha > 0) {
            context.fill(0, 0, screen.width, screen.height, alpha << 24);
        }

        // Progress rail and a moving highlight create the OneClient-like entrance cue.
        int railWidth = Math.round(screen.width * progress);
        context.fill(0, 0, railWidth, 2, 0xFF7048A8);

        int sweepX = Math.round((screen.width + 150) * progress) - 150;
        context.fill(sweepX, 0, sweepX + 150, 3, 0xFFB995FF);
        context.fill(0, 3, screen.width, 4, 0x553D285A);
    }
}
