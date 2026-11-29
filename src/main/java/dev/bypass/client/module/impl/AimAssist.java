package dev.bypass.client.module.impl;

import dev.bypass.client.module.Module;
import dev.bypass.client.setting.BooleanSetting;
import dev.bypass.client.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class AimAssist extends Module {
    // Defaults are starting values for smooth tracking. They are uncalibrated and untested in-game.
    public final NumberSetting maxSpeed = new NumberSetting("max_speed", "Max speed (deg/s)", 30, 720, 5, 240);
    public final NumberSetting smoothing = new NumberSetting("smoothing", "Smoothing time (s)", 0.05, 0.60, 0.01, 0.18);
    public final NumberSetting fov = new NumberSetting("fov", "FOV radius (deg)", 5, 180, 1, 70);
    public final NumberSetting range = new NumberSetting("range", "Range (blocks)", 1, 12, 0.1, 6.0);
    public final NumberSetting aimHeight = new NumberSetting("aim_height", "Aim height (0 feet - 1 head)", 0, 1, 0.05, 0.60);
    public final NumberSetting prediction = new NumberSetting("prediction", "Prediction (ms)", 0, 300, 5, 0);
    public final NumberSetting vertical = new NumberSetting("vertical", "Vertical strength", 0, 1, 0.05, 1.0);
    public final BooleanSetting feedForward = new BooleanSetting("feed_forward", "Tracking feed-forward", true);
    public final BooleanSetting visibleOnly = new BooleanSetting("visible_only", "Visible targets only", true);
    public final BooleanSetting ignoreTeammates = new BooleanSetting("ignore_teammates", "Ignore teammates", true);
    public final BooleanSetting onlyWhileAttacking = new BooleanSetting("only_attacking", "Only while attack key held", false);
    public final BooleanSetting mouseStep = new BooleanSetting("mouse_step", "Mouse-step quantization", true);

    private static final double DEG_PER_CURSOR_UNIT = 0.15; // Entity.changeLookDirection multiplier
    private static final double FF_FILTER_SECONDS = 0.08;
    private static final double STICKY_FOV_FACTOR = 1.25;

    private PlayerEntity target;
    private final double[] vel = new double[2];      // [yaw, pitch] smoothing velocity, deg/s
    private final double[] acc = new double[2];      // sub-pixel remainder, deg
    private double prevDesiredYaw = Double.NaN, prevDesiredPitch = Double.NaN;
    private double ffYaw, ffPitch;                   // filtered desired-angle velocity, deg/s

    public AimAssist() {
        super("aim_assist", "Aim Assist", "Smoothly steers the camera toward the best target in FOV.");
        settings.add(maxSpeed);
        settings.add(smoothing);
        settings.add(fov);
        settings.add(range);
        settings.add(aimHeight);
        settings.add(prediction);
        settings.add(vertical);
        settings.add(feedForward);
        settings.add(visibleOnly);
        settings.add(ignoreTeammates);
        settings.add(onlyWhileAttacking);
        settings.add(mouseStep);
    }

    @Override
    protected void onDisable() {
        target = null;
        resetMotion();
    }

    // ---- target selection (20 Hz) -------------------------------------------------------------

    @Override
    public void onTick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (p == null || w == null) {
            target = null;
            resetMotion();
            return;
        }

        if (target != null && isValid(p, target)
                && angularDistance(p, aimPoint(target, 1.0f), 1.0f) <= fov.get() * STICKY_FOV_FACTOR) {
            return; // keep current target: prevents flicking between two nearby players
        }

        PlayerEntity best = null;
        double bestAngle = Double.MAX_VALUE;
        for (PlayerEntity e : w.getPlayers()) {
            if (!isValid(p, e)) continue;
            double a = angularDistance(p, aimPoint(e, 1.0f), 1.0f);
            if (a > fov.get() || a >= bestAngle) continue;
            bestAngle = a;
            best = e;
        }
        if (best != target) resetMotion();
        target = best;
    }

    private boolean isValid(ClientPlayerEntity p, PlayerEntity e) {
        if (e == p || e.isRemoved() || !e.isAlive() || e.isSpectator()) return false;
        if (ignoreTeammates.get() && p.isTeammate(e)) return false;
        if (distanceToBox(p.getEyePos(), e.getBoundingBox()) > range.get()) return false;
        return !visibleOnly.get() || p.canSee(e);
    }

    private static double distanceToBox(Vec3d point, Box b) {
        double dx = Math.max(Math.max(b.minX - point.x, 0.0), point.x - b.maxX);
        double dy = Math.max(Math.max(b.minY - point.y, 0.0), point.y - b.maxY);
        double dz = Math.max(Math.max(b.minZ - point.z, 0.0), point.z - b.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // ---- per-frame tracking -------------------------------------------------------------------

    @Override
    public void onFrame(MinecraftClient mc, double dt) {
        ClientPlayerEntity p = mc.player;
        if (p == null || target == null || !canRun(mc) || target.isRemoved() || !target.isAlive()) {
            resetMotion();
            return;
        }

        float td = mc.getTickDelta();
        Vec3d eye = p.getCameraPosVec(td);
        Vec3d aim = aimPoint(target, td);

        double predSeconds = prediction.get() / 1000.0;
        if (predSeconds > 0.0) {
            Vec3d relativeVelocity = velocityPerSecond(target).subtract(velocityPerSecond(p));
            aim = aim.add(relativeVelocity.multiply(predSeconds));
        }

        Vec3d d = aim.subtract(eye);
        double horizontal = Math.hypot(d.x, d.z);
        if (d.lengthSquared() < 1.0e-6) return;

        double desiredYaw = Math.toDegrees(Math.atan2(-d.x, d.z));
        double desiredPitch = -Math.toDegrees(Math.atan2(d.y, horizontal));
        double curYaw = p.getYaw(td);
        double curPitch = p.getPitch(td);

        double errYaw = MathHelper.wrapDegrees(desiredYaw - curYaw);
        double errPitch = desiredPitch - curPitch;
        if (Math.hypot(errYaw, errPitch) > fov.get() * STICKY_FOV_FACTOR) {
            resetMotion();
            return;
        }

        double smooth = Math.max(0.01, smoothing.get());
        double goalYaw = errYaw;
        double goalPitch = errPitch;
        if (feedForward.get()) {
            if (!Double.isNaN(prevDesiredYaw)) {
                double rawYaw = MathHelper.wrapDegrees(desiredYaw - prevDesiredYaw) / dt;
                double rawPitch = (desiredPitch - prevDesiredPitch) / dt;
                double alpha = 1.0 - Math.exp(-dt / FF_FILTER_SECONDS);
                ffYaw += (clamp(rawYaw, -maxSpeed.get(), maxSpeed.get()) - ffYaw) * alpha;
                ffPitch += (clamp(rawPitch, -maxSpeed.get(), maxSpeed.get()) - ffPitch) * alpha;
            }
            goalYaw += ffYaw * smooth;
            goalPitch += ffPitch * smooth;
        }
        prevDesiredYaw = desiredYaw;
        prevDesiredPitch = desiredPitch;

        double stepYaw = damp(0, goalYaw, dt);
        double stepPitch = damp(1, goalPitch * vertical.get(), dt);

        applyRotation(mc, p, stepYaw, stepPitch);
    }

    private boolean canRun(MinecraftClient mc) {
        if (mc.currentScreen != null) return false;
        if (!mc.isWindowFocused() || !mc.mouse.isCursorLocked()) return false;
        return !onlyWhileAttacking.get() || mc.options.attackKey.isPressed();
    }

    /** Critically damped smoothing with a speed cap; err is the remaining angle in degrees. Returns this frame's step. */
    private double damp(int axis, double err, double dt) {
        double smooth = Math.max(0.01, smoothing.get());
        double omega = 2.0 / smooth;
        double x = omega * dt;
        double e = 1.0 / (1.0 + x + 0.48 * x * x + 0.235 * x * x * x);
        double maxChange = maxSpeed.get() * smooth;
        double change = clamp(-err, -maxChange, maxChange);
        double tgt = -change;
        double temp = (vel[axis] + omega * change) * dt;
        vel[axis] = (vel[axis] - omega * temp) * e;
        double out = tgt + (change + temp) * e;
        if ((err > 0.0) == (out > err)) { // never overshoot the goal
            out = err;
            vel[axis] = 0.0;
        }
        return out;
    }

    private void applyRotation(MinecraftClient mc, ClientPlayerEntity p, double stepYaw, double stepPitch) {
        acc[0] += stepYaw;
        acc[1] += stepPitch;

        double outYaw, outPitch;
        if (mouseStep.get()) {
            double sens = mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
            double pixelDeg = sens * sens * sens * 8.0 * DEG_PER_CURSOR_UNIT;
            outYaw = (int) (acc[0] / pixelDeg) * pixelDeg;
            outPitch = (int) (acc[1] / pixelDeg) * pixelDeg;
        } else {
            outYaw = acc[0];
            outPitch = acc[1];
        }
        acc[0] -= outYaw;
        acc[1] -= outPitch;

        if (outYaw != 0.0 || outPitch != 0.0) {
            // Same path vanilla mouse input takes: updates yaw/pitch and prevYaw/prevPitch together.
            p.changeLookDirection(outYaw / DEG_PER_CURSOR_UNIT, outPitch / DEG_PER_CURSOR_UNIT);
        }
    }

    // ---- helpers ------------------------------------------------------------------------------

    private Vec3d aimPoint(PlayerEntity e, float td) {
        return e.getLerpedPos(td).add(0.0, e.getHeight() * aimHeight.get(), 0.0);
    }

    private double angularDistance(ClientPlayerEntity p, Vec3d point, float td) {
        Vec3d d = point.subtract(p.getCameraPosVec(td));
        double yaw = Math.toDegrees(Math.atan2(-d.x, d.z));
        double pitch = -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        return Math.hypot(MathHelper.wrapDegrees(yaw - p.getYaw(td)), pitch - p.getPitch(td));
    }

    /** World velocity in blocks/second from the last tick's position change. */
    private static Vec3d velocityPerSecond(net.minecraft.entity.Entity e) {
        return new Vec3d(e.getX() - e.prevX, e.getY() - e.prevY, e.getZ() - e.prevZ).multiply(20.0);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private void resetMotion() {
        vel[0] = vel[1] = 0.0;
        acc[0] = acc[1] = 0.0;
        prevDesiredYaw = prevDesiredPitch = Double.NaN;
        ffYaw = ffPitch = 0.0;
    }
}
