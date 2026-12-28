package com.brawler.lasttrain.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * Realistic GoPro / Bodycam / Hardcore Henry camera feel:
 * - Strafe & turn roll inertia
 * - Constant moving train rumble & rail joint jolts
 * - Punch recoil, impact shake, hit-stop micro-freeze
 * - Low-HP breathing sway, adrenaline FOV surge & lens blood splatters
 */
public class CameraEffects {
    private static float shakeIntensity = 0.0f;
    private static float pitchKick = 0.0f;
    private static float rollKick = 0.0f;
    private static float smoothRoll = 0.0f;
    private static float prevYaw = 0.0f;
    public static int hitStopTicks = 0;
    public static float lensBloodAlpha = 0.0f;
    private static float time = 0.0f;

    public static void addImpulse(float shake, float pitch, float roll, int hitStop, float bloodLens) {
        shakeIntensity = Math.min(2.5f, shakeIntensity + shake);
        pitchKick = MathHelper.clamp(pitchKick + pitch, -14.0f, 14.0f);
        rollKick = MathHelper.clamp(rollKick + roll, -12.0f, 12.0f);
        hitStopTicks = Math.max(hitStopTicks, hitStop);
        lensBloodAlpha = Math.min(1.0f, lensBloodAlpha + bloodLens);
    }

    public static void tick() {
        time += 0.05f;
        shakeIntensity *= 0.78f;
        pitchKick *= 0.75f;
        rollKick *= 0.76f;
        if (hitStopTicks > 0) hitStopTicks--;
        if (lensBloodAlpha > 0) lensBloodAlpha = Math.max(0.0f, lensBloodAlpha - 0.008f);
    }

    public static void applyToView(MatrixStack matrices, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        // 1. Strafe & mouse-turn bodycam roll inertia
        float strafeTilt = -client.player.sidewaysSpeed * 3.8f;
        float yawDelta = MathHelper.wrapDegrees(client.player.getYaw(tickDelta) - prevYaw);
        prevYaw = client.player.getYaw(tickDelta);
        float turnTilt = MathHelper.clamp(yawDelta * 0.18f, -4.5f, 4.5f);

        float targetRoll = strafeTilt + turnTilt;
        smoothRoll = MathHelper.lerp(0.18f, smoothRoll, targetRoll);

        // 2. Constant train rumble (scales with trainSpeed, stops at Rest Stops!)
        float rumble = ClientState.trainSpeed * 0.45f;
        float railJolt = (ClientState.trainSpeed > 0.2f && ((int) (time * 20) % 30 == 0)) ? 0.55f : 0.0f;
        float trainShakeX = (float) Math.sin(time * 26.0f) * (rumble * 0.4f + railJolt);
        float trainShakeY = (float) Math.cos(time * 34.0f) * (rumble * 0.35f + railJolt * 0.7f);

        // 3. Low HP breathing sway
        float hpRatio = client.player.getHealth() / Math.max(1.0f, client.player.getMaxHealth());
        float breathRoll = (hpRatio < 0.4f) ? (float) Math.sin(time * 3.5f) * 2.4f : (float) Math.sin(time * 1.8f) * 0.35f;

        // 4. Impact shake
        float randShakeX = (float) Math.sin(time * 75.0f) * shakeIntensity * 1.8f;
        float randShakeZ = (float) Math.cos(time * 62.0f) * shakeIntensity * 2.1f;

        float totalRoll = smoothRoll + rollKick + breathRoll + randShakeZ + trainShakeX;
        float totalPitch = pitchKick + randShakeX + trainShakeY;

        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(totalRoll));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(totalPitch));
    }

    public static double modifyFov(double baseFov) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return baseFov;
        double boost = 0.0;
        if (ClientState.isBeastMode()) boost += 6.5;
        if (!client.player.isOnGround() && client.player.getVelocity().length() > 0.35) boost += 5.0;
        if (ClientState.trainSpeed > 0.5f && client.player.isSprinting()) boost += 3.5;
        return baseFov + boost;
    }
}
