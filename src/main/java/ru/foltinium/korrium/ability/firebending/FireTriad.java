package ru.foltinium.korrium.ability.firebending;

import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ProjectKorra;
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
import ru.foltinium.korrium.Korrium;
import ru.foltinium.korrium.config.ConfigManager;

public class FireTriad extends FireAbility implements AddonAbility {
    private static final long MS_PER_TICK = 50L;
    private static final double VERTICAL_THRESHOLD = 0.9;

    private static String DESCRIPTION;
    private static String INSTRUCTIONS;

    private boolean isCharged;
    private boolean isFired;

    private boolean mainAlive = true;
    private boolean sub1Alive = true;
    private boolean sub2Alive = true;

    private Location axisLocation;
    private Vector mainDirection;
    private double travelled;

    private Vector mainStep;
    private Vector right;
    private Vector normalUp;

    @Attribute("MainSpeed")
    private double mainSpeed;
    @Attribute("MainDamage")
    private double mainDamage;
    @Attribute("MainRange")
    private double mainRange;
    private int burningTime;
    private double mainCollisionRadius;

    @Attribute("SubSpeed")
    private double subSpeed;
    @Attribute("SubDamage")
    private double subDamage;
    @Attribute("SubRange")
    private double subRange;
    private double subCollisionRadius;

    private double subSpeedRatio;

    private double rotationAngle;
    private double rotationSpeed;
    private double spiralRadius;

    private long chargeStartTime;
    private long chargeDuration;
    private long flightStartTime;
    private long maxFlightDuration;
    @Attribute(Attribute.COOLDOWN)
    private long cooldown;

    public FireTriad(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) return;

        setFields();

        if (player.getLocation().getBlock().isLiquid()) return;

        chargeStartTime = System.currentTimeMillis();
        start();
    }

    public static void initTexts(FileConfiguration config) {
        DESCRIPTION = config.getString("Korrium.Fire.FireTriad.Description");
        INSTRUCTIONS = config.getString("Korrium.Fire.FireTriad.Instructions");
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.getConfig();

        cooldown = config.getLong("Korrium.Fire.FireTriad.Cooldown");
        chargeDuration = config.getLong("Korrium.Fire.FireTriad.ChargeDuration");

        mainRange = config.getDouble("Korrium.Fire.FireTriad.Main.Range");
        mainSpeed = config.getDouble("Korrium.Fire.FireTriad.Main.Speed") * (ProjectKorra.time_step / 1000.0);
        burningTime = config.getInt("Korrium.Fire.FireTriad.Main.BurningTime");
        mainCollisionRadius = config.getDouble("Korrium.Fire.FireTriad.Main.CollisionRadius");

        subRange = config.getDouble("Korrium.Fire.FireTriad.Sub.Range");
        subSpeed = config.getDouble("Korrium.Fire.FireTriad.Sub.Speed") * (ProjectKorra.time_step / 1000.0);
        subCollisionRadius = config.getDouble("Korrium.Fire.FireTriad.Sub.CollisionRadius");

        spiralRadius = config.getDouble("Korrium.Fire.FireTriad.Spiral.Radius");
        rotationSpeed = config.getDouble("Korrium.Fire.FireTriad.Spiral.RotationSpeed");

        double dayFactor = getDayFactor();
        mainDamage = config.getDouble("Korrium.Fire.FireTriad.Main.Damage") * dayFactor;
        subDamage = config.getDouble("Korrium.Fire.FireTriad.Sub.Damage") * dayFactor;

        long mainDuration = (long) ((mainRange / mainSpeed) * MS_PER_TICK);
        long subDuration = (long) ((subRange / subSpeed) * MS_PER_TICK);
        maxFlightDuration = Math.max(mainDuration, subDuration) + 500;
        subSpeedRatio = subSpeed / mainSpeed;
    }

    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead()) {
            remove();
            return;
        }

        if (!isFired) {
            progressCharge();
        } else {
            progressFlight();
        }
    }

    private void progressCharge() {
        if (!bPlayer.getBoundAbilityName().equalsIgnoreCase(getName())) {
            remove();
            return;
        }

        if (player.getLocation().getBlock().isLiquid()) {
            remove();
            return;
        }

        if (player.isSneaking()) {
            handleCharging();
        } else if (isCharged) {
            fire();
        } else {
            remove();
        }
    }

    private void handleCharging() {
        if (!isCharged) {
            player.getWorld().spawnParticle(Particle.SMOKE, player.getLocation().add(0, 1, 0), 2, .3, .3, .3, .01);

            if (System.currentTimeMillis() >= chargeStartTime + chargeDuration) {
                isCharged = true;
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_GHAST_SHOOT, 1.0f, 1.3f);
            }
        } else {
            Location eyeLoc = player.getEyeLocation();
            player.getWorld().spawnParticle(Particle.FLAME, eyeLoc.add(eyeLoc.getDirection().multiply(.5)), 1, .05, .05, .05, .01);
        }
    }

    private void fire() {
        isFired = true;
        Location eyeLoc = player.getEyeLocation();
        flightStartTime = System.currentTimeMillis();
        axisLocation = eyeLoc.clone();
        mainDirection = eyeLoc.getDirection().normalize();
        mainStep = mainDirection.clone().multiply(mainSpeed);
        Vector up = Math.abs(mainDirection.getY()) > VERTICAL_THRESHOLD
                ? new Vector(1, 0, 0)
                : new Vector(0, 1, 0);
        right = mainDirection.clone().crossProduct(up).normalize();
        normalUp = right.clone().crossProduct(mainDirection).normalize();
        player.getWorld().playSound(axisLocation, Sound.ENTITY_GHAST_SHOOT, 1.0f, 1.1f);
        bPlayer.addCooldown(this);
    }

    private void progressFlight() {
        if (System.currentTimeMillis() > flightStartTime + maxFlightDuration || (!mainAlive && !sub1Alive && !sub2Alive)) {
            remove();
            return;
        }

        advanceMain();
        advanceSubProjectiles();
    }

    private void advanceMain() {
        axisLocation.add(mainStep);
        travelled += mainSpeed;

        if (travelled > mainRange) {
            mainAlive = false;
        }

        if (mainAlive) {
            axisLocation.getWorld().spawnParticle(Particle.FLAME, axisLocation, 3, .1, .1, .1, .01);
            axisLocation.getWorld().spawnParticle(Particle.SMOKE, axisLocation, 1, .1, .1, .1, .01);

            if (checkCollision(axisLocation, mainDamage, true, mainCollisionRadius)) {
                mainAlive = false;
            }
        }
    }

    private void advanceSubProjectiles() {
        double subDistance = travelled * subSpeedRatio;

        if (subDistance > subRange || (!sub1Alive && !sub2Alive)) {
            sub1Alive = false;
            sub2Alive = false;
            return;
        }

        rotationAngle += rotationSpeed;
        double cos = Math.cos(rotationAngle) * spiralRadius;
        double sin = Math.sin(rotationAngle) * spiralRadius;
        double lagDistance = travelled - subDistance;
        Location subCenterLocation = axisLocation.clone().subtract(mainDirection.clone().multiply(lagDistance));

        if (sub1Alive && fireSubProjectile(subCenterLocation, cos, sin)) sub1Alive = false;
        if (sub2Alive && fireSubProjectile(subCenterLocation, -cos, -sin)) sub2Alive = false;
    }

    private boolean fireSubProjectile(Location center, double cosOffset, double sinOffset) {
        Location loc = center.clone().add(right.clone().multiply(cosOffset)).add(normalUp.clone().multiply(sinOffset));
        loc.getWorld().spawnParticle(Particle.SMALL_FLAME, loc, 3, .02, .02, .02, .01);

        return checkCollision(loc, subDamage, false, subCollisionRadius);
    }

    private boolean checkCollision(Location loc, double damage, boolean ignite, double collisionRadius) {
        if (RegionProtection.isRegionProtected(this, loc)) return true;

        Block block = loc.getBlock();
        Material blockType = block.getType();
        if (blockType.isSolid() || blockType == Material.WATER) {
            if (blockType == Material.WATER) {
                loc.getWorld().spawnParticle(Particle.POOF, loc, 5, .1, .1, .1, .05);
                loc.getWorld().playSound(loc, Sound.BLOCK_FIRE_EXTINGUISH, .5f, 1.5f);
            }

            return true;
        }

        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(loc, collisionRadius)) {
            if (entity instanceof LivingEntity target && !entity.equals(player)) {
                DamageHandler.damageEntity(target, damage, this);

                if (ignite) target.setFireTicks(burningTime);

                return true;
            }
        }

        return false;
    }

    @Override
    public String getInstructions() {
        return INSTRUCTIONS;
    }

    @Override
    public String getDescription() {
        return DESCRIPTION;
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
        return cooldown;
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
    public void load() {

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
        return Korrium.getPlugin(Korrium.class).getPluginMeta().getVersion();
    }
}
