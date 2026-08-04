package ru.foltinium.korrium.listener;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.CoreAbility;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import ru.foltinium.korrium.ability.airbending.AirCut;
import ru.foltinium.korrium.ability.airbending.AirDisc;
import ru.foltinium.korrium.ability.airbending.AirFist;
import ru.foltinium.korrium.ability.airbending.UpStream;
import ru.foltinium.korrium.ability.earthbending.EarthSpike;
import ru.foltinium.korrium.ability.firebending.FireTriad;
import ru.foltinium.korrium.ability.waterbending.WaterBall;

public class AbilityListener implements Listener {
    @EventHandler
    public void onPlayerSneak(PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) return;

        Player player = event.getPlayer();

        if (CoreAbility.hasAbility(player, AirFist.class)) {
            AirFist.swapHands(player);
            return;
        }

        BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);

        String boundAbility = bPlayer.getBoundAbilityName();

        if (boundAbility == null || boundAbility.isEmpty()) return;

        if (boundAbility.equalsIgnoreCase("FireTriad"))
            if (!CoreAbility.hasAbility(player, FireTriad.class)) new FireTriad(player);
        if (boundAbility.equalsIgnoreCase("UpStream"))
            if (!CoreAbility.hasAbility(player, UpStream.class)) new UpStream(player);
        if (boundAbility.equalsIgnoreCase("EarthSpike"))
            if (!CoreAbility.hasAbility(player, EarthSpike.class)) new EarthSpike(player);
        if (boundAbility.equalsIgnoreCase("WaterBall")) {
            WaterBall ball = CoreAbility.getAbility(player, WaterBall.class);
            if (ball != null && ball.getPhase() == WaterBall.Phase.SELECTED) ball.startPulling();
        }
    }

    @EventHandler
    public void onPlayerSwing(PlayerAnimationEvent event) {
        Player player = event.getPlayer();
        BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);

        if (bPlayer == null) return;

        String boundAbility = bPlayer.getBoundAbilityName();

        if (boundAbility == null || boundAbility.isEmpty()) return;

        if (boundAbility.equalsIgnoreCase("AirCut")) new AirCut(player);
        if (boundAbility.equalsIgnoreCase("AirDisc")) new AirDisc(player);
        if (boundAbility.equalsIgnoreCase("EarthSpike")) EarthSpike.launch(player);
        if (boundAbility.equalsIgnoreCase("AirFist")) new AirFist(player);
        if (boundAbility.equalsIgnoreCase("WaterBall")) new WaterBall(player);
    }

    @EventHandler
    public void onPlayerHit(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!(event.getDamager() instanceof Player player)) return;
        if (!(event.getEntity() instanceof LivingEntity target)) return;

        AirFist airFist = CoreAbility.getAbility(player, AirFist.class);

        if (airFist == null) return;

        event.setCancelled(true);
        airFist.punch(target);
    }
}
