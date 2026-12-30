package dev.vex.client.mixin;

import dev.vex.client.gui.VexClickScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Shadow
    protected abstract <T extends Element & Drawable & Selectable> T addDrawableChild(T drawableElement);

    @Inject(method = "init", at = @At("TAIL"))
    private void vex$addMenuButton(CallbackInfo ci) {
        Screen screen = (Screen) (Object) this;
        int buttonWidth = Math.min(150, Math.max(112, screen.width / 4));
        addDrawableChild(ButtonWidget.builder(
                Text.literal("OPEN VEX MENU"),
                button -> MinecraftClient.getInstance().setScreen(new VexClickScreen())
        ).dimensions(14, 58, buttonWidth, 24).build());
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void vex$drawBrand(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        int w = client.getWindow().getScaledWidth();
        int h = client.getWindow().getScaledHeight();

        context.fill(10, 10, 190, 52, 0xE5100B1B);
        context.fill(10, 10, 190, 12, 0xFFB58CFF);
        context.fill(10, 12, 12, 52, 0xFF8B5CF6);
        context.drawTextWithShadow(client.textRenderer, "VEX", 22, 18, 0xFFFFFFFF);
        context.drawTextWithShadow(client.textRenderer, "CLIENT", 51, 18, 0xFFB58CFF);
        context.drawTextWithShadow(client.textRenderer, "PURPLE EDITION  •  1.21.11", 22, 35, 0xFFCABCE4);

        int chipWidth = 128;
        int chipLeft = Math.max(202, w - chipWidth - 12);
        context.fill(chipLeft, 12, chipLeft + chipWidth, 36, 0xD9161024);
        context.fill(chipLeft, 12, chipLeft + 2, 36, 0xFF9B6BDF);
        context.drawTextWithShadow(client.textRenderer, "FABRIC  /  READY",
                chipLeft + 10, 20, 0xFFE7DDF8);

        int footerTop = Math.max(40, h - 28);
        context.fill(12, footerTop, 160, footerTop + 18, 0xB8100B1B);
        context.drawTextWithShadow(client.textRenderer, "VEX CLIENT  •  CUSTOM UI",
                19, footerTop + 5, 0xFFCABCE4);
    }
}
