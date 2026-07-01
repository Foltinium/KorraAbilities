package ru.foltinium.korrium.ability.airbending;

import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ProjectKorra;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.AirAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import ru.foltinium.korrium.Korrium;
import ru.foltinium.korrium.config.ConfigManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public class AirCut extends AirAbility implements AddonAbility {
    private static String DESCRIPTION;
    private static String INSTRUCTIONS;

    private final List<Cut> cuts = new ArrayList<>();
    private final Set<LivingEntity> damagedEntities = new HashSet<>();

    private Location location;
    private Vector direction;
    private Vector right;
    private double travelled;
    private double radius;

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.DAMAGE)
    private double damage;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute(Attribute.SPEED)
    private double speed;
    @Attribute(Attribute.KNOCKBACK)
    private double knockback;
    private double knockbackY;
    private double collisionRadius;

    @Attribute("Arc")
    private double arc;
    @Attribute("ArcIncrement")
    private double arcIncrement;
    @Attribute("CutRadius")
    private double cutRadius;
    @Attribute("GrowthRate")
    private double growthRate;

    public AirCut(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) return;

        setFields();

        if (player.getEyeLocation().getBlock().isLiquid()) return;

        initCuts(player);
        start();

        if (!isRemoved()) bPlayer.addCooldown(this);
    }

    public static void initTexts(FileConfiguration config) {
        DESCRIPTION = config.getString("Korrium.Air.AirCut.Description");
        INSTRUCTIONS = config.getString("Korrium.Air.AirCut.Instructions");
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.getConfig();

        cooldown = config.getLong("Korrium.Air.AirCut.Cooldown");
        damage = config.getDouble("Korrium.Air.AirCut.Damage");
        range = config.getDouble("Korrium.Air.AirCut.Range");
        speed = config.getDouble("Korrium.Air.AirCut.Speed") * (ProjectKorra.time_step / 1000.0);
        arc = config.getDouble("Korrium.Air.AirCut.Arc");
        arcIncrement = config.getDouble("Korrium.Air.AirCut.ArcIncrement");
        cutRadius = config.getDouble("Korrium.Air.AirCut.CutRadius");
        growthRate = config.getDouble("Korrium.Air.AirCut.GrowthRate");
        knockback = config.getDouble("Korrium.Air.AirCut.Knockback");
        knockbackY = config.getDouble("Korrium.Air.AirCut.KnockbackY");
        collisionRadius = config.getDouble("Korrium.Air.AirCut.CollisionRadius");
    }

    private void initCuts(Player player) {
        Location eyeLocation = player.getEyeLocation();
        location = eyeLocation.clone().subtract(0, 0.5, 0);
        direction = eyeLocation.getDirection();
        right = direction.clone().crossProduct(new Vector(0, 1, 0));

        if (right.lengthSquared() < 0.001) {
            double yawRad = Math.toRadians(player.getLocation().getYaw());
            right = new Vector(-Math.cos(yawRad), 0, -Math.sin(yawRad));
        }

        right.normalize();
        radius = cutRadius;

        if (arcIncrement <= 0) arcIncrement = 1.0;
        for (double angle = -arc; angle <= arc; angle += arcIncrement) cuts.add(new Cut(angle));
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }

        double step = speed / 2;
        Vector stepVector = direction.clone().multiply(step);

        for (int i = 0; i < 2; i++) {
            location.add(stepVector);
            travelled += step;
            radius += growthRate;

            if (travelled >= range) {
                remove();
                return;
            }

            playAirbendingSound(location);

            Iterator<Cut> it = cuts.iterator();
            while (it.hasNext()) {
                Cut cut = it.next();
                Location cutLocation = calculateCutLocation(cut.angle);

                if (checkBlockCollision(cutLocation)) {
                    it.remove();
                    continue;
                }

                playAirbendingParticles(cutLocation, 1, 0.1F, 0.1F, 0.1F);

                if (cut.lastLocation == null || !cut.lastLocation.getBlock().getLocation().equals(cutLocation.getBlock().getLocation())) {
                    handleEntityCollision(cutLocation);
                    cut.lastLocation = cutLocation;
                }
            }

            if (cuts.isEmpty()) {
                remove();
                return;
            }
        }
    }

    private Location calculateCutLocation(double angle) {
        double rad = Math.toRadians(angle);
        Vector offset = right.clone().multiply(Math.sin(rad)).add(direction.clone().multiply(Math.cos(rad) - 1));

        return location.clone().add(offset.multiply(radius));
    }

    private boolean checkBlockCollision(Location loc) {
        Block block = loc.getBlock();

        if (block.isLiquid()) return true;
        if (!isTransparent(block)) return true;

        return RegionProtection.isRegionProtected(player, loc, this);
    }

    private void handleEntityCollision(Location particleLoc) {
        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(particleLoc, collisionRadius)) {
            if (!(entity instanceof LivingEntity target) || entity.equals(player)) continue;
            if (damagedEntities.contains(target)) continue;
            if (RegionProtection.isRegionProtected(player, target.getLocation(), this)) continue;

            damagedEntities.add(target);
            DamageHandler.damageEntity(target, damage, this);

            if (knockback > 0) {
                Vector playerPosition = player.getLocation().toVector();
                Vector push = target.getLocation().toVector().subtract(playerPosition).normalize().multiply(knockback);
                Vector finalVelocity = target.getVelocity().add(push);
                finalVelocity.setY(knockbackY);
                target.setVelocity(finalVelocity);
            }
        }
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
        return false;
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
        return "AirCut";
    }

    @Override
    public Location getLocation() {
        return location;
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

    private static class Cut {
        final double angle;
        Location lastLocation;

        Cut(double angle) {
            this.angle = angle;
        }
    }
}
