package ru.foltinium.korraabilities.abilities;

import com.projectkorra.projectkorra.ability.FireAbility;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public class FireTriad extends FireAbility {
    private Location location;
    private Vector direction;
    private double speed = 1.2;
    private double damage = 3.0;
    private double range = 25.0;

    private long startTime;
    private long maxDuration = 2500L;

    public FireTriad(Player player) {
        super(player);

        if (this.bPlayer.canBend(this)) {
            this.location = player.getEyeLocation();
            this.direction = player.getLocation().getDirection().normalize().multiply(speed);

            this.startTime = System.currentTimeMillis();

            player.getWorld().playSound(location, Sound.ENTITY_GHAST_SHOOT, 1.0f, 1.2f);

            this.start();
            this.bPlayer.addCooldown(this);
        }
    }

    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead()) {
            remove();
            return;
        }

        if (System.currentTimeMillis() > this.startTime + this.maxDuration) {
            remove();
            return;
        }

        location.add(direction);

        if (location.distanceSquared(player.getEyeLocation()) > range * range) {
            remove();
            return;
        }

        location.getWorld().spawnParticle(Particle.FLAME, location, 3, .1, .1, .1, .01);
        location.getWorld().spawnParticle(Particle.SMOKE, location, 1, .0, .0, .0, .0);

        Block block = location.getBlock();

        if (block.getType().isSolid()) {
            location.getWorld().spawnParticle(Particle.EXPLOSION, location, 1);
            location.getWorld().playSound(location, org.bukkit.Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.0f);

            remove();
            return;
        }

        for (Entity entity : location.getWorld().getNearbyEntities(location, 1.0, 1.0, 1.0)) {
            if (entity instanceof LivingEntity && !entity.equals(player)) {
                LivingEntity target = (LivingEntity) entity;

                DamageHandler.damageEntity(target, damage, this);
                target.setFireTicks(40);

                location.getWorld().spawnParticle(Particle.EXPLOSION, location, 1);

                location.getWorld().playSound(location, org.bukkit.Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.0f);

                remove();
                return;
            }
        }
    }

    @Override
    public boolean isSneakAbility() {
        return true;
    }

    @Override
    public boolean isHarmlessAbility() {
        return false;
    }

    @Override
    public long getCooldown() {
        return 2000L;
    }

    @Override
    public String getName() {
        return "FireTriad";
    }

    @Override
    public Location getLocation() {
        return location;
    }
}
