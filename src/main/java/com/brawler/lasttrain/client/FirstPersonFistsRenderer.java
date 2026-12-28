package com.brawler.lasttrain.client;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.combat.FistWrapType;
import com.brawler.lasttrain.combat.MaskType;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * v3 First-Person 3D Anatomical Hands & Ultra-Detailed 3D Masks:
 * - During 3D Mask inspection/equip, camera FOV zooms out (+19 deg) AND mask is held cleanly
 *   at distance (-0.86f) with scaled-down hands gripping ONLY the bottom/outer straps so the
 *   entire detailed 3D mask is unobstructed in center frame!
 */
public class FirstPersonFistsRenderer {

    private static float smoothPunchCurve(float norm) {
        if (norm < 0.18f) {
            float p = norm / 0.18f;
            return -0.22f * (float) Math.sin(p * Math.PI * 0.5);
        } else if (norm < 0.46f) {
            float p = (norm - 0.18f) / 0.28f;
            float eased = 1.0f - (1.0f - p) * (1.0f - p) * (1.0f - p);
            return MathHelper.lerp(eased, -0.22f, 1.0f);
        } else {
            float p = (norm - 0.46f) / 0.54f;
            float eased = p * p * (3.0f - 2.0f * p);
            return 1.0f - eased;
        }
    }

    public static void renderBothFists(AbstractClientPlayerEntity player, float tickDelta,
                                       MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        float t = (player.age + tickDelta) * 0.12f;
        float bobX = (float) Math.sin(t) * 0.013f;
        float bobY = (float) Math.cos(t * 2.0f) * 0.016f;

        Identifier fistTex = new Identifier(LastTrainMod.MOD_ID,
                "textures/entity/fists_" + ClientState.fistWrap.id + (ClientState.knuckleBlood > 0.30f ? "_blood" : "") + ".png");

        if (ClientState.maskAnimTicks > 0) {
            renderMaskInspectAndEquip(tickDelta, matrices, consumers, fistTex, light);
            return;
        }

        float punchVal = 0.0f;
        if (ClientState.punchTicks > 0) {
            float norm = 1.0f - ((ClientState.punchTicks - tickDelta) / Math.max(1.0f, ClientState.punchDuration));
            punchVal = smoothPunchCurve(MathHelper.clamp(norm, 0.0f, 1.0f));
        }

        boolean leftPunch = (ClientState.comboIndex == 0 || ClientState.comboIndex == 2);
        boolean hook = (ClientState.comboIndex == 2);
        boolean uppercut = (ClientState.comboIndex == 3);
        boolean chains = (ClientState.fistWrap == FistWrapType.CHAIN_WRAPS);

        // LEFT HAND
        matrices.push();
        float lFwd = leftPunch ? punchVal * 0.62f : -Math.max(0.0f, punchVal) * 0.09f;
        float lUp = leftPunch ? punchVal * (hook ? 0.14f : 0.08f) : 0.0f;
        float lAcross = (leftPunch && hook) ? punchVal * 0.36f : (leftPunch ? punchVal * 0.14f : 0.0f);
        matrices.translate(-0.43f + bobX + lAcross, -0.36f + bobY + lUp, -0.68f - lFwd);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(26.0f - (leftPunch ? punchVal * 34.0f : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-18.0f + (leftPunch ? punchVal * 26.0f : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-20.0f + (leftPunch && hook ? punchVal * 52.0f : 0.0f)));
        drawAnatomicalArmAndFist(matrices, consumers, fistTex, light, true, chains);
        matrices.pop();

        // RIGHT HAND
        matrices.push();
        float rFwd = !leftPunch ? punchVal * (uppercut ? 0.52f : 0.66f) : -Math.max(0.0f, punchVal) * 0.09f;
        float rUp = !leftPunch ? punchVal * (uppercut ? 0.44f : 0.12f) : 0.0f;
        float rAcross = !leftPunch ? -punchVal * (uppercut ? 0.22f : 0.26f) : 0.0f;
        matrices.translate(0.45f - bobX + rAcross, -0.35f - bobY + rUp, -0.66f - rFwd);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-28.0f + (!leftPunch ? punchVal * 36.0f : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-16.0f + (!leftPunch ? punchVal * (uppercut ? 62.0f : 28.0f) : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(22.0f - (!leftPunch ? punchVal * 28.0f : 0.0f)));
        drawAnatomicalArmAndFist(matrices, consumers, fistTex, light, false, chains);
        matrices.pop();
    }

    private static void drawAnatomicalArmAndFist(MatrixStack matrices, VertexConsumerProvider consumers,
                                                 Identifier tex, int light, boolean isLeft, boolean withChains) {
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(tex));
        float side = isLeft ? 1.0f : -1.0f;

        drawBoxUV(matrices, vc, -0.095f, -0.095f, 0.34f, 0.095f, 0.095f, 0.62f, 0.0f, 0.72f, 0.48f, 1.0f, light);
        drawBoxUV(matrices, vc, -0.082f, -0.078f, 0.08f, 0.082f, 0.080f, 0.36f, 0.0f, 0.42f, 0.50f, 0.72f, light);
        drawBoxUV(matrices, vc, -0.088f, -0.082f, -0.02f, 0.088f, 0.084f, 0.11f, 0.50f, 0.42f, 1.0f, 0.72f, light);
        drawBoxUV(matrices, vc, -0.105f, -0.085f, -0.17f, 0.105f, 0.092f, 0.00f, 0.0f, 0.0f, 0.50f, 0.42f, light);

        for (int f = 0; f < 4; f++) {
            float fx1 = -0.102f + f * 0.052f;
            float fx2 = fx1 + 0.047f;
            float fyBoost = (f == 1 || f == 2) ? 0.012f : 0.0f;
            drawBoxUV(matrices, vc, fx1, -0.02f + fyBoost, -0.235f, fx2, 0.086f + fyBoost, -0.155f, 0.52f, 0.02f, 0.96f, 0.38f, light);
            drawBoxUV(matrices, vc, fx1 + 0.003f, -0.095f, -0.215f, fx2 - 0.003f, -0.012f + fyBoost, -0.145f, 0.52f, 0.02f, 0.96f, 0.38f, light);
        }

        matrices.push();
        matrices.translate(side * 0.092f, -0.035f, -0.145f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-side * 32.0f));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 22.0f));
        drawBoxUV(matrices, vc, -0.036f, -0.036f, -0.085f, 0.036f, 0.038f, 0.055f, 0.52f, 0.02f, 0.96f, 0.38f, light);
        matrices.pop();

        if (withChains) {
            drawBoxUV(matrices, vc, -0.114f, 0.01f, -0.246f, 0.114f, 0.072f, -0.162f, 0.52f, 0.74f, 0.98f, 0.98f, light);
        }
    }

    /**
     * Cinematic Wide-View 3D Mask Inspect & Pull-On:
     * Held further forward (-0.86f) while camera FOV pulls back (+19 deg),
     * hands lowered & widened to the outer edges so the mask is 100% clearly visible!
     */
    private static void renderMaskInspectAndEquip(float tickDelta, MatrixStack matrices,
                                                  VertexConsumerProvider consumers, Identifier fistTex, int light) {
        float progress = 1.0f - ((ClientState.maskAnimTicks - tickDelta) / (float) ClientState.MASK_ANIM_MAX);
        progress = MathHelper.clamp(progress, 0.0f, 1.0f);
        MaskType mask = (ClientState.activeMask == MaskType.NONE) ? MaskType.ROOSTER : ClientState.activeMask;
        Identifier maskTex = new Identifier(LastTrainMod.MOD_ID, "textures/entity/mask3d_" + mask.id + ".png");

        float posY, posZ, rotY, rotX;
        if (progress < 0.20f) {
            float p = progress / 0.20f;
            float ease = 1.0f - (1.0f - p) * (1.0f - p);
            posY = MathHelper.lerp(ease, -0.56f, 0.02f);
            posZ = MathHelper.lerp(ease, -0.78f, -0.88f);
            rotY = 0.0f;
            rotX = MathHelper.lerp(ease, 22.0f, -4.0f);
        } else if (progress < 0.74f) {
            float p = (progress - 0.20f) / 0.54f;
            posY = 0.02f + MathHelper.sin(p * (float) Math.PI * 2.0f) * 0.02f;
            posZ = -0.88f;
            rotY = MathHelper.sin(p * (float) Math.PI * 2.0f) * 44.0f;
            rotX = -4.0f + MathHelper.cos(p * (float) Math.PI * 2.0f) * 7.0f;
        } else {
            float p = (progress - 0.74f) / 0.26f;
            float ease = p * p * (3.0f - 2.0f * p);
            posY = MathHelper.lerp(ease, 0.02f, 0.01f);
            posZ = MathHelper.lerp(ease, -0.88f, -0.10f);
            rotY = MathHelper.lerp(ease, 0.0f, 180.0f);
            rotX = 0.0f;
        }

        matrices.push();
        matrices.translate(0.0f, posY, posZ);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rotY));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rotX));

        // Render the high-detail sculpted 3D Mask in full view
        drawSculptedMask3D(matrices, consumers, mask, maskTex, light);

        // Compact hands positioned LOWER & WIDER on the outer temples so they NEVER block the mask!
        matrices.push();
        matrices.translate(-0.27f, -0.18f, 0.14f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(26.0f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-34.0f));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-18.0f));
        matrices.scale(0.60f, 0.60f, 0.60f);
        drawAnatomicalArmAndFist(matrices, consumers, fistTex, light, true, false);
        matrices.pop();

        matrices.push();
        matrices.translate(0.27f, -0.18f, 0.14f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-26.0f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-34.0f));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(18.0f));
        matrices.scale(0.60f, 0.60f, 0.60f);
        drawAnatomicalArmAndFist(matrices, consumers, fistTex, light, false, false);
        matrices.pop();

        matrices.pop();
    }

    private static void drawSculptedMask3D(MatrixStack matrices, VertexConsumerProvider consumers,
                                          MaskType mask, Identifier tex, int light) {
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(tex));

        // Contoured 3D cranial shell: main faceplate + angled cheek plates + brow ridge + chin + side temples + rubber rear straps!
        drawBoxUV(matrices, vc, -0.155f, -0.16f, -0.045f, 0.155f, 0.16f, 0.045f, 0.0f, 0.0f, 0.5f, 0.5f, light);
        // Sculpted brow ridge
        drawBoxUV(matrices, vc, -0.15f, 0.095f, -0.068f, 0.15f, 0.155f, -0.03f, 0.0f, 0.5f, 0.5f, 0.72f, light);
        // Sculpted jawline / chin bevel
        drawBoxUV(matrices, vc, -0.125f, -0.195f, -0.055f, 0.125f, -0.13f, 0.05f, 0.0f, 0.72f, 0.5f, 1.0f, light);
        // Curved side temples
        drawBoxUV(matrices, vc, -0.185f, -0.135f, -0.01f, -0.145f, 0.14f, 0.15f, 0.5f, 0.0f, 0.75f, 0.5f, light);
        drawBoxUV(matrices, vc, 0.145f, -0.135f, -0.01f, 0.185f, 0.14f, 0.15f, 0.5f, 0.0f, 0.75f, 0.5f, light);
        // Crown dome
        drawBoxUV(matrices, vc, -0.15f, 0.145f, -0.02f, 0.15f, 0.195f, 0.14f, 0.0f, 0.5f, 0.5f, 0.72f, light);
        // Elastic black head straps wrapping backward
        drawBoxUV(matrices, vc, -0.185f, -0.02f, 0.13f, -0.165f, 0.035f, 0.25f, 0.76f, 0.0f, 1.0f, 0.25f, light);
        drawBoxUV(matrices, vc, 0.165f, -0.02f, 0.13f, 0.185f, 0.035f, 0.25f, 0.76f, 0.0f, 1.0f, 0.25f, light);
        drawBoxUV(matrices, vc, -0.17f, -0.02f, 0.23f, 0.17f, 0.035f, 0.255f, 0.76f, 0.0f, 1.0f, 0.25f, light);

        // Deep recessed dark eye cutouts + sculpted frames
        drawBoxUV(matrices, vc, -0.122f, 0.012f, -0.068f, -0.028f, 0.088f, -0.04f, 0.76f, 0.0f, 1.0f, 0.25f, light);
        drawBoxUV(matrices, vc, 0.028f, 0.012f, -0.068f, 0.122f, 0.088f, -0.04f, 0.76f, 0.0f, 1.0f, 0.25f, light);

        switch (mask) {
            case ROOSTER -> {
                // Layered 3D upper & lower sharp beak + notched crimson crest comb + wattle!
                drawBoxUV(matrices, vc, -0.052f, -0.055f, -0.165f, 0.052f, 0.015f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.034f, -0.075f, -0.225f, 0.034f, -0.015f, -0.15f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.040f, -0.105f, -0.15f, 0.040f, -0.055f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                // 3-step serrated red rooster comb on top
                drawBoxUV(matrices, vc, -0.022f, 0.19f, -0.05f, 0.022f, 0.28f, 0.01f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, -0.022f, 0.19f, 0.015f, 0.022f, 0.31f, 0.075f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, -0.022f, 0.19f, 0.08f, 0.022f, 0.26f, 0.135f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                // Red wattle under chin
                drawBoxUV(matrices, vc, -0.045f, -0.20f, -0.105f, 0.045f, -0.105f, -0.04f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case WOLF -> {
                // Elongated wolf muzzle + black nose tip + fangs + sharp pointed ears with inner ear detail!
                drawBoxUV(matrices, vc, -0.072f, -0.115f, -0.175f, 0.072f, -0.005f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.042f, -0.045f, -0.215f, 0.042f, 0.005f, -0.16f, 0.76f, 0.0f, 1.0f, 0.25f, light);
                // White fangs
                drawBoxUV(matrices, vc, -0.055f, -0.135f, -0.16f, -0.032f, -0.095f, -0.14f, 0.0f, 0.75f, 0.25f, 1.0f, light);
                drawBoxUV(matrices, vc, 0.032f, -0.135f, -0.16f, 0.055f, -0.095f, -0.14f, 0.0f, 0.75f, 0.25f, 1.0f, light);
                // Tapered pointed ears
                drawBoxUV(matrices, vc, -0.165f, 0.18f, -0.02f, -0.085f, 0.275f, 0.06f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, -0.145f, 0.27f, -0.01f, -0.10f, 0.335f, 0.05f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, 0.085f, 0.18f, -0.02f, 0.165f, 0.275f, 0.06f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, 0.10f, 0.27f, -0.01f, 0.145f, 0.335f, 0.05f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case WELDER -> {
                // Heavy armored curved shield + riveted slit frame + top hinge bracket!
                drawBoxUV(matrices, vc, -0.185f, -0.195f, -0.085f, 0.185f, 0.19f, -0.04f, 0.0f, 0.0f, 0.5f, 0.5f, light);
                drawBoxUV(matrices, vc, -0.14f, 0.015f, -0.11f, 0.14f, 0.075f, -0.075f, 0.76f, 0.0f, 1.0f, 0.25f, light);
                drawBoxUV(matrices, vc, -0.16f, 0.08f, -0.10f, 0.16f, 0.10f, -0.07f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, -0.16f, -0.005f, -0.10f, 0.16f, 0.015f, -0.07f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case RESPIRATOR -> {
                // Twin armored cheek filter canisters + ribbed breathing hose + central exhalation valve + twin goggle bezels!
                drawBoxUV(matrices, vc, -0.21f, -0.165f, -0.175f, -0.085f, -0.055f, -0.045f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, 0.085f, -0.165f, -0.175f, 0.21f, -0.055f, -0.045f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.055f, -0.155f, -0.155f, 0.055f, -0.025f, -0.04f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                // Thick goggle lenses protruding outward
                drawBoxUV(matrices, vc, -0.135f, 0.005f, -0.092f, -0.02f, 0.10f, -0.045f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, 0.02f, 0.005f, -0.092f, 0.135f, 0.10f, -0.045f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case PIG -> {
                // Broad fleshy snout with twin dark nostrils + floppy stitched pig ears!
                drawBoxUV(matrices, vc, -0.082f, -0.105f, -0.155f, 0.082f, -0.005f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.052f, -0.072f, -0.168f, -0.020f, -0.032f, -0.15f, 0.76f, 0.0f, 1.0f, 0.25f, light);
                drawBoxUV(matrices, vc, 0.020f, -0.072f, -0.168f, 0.052f, -0.032f, -0.15f, 0.76f, 0.0f, 1.0f, 0.25f, light);
                drawBoxUV(matrices, vc, -0.23f, 0.10f, -0.05f, -0.13f, 0.23f, 0.06f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, 0.13f, 0.10f, -0.05f, 0.23f, 0.23f, 0.06f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case SKELETON -> {
                // Sharp sculpted cheekbones, nasal cavity, and grimacing upper/lower bone teeth!
                drawBoxUV(matrices, vc, -0.175f, -0.045f, -0.085f, -0.085f, 0.025f, -0.03f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, 0.085f, -0.045f, -0.085f, 0.175f, 0.025f, -0.03f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.028f, -0.05f, -0.068f, 0.028f, 0.01f, -0.04f, 0.76f, 0.0f, 1.0f, 0.25f, light);
                for (int tx = -3; tx <= 3; tx++) {
                    float x1 = tx * 0.027f - 0.010f;
                    drawBoxUV(matrices, vc, x1, -0.155f, -0.085f, x1 + 0.018f, -0.078f, -0.045f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                }
            }
            case RAVEN -> {
                // Three-segment dramatic curved Plague Doctor / Raven beak + glossy lens rings!
                drawBoxUV(matrices, vc, -0.055f, -0.065f, -0.155f, 0.055f, 0.018f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.038f, -0.105f, -0.245f, 0.038f, -0.025f, -0.145f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, -0.022f, -0.148f, -0.31f, 0.022f, -0.075f, -0.235f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            default -> {}
        }
    }

    public static void drawBoxUV(MatrixStack matrices, VertexConsumer vc,
                                 float x1, float y1, float z1, float x2, float y2, float z2,
                                 float u1, float v1, float u2, float v2, int light) {
        Matrix4f m = matrices.peek().getPositionMatrix();
        Matrix3f n = matrices.peek().getNormalMatrix();
        quad(vc, m, n, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, u1, v1, u2, v2, 0, 0, -1, light);
        quad(vc, m, n, x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2, u1, v1, u2, v2, 0, 0, 1, light);
        quad(vc, m, n, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, u1, v1, u2, v2, 0, 1, 0, light);
        quad(vc, m, n, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, u1, v1, u2, v2, 0, -1, 0, light);
        quad(vc, m, n, x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2, u1, v1, u2, v2, -1, 0, 0, light);
        quad(vc, m, n, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, u1, v1, u2, v2, 1, 0, 0, light);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float u1, float v1, float u2, float v2,
                             float nx, float ny, float nz, int light) {
        vc.vertex(m, x1, y1, z1).color(255, 255, 255, 255).texture(u1, v2).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n, nx, ny, nz).next();
        vc.vertex(m, x2, y2, z2).color(255, 255, 255, 255).texture(u2, v2).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n, nx, ny, nz).next();
        vc.vertex(m, x3, y3, z3).color(255, 255, 255, 255).texture(u2, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n, nx, ny, nz).next();
        vc.vertex(m, x4, y4, z4).color(255, 255, 255, 255).texture(u1, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n, nx, ny, nz).next();
    }
}
