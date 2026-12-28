package com.brawler.lasttrain.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * Reworked v2 Realistic Camera:
 * - ZERO FOV distortion and ZERO roll/tilt jerking during jumping or falling!
 * - Smooth grounded train vibration & rail-clack rhythm (silences cleanly in mid-air & at rest stops)
 * - Crisp punch recoil, impact shake, hit-stop and lens blood splatters
 */
public class CameraEffects {
    private static float shakeIntensity = 0.0f;
    private static float pitchKick = 0.0f;
    private static float rollKick = 0.0f;
    private static float smoothRoll = 0.0f;
    private static float prevYaw = 0.0f;
    private static float smoothBeastFov = 0.0f;
    public static int hitStopTicks = 0;
    public static float lensBloodAlpha = 0.0f;
    private static float time = 0.0f;

    public static void addImpulse(float shake, float pitch, float roll, int hitStop, float bloodLens) {
        shakeIntensity = Math.min(2.0f, shakeIntensity + shake);
        pitchKick = MathHelper.clamp(pitchKick + pitch, -11.0f, 11.0f);
        rollKick = MathHelper.clamp(rollKick + roll, -9.0f, 9.0f);
        hitStopTicks = Math.max(hitStopTicks, hitStop);
        lensBloodAlpha = Math.min(1.0f, lensBloodAlpha + bloodLens);
    }

    public static void tick() {
        time += 0.05f;
        shakeIntensity *= 0.76f;
        pitchKick *= 0.74f;
        rollKick *= 0.74f;
        if (hitStopTicks > 0) hitStopTicks--;
        if (lensBloodAlpha > 0) lensBloodAlpha = Math.max(0.0f, lensBloodAlpha - 0.008f);
        float targetBeastFov = ClientState.isBeastMode() ? 4.0f : 0.0f;
        smoothBeastFov = MathHelper.lerp(0.1f, smoothBeastFov, targetBeastFov);
    }

    public static void applyToView(MatrixStack matrices, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        // Completely stabilize camera while jumping or falling!
        boolean grounded = client.player.isOnGround();
        float yawDelta = MathHelper.wrapDegrees(client.player.getYaw(tickDelta) - prevYaw);
        prevYaw = client.player.getYaw(tickDelta);

        float targetRoll = 0.0f;
        float trainShakeX = 0.0f;
        float trainShakeY = 0.0f;

        if (grounded) {
            float strafeTilt = -client.player.sidewaysSpeed * 2.4f;
            float turnTilt = MathHelper.clamp(yawDelta * 0.10f, -2.5f, 2.5f);
            targetRoll = strafeTilt + turnTilt;

            float rumble = ClientState.trainSpeed * 0.30f;
            float railJolt = (ClientState.trainSpeed > 0.25f && ((int) (time * 20) % 24 == 0)) ? 0.35f : 0.0f;
            trainShakeX = (float) Math.sin(time * 28.0f) * (rumble * 0.35f + railJolt);
            trainShakeY = (float) Math.cos(time * 36.0f) * (rumble * 0.28f + railJolt * 0.5f);
        }

        // Smooth decay to 0 while airborne so jumps/falls NEVER tilt the screen!
        smoothRoll = MathHelper.lerp(grounded ? 0.16f : 0.28f, smoothRoll, targetRoll);

        float randShakeX = (float) Math.sin(time * 70.0f) * shakeIntensity * 1.4f;
        float randShakeZ = (float) Math.cos(time * 58.0f) * shakeIntensity * 1.6f;

        float totalRoll = smoothRoll + rollKick + randShakeZ + trainShakeX;
        float totalPitch = pitchKick + randShakeX + trainShakeY;

        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(totalRoll));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(totalPitch));
    }

    public static double modifyFov(double baseFov) {
        // ZERO FOV change when jumping, falling, or sprinting — only gentle Beast Mode boost!
        return baseFov + smoothBeastFov;
    }
}
