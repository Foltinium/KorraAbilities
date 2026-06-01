package ru.foltinium.korrium.ability.firebending;

import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.FireAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public class FireTriad extends FireAbility implements AddonAbility {
    private static final int MAX_TICKS = 10000;

    private static long CHARGE_DURATION;
    private static long COOLDOWN;

    private static double MAIN_DAMAGE;
    private static double MAIN_SPEED;
    private static double MAIN_RANGE;
    private static double MAIN_COLLISION_RADIUS;

    private static double SUB_DAMAGE;
    private static double SUB_SPEED;
    private static double SUB_RANGE;
    private static double SUB_COLLISION_RADIUS;

    private static double SPIRAL_RADIUS;
    private static double ROTATION_SPEED;

    private int ticks = 0;

    private boolean isCharged = false;
    private boolean isFired = false;

    private boolean mainAlive = true;
    private boolean sub1Alive = true;
    private boolean sub2Alive = true;

    private Location axisLocation;
    private Location startLocation;
    private Vector mainDirection;

    @Attribute(Attribute.SPEED)
    private double mainSpeed;
    @Attribute(Attribute.DAMAGE)
    private double mainDamage;
    @Attribute(Attribute.RANGE)
    private double mainRange;
    private double mainCollisionRadius;

    private double subSpeed;
    private double subDamage;
    private double subRange;
    private double subCollisionRadius;

    private double rotationAngle;
    private double rotationSpeed;
    private double spiralRadius;

    private long chargeStartTime;
    private long chargeDuration;
    private long flightStartTime;
    private long maxFlightDuration;
    private long cooldown;

    public FireTriad(Player player) {
        super(player);

        setFields();

        if (player == null || !this.bPlayer.canBend(this)) {
            return;
        }

        if (player.getLocation().getBlock().isLiquid()) {
            return;
        }

        this.chargeStartTime = System.currentTimeMillis();
        this.start();
    }

    public static void initConfig(FileConfiguration config) {
        CHARGE_DURATION = config.getLong("Korrium.Fire.FireTriad.ChargeDuration", 2000L);
        COOLDOWN = config.getLong("Korrium.Fire.FireTriad.Cooldown", 10000L);

        MAIN_DAMAGE = config.getDouble("Korrium.Fire.FireTriad.Main.Damage", 2.0);
        MAIN_SPEED = config.getDouble("Korrium.Fire.FireTriad.Main.Speed", 0.75);
        MAIN_RANGE = config.getDouble("Korrium.Fire.FireTriad.Main.Range", 24.0);
        MAIN_COLLISION_RADIUS = config.getDouble("Korrium.Fire.FireTriad.Main.CollisionRadius", 0.5);

        SUB_DAMAGE = config.getDouble("Korrium.Fire.FireTriad.Sub.Damage", 1.0);
        SUB_SPEED = config.getDouble("Korrium.Fire.FireTriad.Sub.Speed", 0.6);
        SUB_RANGE = config.getDouble("Korrium.Fire.FireTriad.Sub.Range", 18.0);
        SUB_COLLISION_RADIUS = config.getDouble("Korrium.Fire.FireTriad.Sub.CollisionRadius", 0.3);

        SPIRAL_RADIUS = config.getDouble("Korrium.Fire.FireTriad.Spiral.Radius", 0.8);
        ROTATION_SPEED = config.getDouble("Korrium.Fire.FireTriad.Spiral.RotationSpeed", 0.5);
    }

    private void setFields() {
        this.chargeDuration = CHARGE_DURATION;
        this.cooldown = COOLDOWN;

        this.mainSpeed = MAIN_SPEED;
        this.mainRange = MAIN_RANGE;
        this.mainCollisionRadius = MAIN_COLLISION_RADIUS;

        this.subSpeed = SUB_SPEED;
        this.subRange = SUB_RANGE;
        this.subCollisionRadius = SUB_COLLISION_RADIUS;

        this.spiralRadius = SPIRAL_RADIUS;
        this.rotationSpeed = ROTATION_SPEED;

        double dayFactor = (player != null) ? getDayFactor() : 1.0;
        this.mainDamage = MAIN_DAMAGE * dayFactor;
        this.subDamage = SUB_DAMAGE * dayFactor;

        long mainDuration = (long) ((this.mainRange / this.mainSpeed) * 50);
        long subDuration = (long) ((this.subRange / this.subSpeed) * 50);
        this.maxFlightDuration = Math.max(mainDuration, subDuration) + 500;
    }

    private boolean checkCollision(Location loc, double damage, boolean ignite, double collisionRadius) {
        if (RegionProtection.isRegionProtected(this, loc)) {
            return true;
        }

        Block block = loc.getBlock();
        if (block.getType().isSolid() || block.getType() == Material.WATER) {
            if (block.getType() == Material.WATER) {
                loc.getWorld().spawnParticle(Particle.POOF, loc, 5, .1, .1, .1, .05);
                loc.getWorld().playSound(loc, Sound.BLOCK_FIRE_EXTINGUISH, .5f, 1.5f);
            }
            return true;
        }

        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(loc, collisionRadius)) {
            if (entity instanceof LivingEntity target && !entity.equals(player)) {
                DamageHandler.damageEntity(target, damage, this);

                if (ignite) {
                    target.setFireTicks(40);
                }

                return true;
            }
        }

        return false;
    }

    @Override
    public void load() {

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

            if (player.getLocation().getBlock().isLiquid()) {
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
                    player.getWorld().spawnParticle(Particle.FLAME, player.getEyeLocation().add(player.getLocation().getDirection().multiply(.5)), 1, .05, .05, .05, .01);
                }
            } else {
                if (isCharged) {
                    isFired = true;
                    this.flightStartTime = System.currentTimeMillis();
                    this.axisLocation = player.getEyeLocation().clone();
                    this.startLocation = this.axisLocation.clone();
                    this.mainDirection = player.getEyeLocation().getDirection().normalize();

                    player.getWorld().playSound(axisLocation, Sound.ENTITY_GHAST_SHOOT, 1.0f, 1.1f);
                    this.bPlayer.addCooldown(this);
                } else {
                    remove();
                }
            }

            return;
        }

        this.ticks++;
        if (this.ticks > MAX_TICKS || System.currentTimeMillis() > this.flightStartTime + this.maxFlightDuration || (!mainAlive && !sub1Alive && !sub2Alive)) {
            remove();
            return;
        }

        axisLocation.add(mainDirection.clone().multiply(mainSpeed));
        double axisDistance = axisLocation.distance(startLocation);

        if (axisDistance > mainRange) {
            mainAlive = false;
        }

        if (mainAlive) {
            axisLocation.getWorld().spawnParticle(Particle.FLAME, axisLocation, 3, .1, .1, .1, .01);
            axisLocation.getWorld().spawnParticle(Particle.SMOKE, axisLocation, 1, .1, .1, .1, .01);

            if (checkCollision(axisLocation, mainDamage, true, mainCollisionRadius)) {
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

                subLoc1.getWorld().spawnParticle(Particle.SMALL_FLAME, subLoc1, 3, .02, .02, .02, .01);

                if (checkCollision(subLoc1, subDamage, false, subCollisionRadius)) {
                    sub1Alive = false;
                }
            }

            if (sub2Alive) {
                Location subLoc2 = subCenterLocation.clone()
                        .add(right.clone().multiply(-cos))
                        .add(normalUp.clone().multiply(-sin));

                subLoc2.getWorld().spawnParticle(Particle.SMALL_FLAME, subLoc2, 3, .02, .02, .02, .01);

                if (checkCollision(subLoc2, subDamage, false, subCollisionRadius)) {
                    sub2Alive = false;
                }
            }
        } else {
            sub1Alive = false;
            sub2Alive = false;
        }
    }

    @Override
    public String getInstructions() {
        return "Hold Sneak for " + CHARGE_DURATION / 1000.0 + " seconds to charge, then release to fire.";
    }

    @Override
    public String getDescription() {
        return """
                FireTriad fires three projectiles that set the target on fire:
                one central one flies straight and deals heavy damage,
                while the other two spin around it in a spiral.
                """;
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
        return this.cooldown;
    }

    @Override
    public String getName() {
        return "FireTriad";
    }

    @Override
    public Location getLocation() {
        return axisLocation != null ? axisLocation : player.getLocation();
    }

    @Override
    public void stop() {

    }

    @Override
    public String getAuthor() {
        return "Foltinium";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }
}
