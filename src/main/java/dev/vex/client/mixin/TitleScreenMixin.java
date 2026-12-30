package dev.vex.client.mixin;

import dev.vex.client.gui.VexClickScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Inject(method = "init", at = @At("TAIL"))
    private void vex$addMenuButton(CallbackInfo ci) {
        Screen screen = (Screen) (Object) this;
        screen.addDrawableChild(ButtonWidget.builder(
                Text.literal("VEX CLIENT  >"),
                button -> MinecraftClient.getInstance().setScreen(new VexClickScreen())
        ).dimensions(12, 54, 112, 22).build());
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void vex$drawBrand(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();

        context.fill(12, 12, 166, 48, 0xD9140D20);
        context.fill(12, 12, 166, 14, 0xFFB58CFF);
        context.fill(12, 14, 14, 48, 0xFF8B5CF6);
        context.drawTextWithShadow(client.textRenderer, "VEX CLIENT", 24, 21, 0xFFF4EDFF);
        context.drawTextWithShadow(client.textRenderer, "CUSTOM  /  1.21.11", 24, 34, 0xFFC9B9E8);

        int panelLeft = Math.max(12, screenWidth - 154);
        int panelTop = Math.max(54, screenHeight - 34);
        context.fill(panelLeft, panelTop, screenWidth - 12, panelTop + 22, 0xC9140D20);
        context.fill(panelLeft, panelTop, panelLeft + 2, panelTop + 22, 0xFF8B5CF6);
        context.drawTextWithShadow(client.textRenderer, "VEX  •  FABRIC CLIENT",
                panelLeft + 10, panelTop + 7, 0xFFDCCBFF);
    }
}
