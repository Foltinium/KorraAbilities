package ru.foltinium.korrium;

import com.projectkorra.projectkorra.ability.CoreAbility;
import org.bukkit.plugin.java.JavaPlugin;
import ru.foltinium.korrium.ability.firebending.FireTriad;
import ru.foltinium.korrium.listener.AbilityListener;

public final class Korrium extends JavaPlugin {

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        FireTriad.initConfig(this.getConfig());
        getServer().getPluginManager().registerEvents(new AbilityListener(), this);
        CoreAbility.registerPluginAbilities(this, "ru.foltinium.korrium.ability");
        getLogger().info("Korrium enabled!");
    }
}
