package client.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Adds a firework-style velocity push while gliding. At strength 1.0 each tick applies the same
 * per-tick formula a firework rocket uses. No framework dependency: call tick(mc) once per client
 * tick (end of tick) while enabled. Minecraft 1.20.1, Yarn mappings. Untuned defaults.
 */
public final class ElytraBooster {
    public double strength = 0.40;            // 1.0 = firework-strength push per tick
    public double speedCapBlocksPerTick = 2.0;
    public boolean onlyWhileForwardHeld = true;

    public void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.currentScreen != null || !p.isFallFlying()) return;
        if (onlyWhileForwardHeld && !mc.options.forwardKey.isPressed()) return;

        Vec3d v = p.getVelocity();
        Vec3d look = p.getRotationVector();
        Vec3d push = new Vec3d(
                look.x * 0.1 + (look.x * 1.5 - v.x) * 0.5,
                look.y * 0.1 + (look.y * 1.5 - v.y) * 0.5,
                look.z * 0.1 + (look.z * 1.5 - v.z) * 0.5).multiply(strength);

        Vec3d next = v.add(push);
        double nextSpeed = next.length();
        if (nextSpeed > speedCapBlocksPerTick) {
            if (v.length() >= speedCapBlocksPerTick) return;   // never slow the player down
            next = next.multiply(speedCapBlocksPerTick / nextSpeed);
        }
        if (!Double.isFinite(next.x) || !Double.isFinite(next.y) || !Double.isFinite(next.z)) return;
        p.setVelocity(next);
    }
}
