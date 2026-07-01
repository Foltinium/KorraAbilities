package ru.foltinium.korrium.ability.airbending;

import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.AirAbility;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import ru.foltinium.korrium.Korrium;
import ru.foltinium.korrium.config.ConfigManager;

public class UpStream extends AirAbility implements AddonAbility {
    private static final double FALLING_VELOCITY_THRESHOLD = -0.05;
    private static final double HEIGHT_BUFFER = 0.5;
    private static final double MAX_VELOCITY_MULTIPLIER = 3.0;
    private static final int VELOCITY_SEARCH_ITERATIONS = 50;
    private static final double GRAVITY = 0.08;
    private static final double AIR_DRAG_FACTOR = 0.98;
    private static final double CHARGE_TARGET_HEIGHT_OFFSET = 0.5;
    private static final double CHARGE_PARTICLE_Y_OFFSET = 0.2;
    private static final double FLIGHT_PARTICLE_Y_OFFSET = -0.2;
    private static final double FLIGHT_PARTICLE_UPWARD_BIAS = 1.0;
    private static final double MIN_PULL_DISTANCE_SQUARED = 0.05;
    private static final double GROUND_CHECK_RADIUS = 0.3;
    private static final double GROUND_CHECK_Y_OFFSET = -0.01;

    private static String DESCRIPTION;
    private static String INSTRUCTIONS;

    private long cooldown;
    private long chargeDuration;
    private double launchHeight;
    private boolean pullEntities;
    private double pullRadius;
    private double pullStrength;
    private double pullVerticalLift;
    private boolean onlyOnGround;
    private boolean applySlowFalling;
    private int slowFallingDuration;
    private int slowFallingAmplifier;

    private int chargeParticleCount;
    private double chargeParticleSpeed;
    private double chargeParticleRandomness;

    private int flightParticleCount;
    private double flightParticleSpeed;
    private double flightParticleRadius;
    private double flightParticleRandomness;

    private long chargeStartTime;
    private long flightStartTime;
    private long flightSafetyTimeout;
    private Location launchLocation;
    private boolean launched;

    public UpStream(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) return;

        setFields();

        if (onlyOnGround && isAirborne()) return;

        chargeStartTime = System.currentTimeMillis();
        launchLocation = player.getLocation().clone();

        start();
    }

    public static void initTexts(FileConfiguration config) {
        DESCRIPTION = config.getString("Korrium.Air.UpStream.Description");
        INSTRUCTIONS = config.getString("Korrium.Air.UpStream.Instructions");
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.getConfig();

        cooldown = config.getLong("Korrium.Air.UpStream.Cooldown");
        chargeDuration = config.getLong("Korrium.Air.UpStream.ChargeDuration");
        launchHeight = config.getDouble("Korrium.Air.UpStream.LaunchHeight");
        pullEntities = config.getBoolean("Korrium.Air.UpStream.PullEntities");
        pullRadius = config.getDouble("Korrium.Air.UpStream.PullRadius");
        pullStrength = config.getDouble("Korrium.Air.UpStream.PullStrength");
        pullVerticalLift = config.getDouble("Korrium.Air.UpStream.PullVerticalLift");
        onlyOnGround = config.getBoolean("Korrium.Air.UpStream.OnlyOnGround");
        applySlowFalling = config.getBoolean("Korrium.Air.UpStream.ApplySlowFalling");
        slowFallingDuration = config.getInt("Korrium.Air.UpStream.SlowFallingDuration");
        slowFallingAmplifier = config.getInt("Korrium.Air.UpStream.SlowFallingAmplifier");
        flightSafetyTimeout = config.getLong("Korrium.Air.UpStream.FlightSafetyTimeout");

        chargeParticleCount = config.getInt("Korrium.Air.UpStream.ChargeParticleCount");
        chargeParticleSpeed = config.getDouble("Korrium.Air.UpStream.ChargeParticleSpeed");
        chargeParticleRandomness = config.getDouble("Korrium.Air.UpStream.ChargeParticleRandomness");

        flightParticleCount = config.getInt("Korrium.Air.UpStream.FlightParticleCount");
        flightParticleSpeed = config.getDouble("Korrium.Air.UpStream.FlightParticleSpeed");
        flightParticleRadius = config.getDouble("Korrium.Air.UpStream.FlightParticleRadius");
        flightParticleRandomness = config.getDouble("Korrium.Air.UpStream.FlightParticleRandomness");
    }

    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead()) {
            remove();
            return;
        }

        if (!launched) {
            if (!player.isSneaking()) {
                remove();
                return;
            }

            if (onlyOnGround && isAirborne()) {
                remove();
                return;
            }

            playChargeAnimation();

            if (System.currentTimeMillis() - chargeStartTime >= chargeDuration) activateUpStream();
        } else {
            playFlightAnimation();

            boolean isFalling = player.getVelocity().getY() < FALLING_VELOCITY_THRESHOLD;
            boolean isTimeoutReached = System.currentTimeMillis() - flightStartTime >= flightSafetyTimeout;

            if (isFalling || isTimeoutReached) {
                if (applySlowFalling)
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, slowFallingDuration, slowFallingAmplifier, true, false));

                remove();
            }
        }
    }

    private void activateUpStream() {
        launched = true;
        flightStartTime = System.currentTimeMillis();
        bPlayer.addCooldown(this);
        double targetLaunchHeight = launchHeight + HEIGHT_BUFFER;
        double velocityY = calculateLaunchVelocity(targetLaunchHeight);
        player.setVelocity(new Vector(0, velocityY, 0));
        launchLocation.getWorld().playSound(launchLocation, Sound.ENTITY_GHAST_SHOOT, 1.5F, 0.6F);
        launchLocation.getWorld().playSound(launchLocation, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.0F, 1.1F);

        if (pullEntities) pullEntitiesAroundLaunchLocation();
    }

    private double calculateLaunchVelocity(double targetHeight) {
        double minVelocity = 0;
        double maxVelocity = targetHeight * MAX_VELOCITY_MULTIPLIER;

        for (int i = 0; i < VELOCITY_SEARCH_ITERATIONS; i++) {
            double midVelocity = minVelocity + (maxVelocity - minVelocity) / 2;

            double currentSimVelocity = midVelocity;
            double reachedHeight = 0;

            while (currentSimVelocity > 0) {
                reachedHeight += currentSimVelocity;
                currentSimVelocity = (currentSimVelocity - GRAVITY) * AIR_DRAG_FACTOR;
            }

            if (reachedHeight < targetHeight) minVelocity = midVelocity;
            else maxVelocity = midVelocity;
        }

        return minVelocity;
    }

    private void playChargeAnimation() {
        Location playerLocation = player.getLocation();
        playAirbendingSound(playerLocation);
        Location targetLocation = playerLocation.clone().add(0, CHARGE_TARGET_HEIGHT_OFFSET, 0);

        for (int i = 0; i < chargeParticleCount; i++) {
            double angle = Math.random() * Math.PI * 2;
            double radius = Math.random() * pullRadius;
            Location pLocation = playerLocation.clone().add(Math.cos(angle) * radius, CHARGE_PARTICLE_Y_OFFSET, Math.sin(angle) * radius);
            Vector directionToPlayer = targetLocation.toVector().subtract(pLocation.toVector());

            if (directionToPlayer.lengthSquared() > 0) {
                directionToPlayer.normalize();
            }

            if (chargeParticleRandomness > 0) {
                directionToPlayer.add(new Vector(
                        (Math.random() - 0.5) * chargeParticleRandomness,
                        (Math.random() - 0.5) * chargeParticleRandomness,
                        (Math.random() - 0.5) * chargeParticleRandomness
                ));
            }

            pLocation.getWorld().spawnParticle(
                    org.bukkit.Particle.CLOUD,
                    pLocation,
                    0,
                    directionToPlayer.getX(),
                    directionToPlayer.getY(),
                    directionToPlayer.getZ(),
                    chargeParticleSpeed
            );
        }
    }

    private void playFlightAnimation() {
        Location playerLoc = player.getLocation();

        for (int i = 0; i < flightParticleCount; i++) {
            double angle = Math.random() * Math.PI * 2;
            double radius = Math.random() * flightParticleRadius;
            Location pLoc = playerLoc.clone().add(Math.cos(angle) * radius, FLIGHT_PARTICLE_Y_OFFSET, Math.sin(angle) * radius);
            Vector flightDirection = new Vector(
                    (Math.random() - 0.5) * flightParticleRandomness,
                    FLIGHT_PARTICLE_UPWARD_BIAS,
                    (Math.random() - 0.5) * flightParticleRandomness
            ).normalize();
            pLoc.getWorld().spawnParticle(
                    org.bukkit.Particle.CLOUD,
                    pLoc,
                    0,
                    flightDirection.getX(),
                    flightDirection.getY(),
                    flightDirection.getZ(),
                    flightParticleSpeed
            );
        }
    }

    private void pullEntitiesAroundLaunchLocation() {
        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(launchLocation, pullRadius)) {
            if (entity.getUniqueId().equals(player.getUniqueId())) continue;
            if (!(entity instanceof LivingEntity)) continue;

            Vector pullVector = launchLocation.toVector().subtract(entity.getLocation().toVector());
            pullVector.setY(0);

            if (pullVector.lengthSquared() > MIN_PULL_DISTANCE_SQUARED) {
                pullVector.normalize().multiply(pullStrength);
                pullVector.setY(pullVerticalLift);
                entity.setVelocity(pullVector);
            }
        }
    }

    private boolean isAirborne() {
        Location loc = player.getLocation();

        double[] xOffsets = {0, -GROUND_CHECK_RADIUS, GROUND_CHECK_RADIUS, 0, 0};
        double[] zOffsets = {0, 0, 0, -GROUND_CHECK_RADIUS, GROUND_CHECK_RADIUS};

        for (int i = 0; i < xOffsets.length; i++) {
            Location checkLocation = loc.clone().add(xOffsets[i], GROUND_CHECK_Y_OFFSET, zOffsets[i]);

            if (GeneralMethods.isSolid(checkLocation.getBlock())) return false;
        }

        return true;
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
        return true;
    }

    @Override
    public long getCooldown() {
        return cooldown;
    }

    @Override
    public String getName() {
        return "UpStream";
    }

    @Override
    public Location getLocation() {
        return player.getLocation();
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
