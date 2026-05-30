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

    private boolean mainAlive = true;
    private boolean sub1Alive = true;
    private boolean sub2Alive = true;

    private Location axisLocation;
    private Vector mainDirection;

    private double mainSpeed = .5;
    private double mainDamage = 2.0;
    private double mainRange = 24.0;

    private double subSpeed = .3;
    private double subDamage = 1.0;
    private double subRange = 18.0;

    private double rotationAngle = 0;
    private double rotationSpeed = .5;
    private double spiralRadius = .8;

    private long chargeStartTime;
    private long chargeDuration = 2000L;
    private long flightStartTime;
    private long maxFlightDuration = (long) ((mainRange / (mainSpeed * 20)) * 1000);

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
                        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_GHAST_SHOOT, 1.0f, 1.3f);
                    }
                } else {
                    player.getWorld().spawnParticle(Particle.FLAME, player.getEyeLocation().add(player.getLocation().getDirection().multiply(.5)), 1, .1, .1, .1, .02);
                }
            } else {
                if (isCharged) {
                    isFired = true;
                    this.flightStartTime = System.currentTimeMillis();
                    this.axisLocation = player.getEyeLocation();
                    this.mainDirection = player.getEyeLocation().getDirection().normalize();

                    player.getWorld().playSound(axisLocation, Sound.ENTITY_GHAST_SHOOT, 1.0f, 1.1f);
                    this.bPlayer.addCooldown(this);
                } else {
                    remove();
                }
            }

            return;
        }

        if (System.currentTimeMillis() > this.flightStartTime + this.maxFlightDuration
                || (!mainAlive && !sub1Alive && !sub2Alive)) {
            remove();
            return;
        }

        axisLocation.add(mainDirection.clone().multiply(mainSpeed));
        double axisDistance = axisLocation.distance(player.getEyeLocation());

        if (axisDistance > mainRange) {
            remove();
            return;
        }

        if (mainAlive) {
            axisLocation.getWorld().spawnParticle(Particle.FLAME, axisLocation, 3, .1, .1, .1, .01);
            axisLocation.getWorld().spawnParticle(Particle.SMOKE, axisLocation, 1, .1, .1, .1, .01);

            if (checkCollision(axisLocation, mainDamage)) {
                mainAlive = false;
            }
        }

        double subDistance = axisDistance * (subSpeed / mainSpeed);

        if (subDistance <= subRange && (sub1Alive || sub2Alive)) {
            rotationAngle += rotationSpeed;

            Vector up = new Vector(0, 1, 0);
            if (Math.abs(mainDirection.getY()) > .9) {
                up = new Vector(1, 0, 0);
            }

            Vector right = mainDirection.clone().crossProduct(up).normalize();
            Vector normalUp = right.clone().crossProduct(mainDirection).normalize();

            double cos = Math.cos(rotationAngle) * spiralRadius;
            double sin = Math.sin(rotationAngle) * spiralRadius;

            double lagDistance = axisDistance - subDistance;
            Location subCenterLocation = axisLocation.clone().subtract(mainDirection.clone().multiply(lagDistance));

            if (sub1Alive) {
                Location subLoc1 = subCenterLocation.clone()
                        .add(right.clone().multiply(cos))
                        .add(normalUp.clone().multiply(sin));

                subLoc1.getWorld().spawnParticle(Particle.SMALL_FLAME, subLoc1, 1, .02, .02, .02, .01);

                if (checkCollision(subLoc1, subDamage)) {
                    sub1Alive = false;
                }
            }

            if (sub2Alive) {
                Location subLoc2 = subCenterLocation.clone()
                        .add(right.clone().multiply(-cos))
                        .add(normalUp.clone().multiply(-sin));

                subLoc2.getWorld().spawnParticle(Particle.SMALL_FLAME, subLoc2, 1, .02, .02, .02, .01);

                if (checkCollision(subLoc2, subDamage)) {
                    sub2Alive = false;
                }
            }
        } else {
            sub1Alive = false;
            sub2Alive = false;
        }
    }

    private boolean checkCollision(Location loc, double damage) {
        Block block = loc.getBlock();

        if (block.getType().isSolid()) {
            loc.getWorld().spawnParticle(Particle.EXPLOSION, loc, 1);
            loc.getWorld().playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.2f);
            return true;
        }

        for (Entity entity : loc.getWorld().getNearbyEntities(loc, 1.0, 1.0, 1.0)) {
            if (entity instanceof LivingEntity && !entity.equals(player)) {
                LivingEntity target = (LivingEntity) entity;

                DamageHandler.damageEntity(target, damage, this);
                target.setFireTicks(40);

                loc.getWorld().spawnParticle(Particle.EXPLOSION, loc, 1);
                loc.getWorld().playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.2f);
                return true;
            }
        }
        return false;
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
        return 10000L;
    }

    @Override
    public String getName() {
        return "FireTriad";
    }

    @Override
    public Location getLocation() {
        return axisLocation != null ? axisLocation : player.getLocation();
    }
}
