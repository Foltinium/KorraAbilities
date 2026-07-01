package ru.foltinium.korrium;

import com.projectkorra.projectkorra.ability.CoreAbility;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.plugin.java.JavaPlugin;
import ru.foltinium.korrium.command.KorriumCommand;
import ru.foltinium.korrium.config.ConfigManager;
import ru.foltinium.korrium.listener.AbilityListener;

public final class Korrium extends JavaPlugin {

    @Override
    public void onEnable() {
        ConfigManager.init();

        if (getCommand("korrium") != null) getCommand("korrium").setExecutor(new KorriumCommand());

        getServer().getPluginManager().registerEvents(new AbilityListener(), this);
        CoreAbility.registerPluginAbilities(this, "ru.foltinium.korrium.ability");
        getComponentLogger().info(MiniMessage.miniMessage().deserialize("<green><bold>Korrium</bold> enabled!</green>"));
    }
}
