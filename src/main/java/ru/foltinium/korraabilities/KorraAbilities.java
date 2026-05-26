package ru.foltinium.korraabilities;

import com.projectkorra.projectkorra.ability.CoreAbility;
import org.bukkit.plugin.java.JavaPlugin;
import ru.foltinium.korraabilities.listeners.AbilityListener;

public final class KorraAbilities extends JavaPlugin {

    @Override
    public void onEnable() {
        CoreAbility.registerPluginAbilities(
                this,
                "ru.foltinium.korraabilities.abilities"
        );

        getServer().getPluginManager().registerEvents(
                new AbilityListener(),
                this
        );

        getLogger().info("Enabled!");
    }

    @Override
    public void onDisable() {

    }
}
