package dev.manifest.dlc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Настройки: config/manifestdlc.json */
public class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance = new Config();
    private static boolean dirty;
    private static int revision;

    // Положение (доля свободного места на экране) и размер
    public float x = 0.01f, y = 0.015f, scale = 1.0f;

    // Стекло: оттенок, насыщенность, тон (яркость), непрозрачность
    public float hue = 0.62f, saturation = 0.25f, brightness = 0.22f, opacity = 0.58f;
    public float shadow = 0.55f, shadowSize = 0.5f, shine = 0.5f, grain = 0.35f;
    public float accentHue = 0.56f, accentSaturation = 0.45f;

    // Discord
    public boolean discordEnabled = true;
    public boolean discordShowServer = true;
    public String discordClientId = "";

    public static Config get() {
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("manifestdlc.json");
    }

    public static void load() {
        try {
            if (Files.exists(file())) {
                Config loaded = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Config.class);
                if (loaded != null) instance = loaded;
            } else {
                save();
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[ManifestDLC] Не удалось прочитать конфиг: " + e);
        }
    }

    public static void markDirty() {
        dirty = true;
        revision++;
    }

    /** Растёт при каждом изменении: по нему текстуры понимают, что пора перерисоваться. */
    public static int revision() {
        return revision;
    }

    public static void saveIfDirty() {
        if (dirty) save();
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance), StandardCharsets.UTF_8);
            dirty = false;
        } catch (IOException e) {
            System.err.println("[ManifestDLC] Не удалось сохранить конфиг: " + e);
        }
    }

    /** Сброс внешнего вида (Discord не трогаем). */
    public static void resetLook() {
        Config fresh = new Config();
        fresh.discordEnabled = instance.discordEnabled;
        fresh.discordShowServer = instance.discordShowServer;
        fresh.discordClientId = instance.discordClientId;
        instance = fresh;
        markDirty();
    }
}
