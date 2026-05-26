package ru.foltinium.korraabilities.listeners;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.CoreAbility;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import ru.foltinium.korraabilities.abilities.TestAbility;

public class AbilityListener implements Listener {
    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) {
            return;
        }

        Player player = event.getPlayer();
        BendingPlayer bPlayer = new BendingPlayer(player);

        if (bPlayer == null) return;

        if (bPlayer.getBoundAbilityName().equalsIgnoreCase("TestAbility"))
            if (!CoreAbility.hasAbility(player, TestAbility.class)) new TestAbility(player);
    }
}
