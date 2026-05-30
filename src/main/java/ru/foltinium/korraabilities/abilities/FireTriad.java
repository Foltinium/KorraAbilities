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
    private boolean isCharged = false;
    private boolean isFired = false;

    private Location location;
    private Vector direction;
    private double speed = 1.2;
    private double damage = 3.0;
    private double range = 25.0;

    private long chargeStartTime;
    private long chargeDuration = 2000L;
    private long flightStartTime;
    private long maxFlightDuration = 2500L;

    public FireTriad(Player player) {
        super(player);

        if (this.bPlayer.canBend(this)) {
            this.chargeStartTime = System.currentTimeMillis();

            this.start();
        }
    }

    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead()) {
            remove();
            return;
        }

        if (!isFired) {
            if (!bPlayer.getBoundAbilityName().equalsIgnoreCase(getName())) {
                remove();
                return;
            }

            if (player.isSneaking()) {
                if (!isCharged) {
                    player.getWorld().spawnParticle(Particle.SMOKE, player.getLocation().add(0, 1, 0), 2, .3, .3, .3, .01);

                    if (System.currentTimeMillis() >= chargeStartTime + chargeDuration) {
                        isCharged = true;
                        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
                    }
                } else  {
                    player.getWorld().spawnParticle(Particle.FLAME, player.getEyeLocation().add(player.getLocation().getDirection().multiply(.5)), 3, .1, .1, .1, .02);
                }
            } else {
                if (isCharged) {
                    isFired = true;
                    this.flightStartTime = System.currentTimeMillis();
                    this.location = player.getEyeLocation();
                    this.direction = player.getEyeLocation().getDirection().normalize().multiply(speed);

                    player.getWorld().playSound(location, Sound.ENTITY_GHAST_SHOOT, 1.0f, 1.2f);
                    this.bPlayer.addCooldown(this);
                } else {
                    remove();
                }
            }

            return;
        }

        if (System.currentTimeMillis() > this.flightStartTime + maxFlightDuration) {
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
