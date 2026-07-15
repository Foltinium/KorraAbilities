package ru.foltinium.korrium.ability.earthbending;

import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ProjectKorra;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.EarthAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.earthbending.passive.DensityShift;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.DamageHandler;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import ru.foltinium.korrium.Korrium;
import ru.foltinium.korrium.config.ConfigManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class EarthSpike extends EarthAbility implements AddonAbility {
    private static final String path = "Korrium.Earth.EarthSpike.";

    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.98;

    private static String DESCRIPTION;
    private static String INSTRUCTIONS;

    public enum Phase {
        CHARGING, RISEN, LAUNCHED
    }

    private record SpikeBlock(int index, BlockData data) {}

    private Phase phase;
    private long chargeStartTime;

    private Block origin;
    private Location location;
    private Vector direction;
    private double verticalVelocity;
    private double travelled;

    private Vector axis = new Vector(0, 1, 0);

    private final List<SpikeBlock> spikeBlocks = new ArrayList<>();
    private final List<TempBlock> placedBlocks = new ArrayList<>();
    private final Set<LivingEntity> piercedEntities = new HashSet<>();
    private final Set<LivingEntity> riseHitEntities = new HashSet<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    private long chargeDuration;
    @Attribute(Attribute.DAMAGE)
    private double damage;
    @Attribute("RiseDamage")
    private double riseDamage;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute(Attribute.SELECT_RANGE)
    private double selectRange;
    @Attribute(Attribute.SPEED)
    private double speed;
    @Attribute("Height")
    private double height;
    @Attribute(Attribute.KNOCKBACK)
    private double knockback;
    @Attribute("MaxPierce")
    private int maxPierce;
    @Attribute("Controllable")
    private boolean controllable;
    private double turnRate;
    private double collisionRadius;

    public EarthSpike(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) return;

        setFields();

        phase = Phase.CHARGING;
        chargeStartTime = System.currentTimeMillis();

        start();
    }

    public static void initTexts(FileConfiguration config) {
        DESCRIPTION = config.getString(path + "Description");
        INSTRUCTIONS = config.getString(path + "Instructions");
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.getConfig();

        cooldown = config.getLong(path + "Cooldown");
        chargeDuration = config.getLong(path + "ChargeDuration");
        damage = config.getDouble(path + "Damage");
        riseDamage = config.getDouble(path + "RiseDamage");
        range = config.getDouble(path + "Range");
        selectRange = config.getDouble(path + "SelectRange");
        speed = config.getDouble(path + "Speed") * (ProjectKorra.time_step / 1000.0);
        height = config.getDouble(path + "Height");
        knockback = config.getDouble(path + "Knockback");
        maxPierce = config.getInt(path + "MaxPierce");
        controllable = config.getBoolean(path + "Controllable");
        turnRate = config.getDouble(path + "TurnRate");
        collisionRadius = config.getDouble(path + "CollisionRadius");
    }

    public static void launch(Player player) {
        for (EarthSpike spike : getAbilities(player, EarthSpike.class)) {
            if (spike.phase == Phase.RISEN) {
                spike.doLaunch();
                return;
            }

            if (spike.phase == Phase.LAUNCHED && spike.controllable) {
                spike.redirect();
                return;
            }
        }
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }

        switch (phase) {
            case CHARGING -> progressCharging();
            case RISEN -> progressRisen();
            case LAUNCHED -> progressLaunched();
        }
    }

    private void progressCharging() {
        if (!bPlayer.getBoundAbilityName().equalsIgnoreCase(getName())) {
            remove();
            return;
        }

        boolean chargeReady = System.currentTimeMillis() - chargeStartTime >= chargeDuration;

        if (player.isSneaking()) {
            if (chargeReady) player.getWorld().spawnParticle(Particle.CRIT, player.getLocation()
                    .add(0, 0.5, 0), 2, 0.3, 0.2, 0.3, 0.02);
            else player.getWorld().spawnParticle(Particle.SMOKE, player.getLocation()
                    .add(0, 0.1, 0), 2, 0.3, 0, 0.3, 0.01);

            return;
        }

        if (chargeReady) beginRise();
        else remove();
    }

    private void beginRise() {
        Block source = getEarthSourceBlock(selectRange);

        if (source == null || !isEarthbendable(source)) {
            remove();
            return;
        }

        if (TempBlock.isTempBlock(source) && !isBendableEarthTempBlock(source)) {
            remove();
            return;
        }

        if (RegionProtection.isRegionProtected(this, source.getLocation())) {
            remove();
            return;
        }

        int clearance = (int) Math.ceil(height) + 2;
        for (int i = 1; i <= clearance; i++) {
            Block above = source.getRelative(0, i, 0);

            if (!isTransparent(above) || above.isLiquid()) {
                remove();
                return;
            }
        }

        if (DensityShift.isPassiveSand(source)) DensityShift.revertSand(source);

        origin = source;
        location = source.getLocation().clone();
        axis = new Vector(0, 1, 0);
        buildSpikeBlocks(source.getType());
        verticalVelocity = calculateRiseVelocity(height);

        bPlayer.addCooldown(this);
        playEarthbendingSound(location);
        player.getWorld().spawnParticle(Particle.BLOCK_CRUMBLE, location.clone().add(0.5, 0.5, 0.5),
                12, 0.3, 0.3, 0.3, spikeBlocks.get(1).data());

        phase = Phase.RISEN;
    }

    private void buildSpikeBlocks(Material sourceType) {
        BlockData data = selectSpikeMaterial(sourceType).createBlockData();

        spikeBlocks.clear();
        for (int i = -1; i <= 1; i++) spikeBlocks.add(new SpikeBlock(i, data));
    }

    private Material selectSpikeMaterial(Material sourceType) {
        if (sourceType == Material.SAND) return Material.SANDSTONE;
        if (sourceType == Material.RED_SAND) return Material.RED_SANDSTONE;
        if (sourceType == Material.GRAVEL) return Material.COBBLESTONE;
        if (sourceType.name().endsWith("_CONCRETE_POWDER")) {
            Material solid = Material.getMaterial(sourceType.name().replace("_POWDER", ""));
            if (solid != null) return solid;
        }
        if (sourceType == Material.GRASS_BLOCK || sourceType == Material.DIRT
                || sourceType == Material.PODZOL || sourceType == Material.MYCELIUM) return Material.STONE;

        return sourceType;
    }

    private double calculateRiseVelocity(double targetHeight) {
        double min = 0;
        double max = targetHeight * 3.0;

        for (int i = 0; i < 50; i++) {
            double mid = min + (max - min) / 2;
            double simulated = mid;
            double reached = 0;

            while (simulated > 0) {
                reached += simulated;
                simulated = (simulated - GRAVITY) * DRAG;
            }

            if (reached < targetHeight) min = mid;
            else max = mid;
        }

        return min;
    }

    private void progressRisen() {
        revertBlocks();

        location.add(0, verticalVelocity, 0);
        verticalVelocity = (verticalVelocity - GRAVITY) * DRAG;

        drawBlocks();
        handleRiseCollision();
        player.getWorld().spawnParticle(Particle.BLOCK_CRUMBLE, location.clone().add(0.5, 0.5, 0.5),
                2, 0.3, 0.2, 0.3, spikeBlocks.get(1).data());

        if (verticalVelocity < 0 && location.getY() <= origin.getY()) remove();
    }

    private void handleRiseCollision() {
        if (verticalVelocity <= 0) return;

        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(location, collisionRadius)) {
            if (!(entity instanceof LivingEntity target) || entity.equals(player)) continue;
            if (riseHitEntities.contains(target)) continue;
            if (RegionProtection.isRegionProtected(this, target.getLocation())) continue;

            riseHitEntities.add(target);
            DamageHandler.damageEntity(target, riseDamage, this);
        }
    }

    private void doLaunch() {
        direction = player.getLocation().getDirection().clone().normalize();
        travelled = 0;
        phase = Phase.LAUNCHED;
        playEarthbendingSound(location);
    }

    private void redirect() {
        direction = player.getLocation().getDirection().clone().normalize();
    }

    private void progressLaunched() {
        revertBlocks();

        axis = axis.multiply(1 - turnRate).add(direction.clone().multiply(turnRate)).normalize();

        location.add(direction.clone().multiply(speed));
        travelled += speed;

        Block leadingEdge = location.clone().add(direction).getBlock();
        if (leadingEdge.isLiquid() || !isTransparent(leadingEdge)) {
            remove();
            return;
        }

        if (RegionProtection.isRegionProtected(this, location)) {
            remove();
            return;
        }

        drawBlocks();
        handlePierceCollision();

        if (travelled >= range) remove();
    }

    private void handlePierceCollision() {
        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(location, collisionRadius)) {
            if (!(entity instanceof LivingEntity target) || entity.equals(player)) continue;
            if (piercedEntities.contains(target)) continue;
            if (RegionProtection.isRegionProtected(this, target.getLocation())) continue;

            piercedEntities.add(target);
            DamageHandler.damageEntity(target, damage, this);

            boolean isFinalHit = piercedEntities.size() >= maxPierce;

            if (knockback > 0 && isFinalHit) {
                Vector push = direction.clone().multiply(knockback);
                target.setVelocity(target.getVelocity().add(push));
            }

            if (isFinalHit) {
                remove();
                return;
            }
        }
    }

    private void drawBlocks() {
        for (SpikeBlock spikeBlock : spikeBlocks) {
            Block block = location.clone().add(axis.clone().multiply(spikeBlock.index())).getBlock();

            if (isTransparent(block) && !block.isLiquid()) placedBlocks.add(new TempBlock(block, spikeBlock.data()));
        }
    }

    private void revertBlocks() {
        for (TempBlock tempBlock : placedBlocks) tempBlock.revertBlock();

        placedBlocks.clear();
    }

    @Override
    public void remove() {
        super.remove();
        revertBlocks();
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
        return "EarthSpike";
    }

    @Override
    public Location getLocation() {
        return location != null ? location : player.getLocation();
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
