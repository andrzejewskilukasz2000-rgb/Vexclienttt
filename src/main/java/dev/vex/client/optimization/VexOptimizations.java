package dev.vex.client.optimization;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.particle.ParticlesMode;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Applies reversible, client-side performance profiles using Minecraft's own options.
 */
public final class VexOptimizations {
    private static final String PROFILE_KEY = "activeProfile";

    private VexOptimizations() {
    }

    private static Path backupPath() {
        return FabricLoader.getInstance().getConfigDir()
                .resolve("vexclient-optimization-backup.properties");
    }

    public static String getActiveProfile() {
        Path path = backupPath();
        if (!Files.isRegularFile(path)) {
            return "CUSTOM";
        }

        Properties properties = load(path);
        return properties.getProperty(PROFILE_KEY, "CUSTOM");
    }

    public static String applyBalanced() {
        return applyProfile("BALANCED", 10, 6, 0.80, ParticlesMode.DECREASED,
                CloudRenderMode.FAST, 2);
    }

    public static String applyFpsBoost() {
        return applyProfile("FPS BOOST", 8, 4, 0.60, ParticlesMode.MINIMAL,
                CloudRenderMode.OFF, 0);
    }

    private static String applyProfile(String profile, int viewDistance, int simulationDistance,
                                        double entityDistance, ParticlesMode particles,
                                        CloudRenderMode clouds, int biomeBlend) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return "Minecraft is not ready yet.";
        }

        GameOptions options = client.options;
        Path path = backupPath();

        try {
            Properties backup;
            if (Files.isRegularFile(path)) {
                backup = load(path);
                if (!hasOriginalValues(backup)) {
                    return "Saved optimization backup is incomplete. Restore it manually in Minecraft settings.";
                }
            } else {
                backup = captureOriginalOptions(options);
            }

            backup.setProperty(PROFILE_KEY, profile);
            save(path, backup);

            options.getViewDistance().setValue(viewDistance);
            options.getSimulationDistance().setValue(simulationDistance);
            options.getEntityDistanceScaling().setValue(entityDistance);
            options.getParticles().setValue(particles);
            options.getCloudRenderMode().setValue(clouds);
            options.getBiomeBlendRadius().setValue(biomeBlend);
            options.getEntityShadows().setValue(false);
            options.write();

            return profile + " applied. Your original settings are saved and can be restored.";
        } catch (Exception exception) {
            return "Could not apply optimization profile: " + exception.getMessage();
        }
    }

    public static String restoreOriginal() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return "Minecraft is not ready yet.";
        }

        Path path = backupPath();
        if (!Files.isRegularFile(path)) {
            return "No Vex optimization backup found. Nothing to restore.";
        }

        try {
            Properties backup = load(path);
            if (!hasOriginalValues(backup)) {
                return "Saved optimization backup is incomplete. Your settings were not changed.";
            }

            GameOptions options = client.options;
            options.getViewDistance().setValue(Integer.parseInt(backup.getProperty("viewDistance")));
            options.getSimulationDistance().setValue(Integer.parseInt(backup.getProperty("simulationDistance")));
            options.getEntityDistanceScaling().setValue(Double.parseDouble(backup.getProperty("entityDistance")));
            options.getParticles().setValue(ParticlesMode.valueOf(backup.getProperty("particles")));
            options.getCloudRenderMode().setValue(CloudRenderMode.valueOf(backup.getProperty("clouds")));
            options.getBiomeBlendRadius().setValue(Integer.parseInt(backup.getProperty("biomeBlend")));
            options.getEntityShadows().setValue(Boolean.parseBoolean(backup.getProperty("entityShadows")));
            options.write();

            Files.deleteIfExists(path);
            return "Original Minecraft graphics settings restored.";
        } catch (Exception exception) {
            return "Could not restore the saved settings: " + exception.getMessage();
        }
    }

    private static Properties captureOriginalOptions(GameOptions options) {
        Properties backup = new Properties();
        backup.setProperty("viewDistance", options.getViewDistance().getValue().toString());
        backup.setProperty("simulationDistance", options.getSimulationDistance().getValue().toString());
        backup.setProperty("entityDistance", options.getEntityDistanceScaling().getValue().toString());
        backup.setProperty("particles", options.getParticles().getValue().name());
        backup.setProperty("clouds", options.getCloudRenderMode().getValue().name());
        backup.setProperty("biomeBlend", options.getBiomeBlendRadius().getValue().toString());
        backup.setProperty("entityShadows", options.getEntityShadows().getValue().toString());
        return backup;
    }

    private static boolean hasOriginalValues(Properties properties) {
        String[] keys = {
                "viewDistance", "simulationDistance", "entityDistance",
                "particles", "clouds", "biomeBlend", "entityShadows"
        };
        for (String key : keys) {
            if (properties.getProperty(key) == null) {
                return false;
            }
        }
        return true;
    }

    private static Properties load(Path path) {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read the Vex optimization backup.", exception);
        }
        return properties;
    }

    private static void save(Path path, Properties properties) throws IOException {
        Files.createDirectories(path.getParent());
        try (OutputStream output = Files.newOutputStream(path)) {
            properties.store(output, "Vex Client original Minecraft graphics settings");
        }
    }
}
