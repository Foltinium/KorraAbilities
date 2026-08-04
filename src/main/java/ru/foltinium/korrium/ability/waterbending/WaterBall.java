package ru.foltinium.korrium.ability.waterbending;

import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ProjectKorra;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.WaterAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.command.Commands;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.BlockSource;
import com.projectkorra.projectkorra.util.ClickType;
import com.projectkorra.projectkorra.util.DamageHandler;
import com.projectkorra.projectkorra.util.TempBlock;
import com.projectkorra.projectkorra.waterbending.plant.PlantRegrowth;
import com.projectkorra.projectkorra.waterbending.util.WaterReturn;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import ru.foltinium.korrium.Korrium;
import ru.foltinium.korrium.ability.KorriumAbilityMeta;
import ru.foltinium.korrium.config.ConfigManager;

import java.util.*;

public class WaterBall extends WaterAbility implements AddonAbility, KorriumAbilityMeta {
    private static final String path = "Korrium.Water.WaterBall.";

    private static final List<Vector> SHAPE_OFFSETS = List.of(
            new Vector(0, 0, 0),
            new Vector(0, 1, 0),
            new Vector(0, -1, 0),
            new Vector(0, 0, -1),
            new Vector(0, 0, 1),
            new Vector(1, 0, 0),
            new Vector(-1, 0, 0)
    );

    public enum Phase {
        SELECTED, PULLING, FORMING, LAUNCHED
    }

    private BossBar bossBar;
    private Phase phase;
    private long chargeStartTime;
    private int lastStage;

    private Block sourceBlock;
    private Location location;
    private Vector direction;
    private double travelled;
    private List<Vector> flightShape;

    private final List<TempBlock> placedBlocks = new ArrayList<>();
    private final List<TempBlock> trailBlocks = new ArrayList<>();
    private final Deque<Location> trailHistory = new ArrayDeque<>();
    private final Set<LivingEntity> piercedEntities = new HashSet<>();

    private double effectiveDamage;
    private double effectiveSpeed;
    private double effectiveRange;
    private double effectiveKnockback;
    private boolean effectiveSplash;
    private double effectiveSplashDamage;
    private double effectiveSplashRadius;
    private boolean effectivePierce;
    private int effectiveMaxPierce;
    private double effectiveCollisionRadius;

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.SELECT_RANGE)
    private double selectRange;
    private double maxSourceDistance;
    private double pullSpeed;
    private double streamCurveStrength;
    private double formDistance;
    private int stage2BlockCount;

    private long stage1Duration;
    private double stage1Damage;
    private double stage1Range;
    private double stage1Speed;
    private double stage1Knockback;
    private double stage1CollisionRadius;

    private long stage2Duration;
    private double stage2Damage;
    private double stage2Range;
    private double stage2Speed;
    private double stage2Knockback;
    private boolean stage2Splash;
    private double stage2SplashDamage;
    private double stage2SplashRadius;
    private double stage2CollisionRadius;

    private long stage3Duration;
    @Attribute(Attribute.DAMAGE)
    private double stage3Damage;
    @Attribute(Attribute.RANGE)
    private double stage3Range;
    @Attribute(Attribute.SPEED)
    private double stage3Speed;
    @Attribute(Attribute.KNOCKBACK)
    private double stage3Knockback;
    private boolean stage3Splash;
    private double stage3SplashDamage;
    private double stage3SplashRadius;
    private boolean stage3Piercing;
    private int stage3MaxPierce;
    private double stage3CollisionRadius;

    private int trailLength;
    private boolean controllable;

    public WaterBall(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) return;

        WaterBall oldBall = getAbility(player, WaterBall.class);
        if (oldBall != null) {
            if (oldBall.getPhase() == Phase.SELECTED) oldBall.remove();
            else return;
        }

        setFields();
        sourceBlock = BlockSource.getWaterSourceBlock(player, selectRange, ClickType.LEFT_CLICK, true, true, false);

        if (sourceBlock == null || !isValidSource(sourceBlock)) return;
        if (RegionProtection.isRegionProtected(this, sourceBlock.getLocation())) return;

        phase = Phase.SELECTED;
        location = sourceBlock.getLocation().clone().add(0.5, 0.5, 0.5);

        start();
    }

    public Phase getPhase() {
        return phase;
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.getConfig();

        cooldown = config.getLong(path + "Cooldown");

        selectRange = config.getDouble(path + "SelectRange");
        maxSourceDistance = config.getDouble(path + "MaxSourceDistance");
        pullSpeed = config.getDouble(path + "PullSpeed") * (ProjectKorra.time_step / 1000.0);
        streamCurveStrength = config.getDouble(path + "StreamCurveStrength");
        formDistance = config.getDouble(path + "FormDistance");
        stage2BlockCount = Math.clamp(config.getInt(path + "Stage2BlockCount"), 3, 5);

        stage1Duration = config.getLong(path + "Stage1.Duration");
        stage1Damage = config.getDouble(path + "Stage1.Damage");
        stage1Range = config.getDouble(path + "Stage1.Range");
        stage1Speed = config.getDouble(path + "Stage1.Speed") * (ProjectKorra.time_step / 1000.0);
        stage1Knockback = config.getDouble(path + "Stage1.Knockback");
        stage1CollisionRadius = config.getDouble(path + "Stage1.CollisionRadius");

        stage2Duration = config.getLong(path + "Stage2.Duration");
        stage2Damage = config.getDouble(path + "Stage2.Damage");
        stage2Range = config.getDouble(path + "Stage2.Range");
        stage2Speed = config.getDouble(path + "Stage2.Speed") * (ProjectKorra.time_step / 1000.0);
        stage2Knockback = config.getDouble(path + "Stage2.Knockback");
        stage2Splash = config.getBoolean(path + "Stage2.Splash.ApplySplash");
        stage2SplashDamage = config.getDouble(path + "Stage2.Splash.Damage");
        stage2SplashRadius = config.getDouble(path + "Stage2.Splash.Radius");
        stage2CollisionRadius = config.getDouble(path + "Stage2.CollisionRadius");

        stage3Duration = config.getLong(path + "Stage3.Duration");
        stage3Damage = config.getDouble(path + "Stage3.Damage");
        stage3Range = config.getDouble(path + "Stage3.Range");
        stage3Speed = config.getDouble(path + "Stage3.Speed") * (ProjectKorra.time_step / 1000.0);
        stage3Knockback = config.getDouble(path + "Stage3.Knockback");
        stage3Splash = config.getBoolean(path + "Stage3.Splash.ApplySplash");
        stage3SplashRadius = config.getDouble(path + "Stage3.Splash.Radius");
        stage3SplashDamage = config.getDouble(path + "Stage3.Splash.Damage");
        stage3Piercing = config.getBoolean(path + "Stage3.Piercing");
        stage3MaxPierce = config.getInt(path + "Stage3.MaxPierce");
        stage3CollisionRadius = config.getDouble(path + "Stage3.CollisionRadius");

        trailLength = Math.clamp(config.getInt(path + "TrailLength"), 0, 7);
        controllable = config.getBoolean(path + "Controllable");
    }

    private boolean isValidSource(Block block) {
        return isWater(block.getType()) || isIce(block) && bPlayer.canIcebend();
    }

    private void consumeSource() {
        if (isPlant(sourceBlock) || isSnow(sourceBlock)) {
            new PlantRegrowth(player, sourceBlock);
            sourceBlock.setType(Material.AIR);
        } else if (isCauldron(sourceBlock) || isTransformableBlock(sourceBlock)) updateSourceBlock(sourceBlock);
        else if (!isIce(sourceBlock) && !GeneralMethods.isAdjacentToThreeOrMoreSources(sourceBlock))
            sourceBlock.setType(Material.AIR);
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }

        switch (phase) {
            case SELECTED -> progressSelected();
            case PULLING -> progressPulling();
            case FORMING -> progressForming();
            case LAUNCHED -> progressLaunched();
        }
    }

    private void progressSelected() {
        if (sourceBlock == null) {
            remove();
            return;
        }

        if (player.getLocation().distanceSquared(sourceBlock.getLocation()) > selectRange * selectRange) {
            remove();
            return;
        }

        if (!bPlayer.getBoundAbilityName().equalsIgnoreCase(getName())) {
            remove();
            return;
        }

        if (player.isSneaking()) {
            startPulling();
            return;
        }

        playFocusWaterEffect(sourceBlock);
    }

    public void startPulling() {
        consumeSource();
        phase = Phase.PULLING;
        playWaterbendingSound(location);
    }

    private void progressPulling() {
        if (!player.isSneaking() || !bPlayer.getBoundAbilityName().equalsIgnoreCase(getName())) {
            remove();
            return;
        }

        if (sourceBlock != null && player.getLocation().distanceSquared(sourceBlock.getLocation()) > maxSourceDistance * maxSourceDistance) {
            remove();
            return;
        }

        Location targetLoc = getFormLocation();
        Vector dir = targetLoc.toVector().subtract(location.toVector());
        double distance = dir.length();

        if (distance <= pullSpeed) {
            location = targetLoc;
            phase = Phase.FORMING;
            chargeStartTime = System.currentTimeMillis();

            if (bossBar == null) {
                bossBar = Bukkit.createBossBar("WaterBall: Charge...", BarColor.WHITE, BarStyle.SOLID);
                bossBar.setProgress(0.0);
                bossBar.addPlayer(player);
            }

            return;
        }

        dir.normalize();
        location.add(dir.multiply(pullSpeed));

        revertBlocks();

        Block currentBlock = location.getBlock();
        if (isTransparent(player, currentBlock) && !currentBlock.isLiquid()) {
            placedBlocks.add(new TempBlock(currentBlock, Material.WATER.createBlockData()));
        }

        player.getWorld().spawnParticle(Particle.FALLING_WATER, location, 2, 0.1, 0.1, 0.1, 0);
    }

    private void progressForming() {
        if (!bPlayer.getBoundAbilityName().equalsIgnoreCase(getName())) {
            playAbortEffect();
            remove();
            return;
        }

        if (player.isSneaking()) {
            location = getFormLocation();

            long elapsed = System.currentTimeMillis() - chargeStartTime;
            boolean fullyCharged = elapsed >= stage3Duration;

            if (!fullyCharged && sourceBlock != null) {
                if (player.getLocation().distanceSquared(sourceBlock.getLocation()) > maxSourceDistance * maxSourceDistance) {
                    playAbortEffect();
                    remove();
                    return;
                }

                spawnSourceStreamParticles();
            }

            updateFormingBlocks(elapsed);
            spawnFormingParticles();

            int stage = getCurrentStage(elapsed);
            if (stage > lastStage) {
                lastStage = stage;
                spawnStageTransitionEffect();
            }

            updateBossBar(elapsed, stage);

            if (new Random().nextInt(4) == 0) {
                playWaterbendingSound(location);
            }
            return;
        }

        int stage = getCurrentStage(System.currentTimeMillis() - chargeStartTime);

        if (stage > 0) launch(stage);
        else {
            playAbortEffect();
            remove();
        }
    }

    private int getCurrentStage(long elapsed) {
        if (elapsed >= stage3Duration) return 3;
        if (elapsed >= stage2Duration) return 2;
        if (elapsed >= stage1Duration) return 1;

        return 0;
    }

    private int computeVisibleBlockCount(long elapsed) {
        if (elapsed < stage1Duration) return 1;
        else if (elapsed < stage2Duration) {
            double frac = (elapsed - stage1Duration) / (double) Math.max(1, stage2Duration - stage1Duration);
            return 1 + (int) Math.ceil((stage2BlockCount - 1) * Math.min(1.0, frac));
        } else if (elapsed < stage3Duration) {
            double frac = (elapsed - stage2Duration) / (double) Math.max(1, stage3Duration - stage2Duration);
            return stage2BlockCount + (int) Math.ceil((SHAPE_OFFSETS.size() - stage2BlockCount) * Math.min(1.0, frac));
        } else return SHAPE_OFFSETS.size();
    }

    private void updateFormingBlocks(long elapsed) {
        revertBlocks();

        int visibleCount = computeVisibleBlockCount(elapsed);

        for (int i = 0; i < visibleCount; i++) {
            Block block = location.clone().add(SHAPE_OFFSETS.get(i)).getBlock();
            if (isTransparent(player, block) && !block.isLiquid())
                placedBlocks.add(new TempBlock(block, Material.WATER.createBlockData()));
        }
    }

    private List<Vector> getShapeForStage(int stage) {
        return switch (stage) {
            case 1 -> SHAPE_OFFSETS.subList(0, 1);
            case 2 -> SHAPE_OFFSETS.subList(0, stage2BlockCount);
            default -> SHAPE_OFFSETS;
        };
    }

    private void launch(int stage) {
        revertBlocks();

        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }

        flightShape = getShapeForStage(stage);

        switch (stage) {
            case 1 -> {
                effectiveDamage = stage1Damage;
                effectiveRange = stage1Range;
                effectiveSpeed = stage1Speed;
                effectiveKnockback = stage1Knockback;
                effectiveSplash = false;
                effectiveSplashRadius = 0.0;
                effectiveSplashDamage = 0.0;
                effectivePierce = false;
                effectiveMaxPierce = 0;
                effectiveCollisionRadius = stage1CollisionRadius;
            }
            case 2 -> {
                effectiveDamage = stage2Damage;
                effectiveRange = stage2Range;
                effectiveSpeed = stage2Speed;
                effectiveKnockback = stage2Knockback;
                effectiveSplash = stage2Splash;
                effectiveSplashRadius = stage2SplashRadius;
                effectiveSplashDamage = stage2SplashDamage;
                effectivePierce = false;
                effectiveMaxPierce = 0;
                effectiveCollisionRadius = stage2CollisionRadius;
            }
            default -> {
                effectiveDamage = stage3Damage;
                effectiveRange = stage3Range;
                effectiveSpeed = stage3Speed;
                effectiveKnockback = stage3Knockback;
                effectiveSplash = stage3Splash;
                effectiveSplashRadius = stage3SplashRadius;
                effectiveSplashDamage = stage3SplashDamage;
                effectivePierce = stage3Piercing;
                effectiveMaxPierce = stage3MaxPierce;
                effectiveCollisionRadius = stage3CollisionRadius;
            }
        }

        direction = player.getEyeLocation().getDirection().clone().normalize();
        travelled = 0;
        phase = Phase.LAUNCHED;

        playLaunchEffect(stage);
        drawBlocks(flightShape);
    }

    private void progressLaunched() {
        revertBlocks();

        if (controllable) {
            direction = player.getEyeLocation().getDirection().clone().normalize();
        }

        location.add(direction.clone().multiply(effectiveSpeed));
        travelled += effectiveSpeed;

        Block leadingEdge = location.clone().add(direction).getBlock();
        if (!leadingEdge.isLiquid() && !isTransparent(player, leadingEdge)) {
            impactEffect(effectiveSplash);
            remove();
            return;
        }

        if (RegionProtection.isRegionProtected(this, location)) {
            remove();
            return;
        }

        drawBlocks(flightShape);
        updateTrail();
        handleCollision();

        if (travelled >= effectiveRange) {
            remove();
        }
    }

    private Location getFormLocation() {
        Vector dir = player.getEyeLocation().getDirection().clone().normalize();
        return player.getEyeLocation().add(dir.multiply(formDistance));
    }

    private Location getBallCenter() {
        if (location == null) return player.getLocation();
        return location.getBlock().getLocation().add(0.5, 0.5, 0.5);
    }

    private void drawBlocks(List<Vector> shape) {
        for (Vector offset : shape) {
            Block block = location.clone().add(offset).getBlock();
            if (isTransparent(player, block) && !block.isLiquid()) {
                placedBlocks.add(new TempBlock(block, Material.WATER.createBlockData()));
            }
        }
    }

    private void revertBlocks() {
        for (TempBlock tempBlock : placedBlocks) tempBlock.revertBlock();
        placedBlocks.clear();
    }

    private void updateTrail() {
        for (TempBlock tempBlock : trailBlocks) tempBlock.revertBlock();
        trailBlocks.clear();

        if (trailLength <= 0) return;

        Block currentCenterBlock = location.getBlock();
        if (trailHistory.peekFirst() == null || !trailHistory.peekFirst().getBlock().equals(currentCenterBlock)) {
            trailHistory.addFirst(location.clone());
            while (trailHistory.size() > trailLength + 1) {
                trailHistory.removeLast();
            }
        }

        Set<Block> occupied = new HashSet<>();
        for (TempBlock tempBlock : placedBlocks) occupied.add(tempBlock.getBlock());

        int level = 1;
        for (Location pastCenter : trailHistory) {
            if (pastCenter.getBlock().equals(currentCenterBlock)) continue;
            if (level > trailLength) break;

            for (Vector offset : flightShape) {
                Block block = pastCenter.clone().add(offset).getBlock();
                if (occupied.contains(block)) continue;

                if (isTransparent(player, block) && !block.isLiquid()) {
                    trailBlocks.add(new TempBlock(block, GeneralMethods.getWaterData(Math.min(level, 7)), this));
                    occupied.add(block);
                }
            }
            level++;
        }
    }

    private void handleCollision() {
        boolean hitAny = false;

        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(location, effectiveCollisionRadius)) {
            if (!(entity instanceof LivingEntity target) || entity.equals(player)) continue;
            if (piercedEntities.contains(target)) continue;
            if (RegionProtection.isRegionProtected(this, target.getLocation())) continue;
            if (entity instanceof Player && Commands.invincible.contains(entity.getName())) continue;

            DamageHandler.damageEntity(target, effectiveDamage, this);
            GeneralMethods.setVelocity(this, target, target.getVelocity().clone().add(direction.clone().multiply(effectiveKnockback)));
            piercedEntities.add(target);
            hitAny = true;
        }

        if (!hitAny) return;

        boolean pierceLimitReached = effectiveMaxPierce > 0 && piercedEntities.size() >= effectiveMaxPierce;

        if (!effectivePierce || pierceLimitReached) {
            impactEffect(effectiveSplash);
            remove();
        }
    }

    private void spawnFormingParticles() {
        if (location == null || location.getWorld() == null) return;

        Location center = getBallCenter();

        center.getWorld().spawnParticle(Particle.BUBBLE_POP, center, 3, 0.2, 0.2, 0.2, 0.02);

        double time = (System.currentTimeMillis() % 1500) / 1500.0 * Math.PI * 2;
        double radius = 1.1 + 0.1 * lastStage;

        for (int i = 0; i < 4; i++) {
            double angle = time + i * (Math.PI / 2);

            double x1 = Math.cos(angle) * radius;
            double z1 = Math.sin(angle) * radius;

            Location p1 = center.clone().add(x1, 0, z1);

            center.getWorld().spawnParticle(Particle.SPLASH, p1, 1, 0, 0, 0, 0);
        }
    }

    private void spawnStageTransitionEffect() {
        Location center = getBallCenter();
        center.getWorld().spawnParticle(Particle.SPLASH, center, 15, 0.35, 0.35, 0.35, 0.05);
        playWaterbendingSound(center);
    }

    private void spawnSourceStreamParticles() {
        if (sourceBlock == null || location == null) return;

        Location start = sourceBlock.getLocation().clone().add(0.5, 0.5, 0.5);
        Location end = getBallCenter();
        Vector toEnd = end.toVector().subtract(start.toVector());
        double distance = toEnd.length();

        if (distance < 0.5) return;

        Vector dir = toEnd.clone().normalize();
        Vector side = dir.clone().crossProduct(new Vector(0, 1, 0));
        if (side.lengthSquared() < 1.0E-4) {
            side = player.getLocation().getDirection().clone().crossProduct(new Vector(0, 1, 0));
        }
        side.normalize();

        Vector control = start.toVector().add(toEnd.clone().multiply(0.5))
                .add(side.multiply(2 * distance * streamCurveStrength));

        int steps = Math.max(4, (int) (distance / 0.6));
        double cycle = (System.currentTimeMillis() % 800) / 800.0;

        for (int i = 0; i < steps; i++) {
            double t = (i + cycle) / steps;
            if (t >= 1.0) t -= 1.0;

            Vector point = quadraticBezier(start.toVector(), control, end.toVector(), t);
            Location particleLoc = new Location(start.getWorld(), point.getX(), point.getY(), point.getZ());
            particleLoc.getWorld().spawnParticle(Particle.RAIN, particleLoc, 1, 0.03, 0.03, 0.03, 0);
        }
    }

    private Vector quadraticBezier(Vector p0, Vector p1, Vector p2, double t) {
        double u = 1 - t;
        return p0.clone().multiply(u * u)
                .add(p1.clone().multiply(2 * u * t))
                .add(p2.clone().multiply(t * t));
    }

    private void updateBossBar(long elapsed, int stage) {
        if (bossBar == null) return;

        double progress = Math.min(1.0, (double) elapsed / (double) stage3Duration);
        bossBar.setProgress(progress);

        switch (stage) {
            case 0 -> {
                bossBar.setTitle("WaterBall: Charge...");
                bossBar.setColor(BarColor.BLUE);
            }
            case 1 -> bossBar.setTitle("WaterBall: Stage 1");
            case 2 -> bossBar.setTitle("WaterBall: Stage 2");
            case 3 -> {
                bossBar.setTitle("WaterBall: Final stage");
                bossBar.setColor(BarColor.GREEN);
            }
        }
    }

    private void playLaunchEffect(int stage) {
        Location center = getBallCenter();
        if (center.getWorld() == null) return;

        switch (stage) {
            case 1 -> {
                center.getWorld().spawnParticle(Particle.SPLASH, center, 12, 0.2, 0.2, 0.2, 0.1);
                center.getWorld().playSound(center, Sound.ENTITY_PLAYER_SPLASH, 0.8f, 1.3f);
            }
            case 2 -> {
                center.getWorld().spawnParticle(Particle.SPLASH, center, 25, 0.35, 0.35, 0.35, 0.15);
                center.getWorld().spawnParticle(Particle.BUBBLE, center, 10, 0.2, 0.2, 0.2, 0.05);

                center.getWorld().playSound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.2f, 0.9f);
                center.getWorld().playSound(center, Sound.ITEM_BUCKET_EMPTY, 1.0f, 0.8f);
            }
            case 3 -> {
                center.getWorld().spawnParticle(Particle.SPLASH, center, 50, 0.5, 0.5, 0.5, 0.25);
                center.getWorld().spawnParticle(Particle.BUBBLE_POP, center, 15, 0.4, 0.4, 0.4, 0.08);

                Vector push = direction != null ? direction : player.getEyeLocation().getDirection();
                center.getWorld().spawnParticle(Particle.FALLING_WATER, center.clone().add(push), 20, 0.3, 0.3, 0.3, 0.2);

                center.getWorld().playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.4f, 1.6f);
                center.getWorld().playSound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.0f, 0.6f);
            }
        }
    }

    private void impactEffect(boolean big) {
        if (location == null || location.getWorld() == null) return;

        int count = big ? 25 : 8;
        double spread = big ? 0.4 : 0.2;

        location.getWorld().spawnParticle(Particle.SPLASH, location, count, spread, spread, spread, 0.08);
        location.getWorld().spawnParticle(Particle.BUBBLE_POP, location, count / 2, spread, spread, spread, 0.05);

        playWaterbendingSound(location);

        if (big)
            for (Entity entity : GeneralMethods.getEntitiesAroundPoint(location, effectiveSplashRadius)) {
                if (!(entity instanceof LivingEntity target) || entity.equals(player)) continue;
                if (RegionProtection.isRegionProtected(this, target.getLocation())) continue;
                if (entity instanceof Player && Commands.invincible.contains(entity.getName())) continue;

                DamageHandler.damageEntity(target, effectiveSplashDamage, this);

                Vector knockback = target.getLocation().toVector().subtract(location.toVector()).normalize().multiply(effectiveKnockback * 0.3);

                if (Double.isNaN(knockback.getX())) knockback = new Vector(0, 0.1, 0);

                GeneralMethods.setVelocity(this, target, target.getVelocity().add(knockback));
            }
    }

    private void playAbortEffect() {
        Location center = getBallCenter();

        if (center.getWorld() == null) return;

        center.getWorld().spawnParticle(Particle.FALLING_WATER, center, 15, 0.3, 0.4, 0.3, 0.05);
        center.getWorld().spawnParticle(Particle.SPLASH, center, 8, 0.2, 0.1, 0.2, 0.02);
        center.getWorld().playSound(center, Sound.BLOCK_WATER_AMBIENT, 0.8f, 1.2f);
    }

    @Override
    public void remove() {
        super.remove();
        revertBlocks();

        for (TempBlock tempBlock : trailBlocks) tempBlock.revertBlock();
        trailBlocks.clear();

        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }

        if (bPlayer != null && phase != Phase.SELECTED) bPlayer.addCooldown(this);
        if (sourceBlock != null) new WaterReturn(player, sourceBlock);
    }

    @Override
    public String getInstructions() {
        return KorriumAbilityMeta.super.getInstructions();
    }

    @Override
    public String getDescription() {
        return KorriumAbilityMeta.super.getDescription();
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
        return "WaterBall";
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
        return Korrium.dev;
    }

    @Override
    public String getVersion() {
        return Korrium.version;
    }
}
