package dev.vex.client;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Optional integration with Natural Motion Blur.
 * Reflection keeps Vex independent from the optional mod at compile time.
 */
public final class VexMotionBlurBridge {
    private static final String CONFIG_MANAGER = "net.natural.motionblur.config.ConfigManager";
    private static final float[] LEVEL_STRENGTHS = {0.50F, 1.00F, 1.50F, 2.00F};

    private VexMotionBlurBridge() {}

    public static boolean isAvailable() {
        return FabricLoader.getInstance().isModLoaded("naturalmotionblur");
    }

    private static Object config() throws ReflectiveOperationException {
        Class<?> manager = Class.forName(CONFIG_MANAGER);
        return manager.getMethod("getConfig").invoke(null);
    }

    private static void save() throws ReflectiveOperationException {
        Class.forName(CONFIG_MANAGER).getMethod("saveConfig").invoke(null);
    }

    public static boolean isEnabled() {
        if (!isAvailable()) return false;
        try {
            return config().getClass().getField("enabled").getBoolean(config());
        } catch (ReflectiveOperationException exception) {
            return false;
        }
    }

    public static boolean setEnabled(boolean enabled) {
        if (!isAvailable()) return false;
        try {
            Object config = config();
            config.getClass().getField("enabled").setBoolean(config, enabled);
            save();
            return true;
        } catch (ReflectiveOperationException exception) {
            System.err.println("[Vex Client] Motion Blur integration failed: " + exception.getMessage());
            return false;
        }
    }

    public static int getLevel() {
        if (!isAvailable()) return 2;
        try {
            Object config = config();
            float strength = config.getClass().getField("motionBlurStrength").getFloat(config);
            int best = 0;
            float distance = Float.MAX_VALUE;
            for (int i = 0; i < LEVEL_STRENGTHS.length; i++) {
                float candidate = Math.abs(strength - LEVEL_STRENGTHS[i]);
                if (candidate < distance) {
                    distance = candidate;
                    best = i;
                }
            }
            return best + 1;
        } catch (ReflectiveOperationException exception) {
            return 2;
        }
    }

    public static boolean setLevel(int level) {
        if (!isAvailable() || level < 1 || level > 4) return false;
        try {
            Object config = config();
            Field strength = config.getClass().getField("motionBlurStrength");
            strength.setFloat(config, LEVEL_STRENGTHS[level - 1]);
            save();
            return true;
        } catch (ReflectiveOperationException exception) {
            System.err.println("[Vex Client] Motion Blur strength could not be changed: " + exception.getMessage());
            return false;
        }
    }
}
