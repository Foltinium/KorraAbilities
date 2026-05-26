package ru.foltinium.korraabilities.abilities;

import com.projectkorra.projectkorra.ability.FireAbility;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

public class TestAbility extends FireAbility {
    private long startTime = System.currentTimeMillis();

    public TestAbility(Player player) {
        super(player);
        if (this.bPlayer.canBend(this)) {
            this.start();
        }
    }

    public void progress() {
        this.player.getWorld().spawnParticle(Particle.FLAME, this.player.getEyeLocation(), 5, 0.2, 0.2, 0.2);
        if (System.currentTimeMillis() > this.startTime + 3000L) {
            this.remove();
        }
    }

    public boolean isSneakAbility() {
        return false;
    }

    public boolean isHarmlessAbility() {
        return true;
    }

    public long getCooldown() {
        return 3000L;
    }

    public String getName() {
        return "TestAbility";
    }

    public Location getLocation() {
        return this.player.getLocation();
    }
}
