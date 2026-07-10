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

public class AirDisc extends AirAbility implements AddonAbility {
    private static final String path = "Korrium.Air.AirDisc.";

    private static String DESCRIPTION;
    private static String INSTRUCTIONS;

    private Location location;
    private Vector direction;
    private double travelled;

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.DAMAGE)
    private double damage;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute(Attribute.SPEED)
    private double speed;
    private double size;
    @Attribute(Attribute.KNOCKBACK)
    private double knockback;
    private boolean controllable;
    private double collisionRadius;


    public AirDisc(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) return;

        setFields();

        if (player.getEyeLocation().getBlock().isLiquid()) return;

        location = player.getEyeLocation();
        direction = location.getDirection().normalize();

        start();

        if (!isRemoved()) bPlayer.addCooldown(this);
    }

    public static void initTexts(FileConfiguration config) {
        DESCRIPTION = config.getString(path + "Description");
        INSTRUCTIONS = config.getString(path + "Instructions");
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.getConfig();

        cooldown = config.getLong(path + "Cooldown");
        damage = config.getDouble(path + "Damage");
        range = config.getDouble(path + "Range");
        speed = config.getDouble(path + "Speed") * (ProjectKorra.time_step / 1000.0);
        size = config.getDouble(path + "Size");
        knockback = config.getDouble(path + "Knockback");
        controllable = config.getBoolean(path + "Controllable");
        collisionRadius = config.getDouble(path + "CollisionRadius");
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }

        if (controllable) direction = direction.add(player.getLocation().getDirection());

        direction.normalize();
        location.add(direction.clone().multiply(speed));
        travelled += speed;

        if (travelled >= range) {
            remove();
            return;
        }

        if (checkBlockCollision(location)) {
            remove();
            return;
        }

        playAirbendingSound(location);
        displayDiscParticles(location);

        if (checkEntityCollision(location)) remove();
    }

    private void displayDiscParticles(Location center) {
        for (int n = 0; n < 200; n++) {
            double c = size / 4.0;
            double phi = n * 137.5;
            double r = c * Math.sqrt(n);

            if (r > size) break;

            double x = r * Math.cos(Math.toRadians(phi));
            double z = r * Math.sin(Math.toRadians(phi));

            Location particleLoc = center.clone().add(x, 0, z);
            playAirbendingParticles(particleLoc, 1, 0.02F, 0.02F, 0.02F);
        }
    }

    private boolean checkBlockCollision(Location loc) {
        Block block = loc.getBlock();

        if (block.isLiquid()) return true;
        if (!isTransparent(block)) return true;

        return RegionProtection.isRegionProtected(player, loc, this);
    }

    private boolean checkEntityCollision(Location particleLoc) {
        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(particleLoc, collisionRadius)) {
            if (!(entity instanceof LivingEntity target) || entity.equals(player)) continue;
            if (RegionProtection.isRegionProtected(player, target.getLocation(), this)) continue;

            DamageHandler.damageEntity(target, damage, this);

            if (knockback > 0) {
                Vector playerPosition = player.getLocation().toVector();
                Vector push = target.getLocation().toVector().subtract(playerPosition).normalize().multiply(knockback);
                Vector finalVelocity = target.getVelocity().add(push);
                target.setVelocity(finalVelocity);
            }

            return true;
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
        return "AirDisc";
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
}
