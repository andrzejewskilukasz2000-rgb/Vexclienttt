package dev.vex.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void vex$drawBrand(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer,
                "VEX CLIENT", 12, 12, 0xFF38BDF8);
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer,
                "CUSTOM  /  1.21.11", 12, 23, 0xFFB8C2D1);
    }
}
