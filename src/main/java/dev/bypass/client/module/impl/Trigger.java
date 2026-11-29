package client.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.SwordItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Attacks the player under the crosshair after a randomized reaction delay and a charged cooldown.
 * No framework dependency: call tick(mc) once per client tick while enabled, and reset() when the
 * feature is switched off. Minecraft 1.20.1, Yarn mappings. Untuned defaults.
 */
public final class Trigger {
    public double minDelayMs = 60.0;
    public double maxDelayMs = 120.0;
    public double minCharge = 0.90;           // attack cooldown progress required, 0..1
    public boolean weaponOnly = false;        // only with a sword or axe in the main hand
    public boolean ignoreTeammates = true;
    public ElytraTarget elytraTarget;         // optional: when set, its allows() filter is applied

    private int lockedId = -1;
    private long lockedSinceNanos;
    private long delayNanos;

    public void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || mc.interactionManager == null) {
            reset();
            return;
        }
        if (mc.currentScreen != null || !mc.isWindowFocused() || !mc.mouse.isCursorLocked()
                || p.isUsingItem() || p.isSpectator()) {
            reset();
            return;
        }
        if (weaponOnly) {
            var item = p.getMainHandStack().getItem();
            if (!(item instanceof SwordItem) && !(item instanceof AxeItem)) {
                reset();
                return;
            }
        }

        HitResult hit = mc.crosshairTarget;
        if (!(hit instanceof EntityHitResult entityHit)) {
            reset();
            return;
        }
        Entity e = entityHit.getEntity();
        if (!(e instanceof PlayerEntity target) || !isValid(p, target)) {
            reset();
            return;
        }

        long now = System.nanoTime();
        if (target.getId() != lockedId) {
            lockedId = target.getId();
            lockedSinceNanos = now;
            delayNanos = randomDelayNanos();
        }
        if (now - lockedSinceNanos < delayNanos) return;
        if (p.getAttackCooldownProgress(0.5f) < minCharge) return;

        mc.interactionManager.attackEntity(p, target);
        p.swingHand(Hand.MAIN_HAND);

        lockedSinceNanos = now;               // wait a fresh reaction delay before the next hit
        delayNanos = randomDelayNanos();
    }

    public void reset() {
        lockedId = -1;
        lockedSinceNanos = 0L;
        delayNanos = 0L;
    }

    private boolean isValid(ClientPlayerEntity p, PlayerEntity target) {
        if (target == p || target.isRemoved() || !target.isAlive() || target.isSpectator()) return false;
        if (ignoreTeammates && p.isTeammate(target)) return false;
        return elytraTarget == null || elytraTarget.allows(target);
    }

    private long randomDelayNanos() {
        double lo = Math.min(minDelayMs, maxDelayMs);
        double hi = Math.max(minDelayMs, maxDelayMs);
        double ms = lo + ThreadLocalRandom.current().nextDouble() * (hi - lo);
        return (long) (ms * 1.0e6);
    }
}
