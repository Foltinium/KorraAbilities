package ru.foltinium.korrium.config;

import org.bukkit.configuration.file.FileConfiguration;
import ru.foltinium.korrium.ability.airbending.AirCut;
import ru.foltinium.korrium.ability.airbending.AirDisc;
import ru.foltinium.korrium.ability.airbending.AirFist;
import ru.foltinium.korrium.ability.airbending.UpStream;
import ru.foltinium.korrium.ability.earthbending.EarthSpike;
import ru.foltinium.korrium.ability.firebending.FireTriad;

public class ConfigManager {
    private static Config configFile;

    private ConfigManager() {
    }

    public static void init() {
        configFile = new Config("config.yml");
    }

    public static void reload() {
        configFile.reload();
    }

    public static FileConfiguration getConfig() {
        if (configFile == null) throw new IllegalStateException("ConfigManager not initialized — call init() first");

        return configFile.get();
    }
}
