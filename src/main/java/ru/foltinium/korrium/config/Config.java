package ru.foltinium.korrium.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.foltinium.korrium.Korrium;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class Config {
    private final Korrium plugin;
    private final File file;
    private FileConfiguration config;

    public Config(String fileName) {
        this.plugin = Korrium.getPlugin(Korrium.class);
        this.file = new File(plugin.getDataFolder(), fileName);
        reload();
    }

    private void create() {
        if (file.exists()) return;

        try {
            if (plugin.getResource(file.getName()) != null) {
                plugin.saveResource(file.getName(), false);
            } else {
                File parent = file.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                file.createNewFile();
            }

            plugin.getLogger().info("Generating new " + file.getName());
        } catch (Exception ex) {
            plugin.getLogger().severe("Failed to generate " + file.getName() + "!");
            ex.printStackTrace();
        }
    }

    public void reload() {
        create();

        try {
            config = YamlConfiguration.loadConfiguration(file);
            InputStream defaultStream = plugin.getResource(file.getName());

            if (defaultStream == null) return;

            YamlConfiguration defaultConfig = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(defaultStream, StandardCharsets.UTF_8));

            boolean modified = false;
            for (String key : defaultConfig.getKeys(true)) {
                if (!defaultConfig.isConfigurationSection(key) && !config.isSet(key)) {
                    config.set(key, defaultConfig.get(key));
                    modified = true;
                }
            }

            if (modified) {
                save();
                plugin.getLogger().info("Added new default keys to " + file.getName());
            }
        } catch (Exception ex) {
            plugin.getLogger().severe("Failed to load " + file.getName() + "!");
            ex.printStackTrace();
        }
    }

    public void save() {
        try {
            config.save(file);
        } catch (Exception ex) {
            plugin.getLogger().severe("Failed to save " + file.getName() + "!");
            ex.printStackTrace();
        }
    }

    public FileConfiguration get() {
        return config;
    }
}
