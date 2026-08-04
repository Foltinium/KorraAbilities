package ru.foltinium.korrium;

import com.projectkorra.projectkorra.ability.CoreAbility;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.plugin.java.JavaPlugin;
import ru.foltinium.korrium.command.KorriumCommand;
import ru.foltinium.korrium.config.ConfigManager;
import ru.foltinium.korrium.listener.AbilityListener;

import java.util.Objects;

public final class Korrium extends JavaPlugin {
    public static Korrium plugin;
    public static String dev;
    public static String version;

    @Override
    public void onEnable() {
        plugin = this;
        dev = getPluginMeta().getAuthors().getFirst();
        version = getPluginMeta().getVersion();

        ConfigManager.init();

        if (getCommand("korrium") != null) Objects.requireNonNull(getCommand("korrium")).setExecutor(new KorriumCommand());

        getServer().getPluginManager().registerEvents(new AbilityListener(), this);
        CoreAbility.registerPluginAbilities(this, "ru.foltinium.korrium.ability");
        getComponentLogger().info(MiniMessage.miniMessage().deserialize("<green>Korrium enabled!</green>"));
    }
}
