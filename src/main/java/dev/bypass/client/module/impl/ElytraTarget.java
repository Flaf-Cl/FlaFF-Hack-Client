package client.modules;

import net.minecraft.entity.player.PlayerEntity;

/**
 * Target rules for gliding players. No framework dependency: the host client maps its own
 * settings onto the public fields and calls the three query methods from its targeting code.
 * Minecraft 1.20.1, Yarn mappings.
 */
public final class ElytraTarget {
    public boolean enabled = false;
    public boolean onlyGliding = false;       // reject targets that are not gliding
    public boolean preferGliding = true;      // rank gliding targets first
    public double preferBonusDeg = 20.0;      // degrees subtracted from a gliding target's angle when ranking
    public double extraLeadMs = 40.0;         // added to the aim prediction time for a gliding target

    /** False when the target must be rejected because it is not gliding. */
    public boolean allows(PlayerEntity e) {
        return !enabled || !onlyGliding || e.isFallFlying();
    }

    /** Degrees to subtract from this target's angle when picking the best target. */
    public double preferenceBonus(PlayerEntity e) {
        return enabled && preferGliding && e.isFallFlying() ? preferBonusDeg : 0.0;
    }

    /** Milliseconds to add to the aim prediction for this target. */
    public double extraLeadMs(PlayerEntity e) {
        return enabled && e != null && e.isFallFlying() ? extraLeadMs : 0.0;
    }
}
