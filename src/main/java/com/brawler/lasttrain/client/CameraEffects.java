package com.brawler.lasttrain.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * v3 CameraEffects:
 * - ZERO FOV or tilt distortion when jumping or falling!
 * - Smoothly ZOOMS OUT camera FOV (+19 deg) during 3D Mask inspect & equip so the hands never block the screen!
 * - Adds subtle balance-lean tilt during Phase 1 of the Vehicle Hijack QTE!
 */
public class CameraEffects {
    private static float shakeIntensity = 0.0f;
    private static float pitchKick = 0.0f;
    private static float rollKick = 0.0f;
    private static float smoothRoll = 0.0f;
    private static float prevYaw = 0.0f;
    private static float smoothBeastFov = 0.0f;
    private static float smoothMaskFov = 0.0f;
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
        smoothBeastFov = MathHelper.lerp(0.10f, smoothBeastFov, targetBeastFov);

        // Smooth camera ZOOM OUT (+19 deg FOV) while inspecting/putting on 3D Mask!
        float targetMaskFov = (ClientState.maskAnimTicks > 4) ? 19.0f : 0.0f;
        smoothMaskFov = MathHelper.lerp(0.16f, smoothMaskFov, targetMaskFov);
    }

    public static void applyToView(MatrixStack matrices, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        boolean grounded = client.player.isOnGround();
        float yawDelta = MathHelper.wrapDegrees(client.player.getYaw(tickDelta) - prevYaw);
        prevYaw = client.player.getYaw(tickDelta);

        float targetRoll = 0.0f;
        float trainShakeX = 0.0f;
        float trainShakeY = 0.0f;

        if (ClientState.hijackActive && ClientState.hijackPhase == 1) {
            // Visual lean feedback while balancing on top of a speeding bike/car!
            targetRoll = ClientState.hijackBalancePos * 10.0f;
        } else if (grounded) {
            float strafeTilt = -client.player.sidewaysSpeed * 2.2f;
            float turnTilt = MathHelper.clamp(yawDelta * 0.09f, -2.2f, 2.2f);
            targetRoll = strafeTilt + turnTilt;

            float rumble = ClientState.trainSpeed * 0.28f;
            float railJolt = (ClientState.trainSpeed > 0.25f && ((int) (time * 20) % 24 == 0)) ? 0.32f : 0.0f;
            trainShakeX = (float) Math.sin(time * 28.0f) * (rumble * 0.32f + railJolt);
            trainShakeY = (float) Math.cos(time * 36.0f) * (rumble * 0.26f + railJolt * 0.45f);
        }

        smoothRoll = MathHelper.lerp((grounded || ClientState.hijackActive) ? 0.16f : 0.30f, smoothRoll, targetRoll);

        float randShakeX = (float) Math.sin(time * 70.0f) * shakeIntensity * 1.35f;
        float randShakeZ = (float) Math.cos(time * 58.0f) * shakeIntensity * 1.55f;

        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(smoothRoll + rollKick + randShakeZ + trainShakeX));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitchKick + randShakeX + trainShakeY));
    }

    public static double modifyFov(double baseFov) {
        // ZERO jump/fall FOV wobble; smooth zoom-out during 3D Mask inspect/equip!
        return baseFov + smoothBeastFov + smoothMaskFov;
    }
}
