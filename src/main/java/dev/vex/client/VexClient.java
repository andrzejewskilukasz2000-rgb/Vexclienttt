package dev.vex.client;

import dev.vex.client.gui.VexClickScreen;
import dev.vex.client.hud.VexHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class VexClient implements ClientModInitializer {
    public static final String MOD_ID = "vexclient";
    private static KeyBinding clickGuiKey;
    private static KeyBinding zoomKey;
    private static double targetFov = 70.0;
    private static double originalFov = 70.0;
    private static boolean zooming;
    private static boolean hudEnabled = true;
    private static boolean fpsEnabled = true;
    private static boolean pingEnabled = true;
    private static boolean coordinatesEnabled = true;

    public static boolean isHudEnabled() { return hudEnabled; }

    public static void setHudEnabled(boolean enabled) { hudEnabled = enabled; }
    public static boolean isFpsEnabled() { return fpsEnabled; }
    public static void setFpsEnabled(boolean enabled) { fpsEnabled = enabled; }
    public static boolean isPingEnabled() { return pingEnabled; }
    public static void setPingEnabled(boolean enabled) { pingEnabled = enabled; }
    public static boolean areCoordinatesEnabled() { return coordinatesEnabled; }
    public static void setCoordinatesEnabled(boolean enabled) { coordinatesEnabled = enabled; }

    @Override
    public void onInitializeClient() {
        clickGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.vexclient.click_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.create(Identifier.of(MOD_ID, "main"))
        ));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.vexclient.zoom",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_C,
                KeyBinding.Category.create(Identifier.of(MOD_ID, "main"))
        ));

        VexHud.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (clickGuiKey.wasPressed()) {
                client.setScreen(new VexClickScreen());
            }

            boolean pressed = zoomKey.isPressed();
            if (pressed && !zooming) {
                originalFov = client.options.getFov().getValue();
                zooming = true;
            } else if (!pressed && zooming) {
                zooming = false;
            }

            targetFov = zooming ? 25.0 : originalFov;
            int current = client.options.getFov().getValue();
            int next = (int) Math.round(current + (targetFov - current) * 0.35);
            if (Math.abs(targetFov - current) <= 1) {
                next = (int) targetFov;
            }
            if (next != current) {
                client.options.getFov().setValue(next);
            }
        });
    }
}
