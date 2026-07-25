package ru.foltinium.korrium.ability.airbending;

import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.AirAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.MainHand;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import ru.foltinium.korrium.Korrium;
import ru.foltinium.korrium.config.ConfigManager;

public class AirFist extends AirAbility implements AddonAbility {
    private static final String path = "Korrium.Air.AirFist.";

    private static String DESCRIPTION;
    private static String INSTRUCTIONS;

    private Boolean particlesInMainHand = null;

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.DAMAGE)
    private double damage;
    @Attribute(Attribute.SELF_PUSH)
    private double selfPush;
    @Attribute(Attribute.KNOCKBACK)
    private double knockback;
    @Attribute("KnockbackY")
    private double knockbackY;

    private int handParticleCount;
    private int hitParticleCount;

    private boolean nauseaEnabled;
    private int nauseaAmplifier;
    private int nauseaDuration;

    private boolean slownessEnabled;
    private int slownessAmplifier;
    private int slownessDuration;

    public AirFist(Player player) {
        super(player);

        if (!bPlayer.canBend(this) || hasAbility(player, AirFist.class)) return;

        setFields();
        start();

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_CHARGE, 1.0f, 0.6f);
    }

    public static void initTexts(FileConfiguration config) {
        DESCRIPTION = config.getString(path + "Description");
        INSTRUCTIONS = config.getString(path + "Instructions");
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.getConfig();

        cooldown = config.getLong(path + "Cooldown");
        damage = config.getDouble(path + "Damage");
        selfPush = config.getDouble(path + "SelfPush");
        knockback = config.getDouble(path + "Knockback");
        knockbackY = config.getDouble(path + "KnockbackY");

        handParticleCount = config.getInt(path + "Particles.HandCount");
        hitParticleCount = config.getInt(path + "Particles.HitCount");

        nauseaEnabled = config.getBoolean(path + "Effects.Nausea.Enabled");
        nauseaAmplifier = config.getInt(path + "Effects.Nausea.Amplifier");
        nauseaDuration = config.getInt(path + "Effects.Nausea.Duration");

        slownessEnabled = config.getBoolean(path + "Effects.Slowness.Enabled");
        slownessAmplifier = config.getInt(path + "Effects.Slowness.Amplifier");
        slownessDuration = config.getInt(path + "Effects.Slowness.Duration");
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline() || !bPlayer.canBend(this)) {
            remove();
            return;
        }

        Location hand = getRightHandPos().toVector().add(player.getEyeLocation().getDirection().clone().multiply(.75)).toLocation(player.getWorld());
        playAirbendingParticles(hand, handParticleCount, 0, 0, 0);
    }

    public Location getRightHandPos() {
        return (player.getMainHand() == MainHand.RIGHT == ((particlesInMainHand == null) || particlesInMainHand) ?
                GeneralMethods.getRightSide(player.getLocation(), .55) :
                GeneralMethods.getLeftSide(player.getLocation(), .55)).add(0, 1.2, 0);
    }

    public static void swapHands(Player player) {
        AirFist airFist = getAbility(player, AirFist.class);

        if (airFist == null) return;

        boolean currentlyMainHand = airFist.particlesInMainHand == null || airFist.particlesInMainHand;
        airFist.particlesInMainHand = !currentlyMainHand;
    }

    public void punch(LivingEntity target) {
        remove();

        DamageHandler.damageEntity(target, damage, this);

        Vector direction = player.getEyeLocation().getDirection().normalize();
        Vector knockbackVector = direction.clone().multiply(knockback);
        knockbackVector.setY(knockbackY);
        GeneralMethods.setVelocity(this, target, knockbackVector);

        if (selfPush > 0) GeneralMethods.setVelocity(this, player, direction.clone().multiply(-selfPush));
        if (nauseaEnabled) target.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, nauseaDuration, nauseaAmplifier, false, false));
        if (slownessEnabled) target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slownessDuration, slownessAmplifier, false, false));

        playAirbendingParticles(target.getLocation().add(0, 1, 0), hitParticleCount, 0.3, 0.5, 0.3);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_BREEZE_CHARGE, 1.0f, 1.8f);

        bPlayer.addCooldown(this);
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
        return "AirFist";
    }

    @Override
    public Location getLocation() {
        return player.getEyeLocation();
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
