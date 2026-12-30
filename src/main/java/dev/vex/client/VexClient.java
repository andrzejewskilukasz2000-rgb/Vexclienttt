package dev.vex.client;

import dev.vex.client.gui.VexClickScreen;
import dev.vex.client.hud.VexHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class VexClient implements ClientModInitializer {
    public static final String MOD_ID = "vexclient";
    private static KeyBinding clickGuiKey;
    private static KeyBinding zoomKey;
    private static KeyBinding hudToggleKey;
    private static double targetFov = 70.0;
    private static double originalFov = 70.0;
    private static boolean zooming;
    private static boolean hudEnabled = true;
    private static boolean fpsEnabled = true;
    private static boolean pingEnabled = true;
    private static boolean coordinatesEnabled = true;
    private static boolean armorHudEnabled = true;
    private static boolean potionHudEnabled = true;
    private static boolean zoomEnabled = true;
    private static int zoomFov = 25;
    private static int animationSpeed = 2;
    private static int hudX = 9;
    private static int hudY = 5;
    private static int hudAccent = 0;
    private static final int[] HUD_ELEMENT_X = new int[5];
    private static final int[] HUD_ELEMENT_Y = new int[5];
    private static final int[] HUD_ACCENTS = {
            0xFFB58CFF, 0xFF62D6FF, 0xFFFF8FCB, 0xFF9BE7A5
    };

    private static Path settingsPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("vexclient.properties");
    }

    private static void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;

        Properties settings = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            settings.load(input);
            hudEnabled = Boolean.parseBoolean(settings.getProperty("hud.enabled", "true"));
            fpsEnabled = Boolean.parseBoolean(settings.getProperty("hud.fps", "true"));
            pingEnabled = Boolean.parseBoolean(settings.getProperty("hud.ping", "true"));
            coordinatesEnabled = Boolean.parseBoolean(settings.getProperty("hud.coordinates", "true"));
            armorHudEnabled = Boolean.parseBoolean(settings.getProperty("hud.armor", "true"));
            potionHudEnabled = Boolean.parseBoolean(settings.getProperty("hud.potions", "true"));
            zoomEnabled = Boolean.parseBoolean(settings.getProperty("zoom.enabled", "true"));
            zoomFov = Math.max(10, Math.min(60, Integer.parseInt(settings.getProperty("zoom.fov", "25"))));
            animationSpeed = Math.max(1, Math.min(4, Integer.parseInt(settings.getProperty("ui.animation_speed", "2"))));
            hudX = Math.max(0, Integer.parseInt(settings.getProperty("hud.x", "9")));
            hudY = Math.max(0, Integer.parseInt(settings.getProperty("hud.y", "5")));
            hudAccent = Math.floorMod(Integer.parseInt(settings.getProperty("hud.accent", "0")), HUD_ACCENTS.length);
            for (int i = 0; i < 5; i++) {
                HUD_ELEMENT_X[i] = Integer.parseInt(settings.getProperty("hud.element." + i + ".x", "0"));
                HUD_ELEMENT_Y[i] = Integer.parseInt(settings.getProperty("hud.element." + i + ".y", "0"));
            }
        } catch (IOException exception) {
            System.err.println("[Vex Client] Could not load settings: " + exception.getMessage());
        }
    }

    private static void saveSettings() {
        Properties settings = new Properties();
        settings.setProperty("hud.enabled", Boolean.toString(hudEnabled));
        settings.setProperty("hud.fps", Boolean.toString(fpsEnabled));
        settings.setProperty("hud.ping", Boolean.toString(pingEnabled));
        settings.setProperty("hud.coordinates", Boolean.toString(coordinatesEnabled));
        settings.setProperty("hud.armor", Boolean.toString(armorHudEnabled));
        settings.setProperty("hud.potions", Boolean.toString(potionHudEnabled));
        settings.setProperty("zoom.enabled", Boolean.toString(zoomEnabled));
        settings.setProperty("zoom.fov", Integer.toString(zoomFov));
        settings.setProperty("ui.animation_speed", Integer.toString(animationSpeed));
        settings.setProperty("hud.x", Integer.toString(hudX));
        settings.setProperty("hud.y", Integer.toString(hudY));
        settings.setProperty("hud.accent", Integer.toString(hudAccent));
        for (int i = 0; i < 5; i++) {
            settings.setProperty("hud.element." + i + ".x", Integer.toString(HUD_ELEMENT_X[i]));
            settings.setProperty("hud.element." + i + ".y", Integer.toString(HUD_ELEMENT_Y[i]));
        }

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                settings.store(output, "Vex Client settings");
            }
        } catch (IOException exception) {
            System.err.println("[Vex Client] Could not save settings: " + exception.getMessage());
        }
    }

    public static int getHudX() { return hudX; }
    public static int getHudY() { return hudY; }
    public static int getHudAccent() { return HUD_ACCENTS[hudAccent]; }
    public static int getHudAccentIndex() { return hudAccent; }
    public static int getHudElementX(int element) { return HUD_ELEMENT_X[clampHudElement(element)]; }
    public static int getHudElementY(int element) { return HUD_ELEMENT_Y[clampHudElement(element)]; }

    private static int clampHudElement(int element) {
        return Math.max(0, Math.min(4, element));
    }

    public static void moveHudElement(int element, int deltaX, int deltaY) {
        int index = clampHudElement(element);
        HUD_ELEMENT_X[index] = Math.max(-10000, Math.min(10000, HUD_ELEMENT_X[index] + deltaX));
        HUD_ELEMENT_Y[index] = Math.max(-10000, Math.min(10000, HUD_ELEMENT_Y[index] + deltaY));
        saveSettings();
    }

    public static void resetHudElement(int element) {
        int index = clampHudElement(element);
        HUD_ELEMENT_X[index] = 0;
        HUD_ELEMENT_Y[index] = 0;
        saveSettings();
    }

    public static void moveHud(int deltaX, int deltaY) {
        hudX = Math.max(0, Math.min(10000, hudX + deltaX));
        hudY = Math.max(0, Math.min(10000, hudY + deltaY));
        saveSettings();
    }

    public static void resetHudPosition() {
        hudX = 9;
        hudY = 5;
        saveSettings();
    }

    public static void cycleHudAccent() {
        hudAccent = (hudAccent + 1) % HUD_ACCENTS.length;
        saveSettings();
    }

    public static boolean isHudEnabled() { return hudEnabled; }
    public static void setHudEnabled(boolean enabled) {
        hudEnabled = enabled;
        saveSettings();
    }

    public static boolean isFpsEnabled() { return fpsEnabled; }
    public static void setFpsEnabled(boolean enabled) {
        fpsEnabled = enabled;
        saveSettings();
    }

    public static boolean isPingEnabled() { return pingEnabled; }
    public static void setPingEnabled(boolean enabled) {
        pingEnabled = enabled;
        saveSettings();
    }

    public static boolean areCoordinatesEnabled() { return coordinatesEnabled; }
    public static void setCoordinatesEnabled(boolean enabled) {
        coordinatesEnabled = enabled;
        saveSettings();
    }

    public static boolean isArmorHudEnabled() { return armorHudEnabled; }
    public static void setArmorHudEnabled(boolean enabled) {
        armorHudEnabled = enabled;
        saveSettings();
    }

    public static boolean isPotionHudEnabled() { return potionHudEnabled; }
    public static void setPotionHudEnabled(boolean enabled) {
        potionHudEnabled = enabled;
        saveSettings();
    }

    public static boolean isZoomEnabled() { return zoomEnabled; }
    public static void setZoomEnabled(boolean enabled) {
        zoomEnabled = enabled;
        if (!enabled) zooming = false;
        saveSettings();
    }

    public static int getAnimationSpeed() { return animationSpeed; }
    public static void setAnimationSpeed(int speed) {
        animationSpeed = Math.max(1, Math.min(4, speed));
        saveSettings();
    }

    public static int getZoomFov() { return zoomFov; }
    public static void setZoomFov(int fov) {
        zoomFov = Math.max(10, Math.min(60, fov));
        saveSettings();
    }

    @Override
    public void onInitializeClient() {
        loadSettings();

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
        hudToggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.vexclient.toggle_hud",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_H,
                KeyBinding.Category.create(Identifier.of(MOD_ID, "main"))
        ));

        VexHud.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (clickGuiKey.wasPressed()) {
                client.setScreen(new VexClickScreen());
            }
            while (hudToggleKey.wasPressed()) {
                setHudEnabled(!isHudEnabled());
            }

            boolean pressed = zoomEnabled && zoomKey.isPressed();
            if (pressed && !zooming) {
                originalFov = client.options.getFov().getValue();
                zooming = true;
            } else if (!pressed && zooming) {
                zooming = false;
            }

            targetFov = zooming ? zoomFov : originalFov;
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
