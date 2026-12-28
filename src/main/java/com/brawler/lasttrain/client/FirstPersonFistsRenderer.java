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
 * Reworked v2 First-Person 3D Anatomical Brawler Hands & Sculpted 3D Masks:
 * - Multi-part sculpted forearms, sleeve cuffs, taped wrists, angled palms,
 *   4 individual curled fingers with knuckle ridge, tucked thumb, and 3D chain/leather details!
 * - Smooth cubic ease-in-out boxing combos (wind-up -> explosive snap -> recoil)
 * - 7 unique multi-part 3D Masks held by BOTH hands during real inspection & pull-on animation!
 */
public class FirstPersonFistsRenderer {

    private static float smoothPunchCurve(float norm) {
        // 0.0..0.18: quick wind-up (-0.22), 0.18..0.46: explosive extension (+1.0), 0.46..1.0: smooth cubic return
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
        float bobX = (float) Math.sin(t) * 0.014f;
        float bobY = (float) Math.cos(t * 2.0f) * 0.018f;

        Identifier fistTex = new Identifier(LastTrainMod.MOD_ID,
                "textures/entity/fists_" + ClientState.fistWrap.id + (ClientState.knuckleBlood > 0.30f ? "_blood" : "") + ".png");

        // 3D Mask Inspection & Pull-Over-Face with BOTH anatomical hands gripping the mask!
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

        // LEFT HAND (Boxing guard left foreground)
        matrices.push();
        float lFwd = leftPunch ? punchVal * 0.62f : -Math.max(0.0f, punchVal) * 0.09f;
        float lUp = leftPunch ? punchVal * (hook ? 0.14f : 0.08f) : 0.0f;
        float lAcross = (leftPunch && hook) ? punchVal * 0.36f : (leftPunch ? punchVal * 0.14f : 0.0f);
        matrices.translate(-0.42f + bobX + lAcross, -0.35f + bobY + lUp, -0.66f - lFwd);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(26.0f - (leftPunch ? punchVal * 34.0f : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-18.0f + (leftPunch ? punchVal * 26.0f : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-20.0f + (leftPunch && hook ? punchVal * 52.0f : 0.0f)));
        drawAnatomicalArmAndFist(matrices, consumers, fistTex, light, true, chains);
        matrices.pop();

        // RIGHT HAND (Boxing guard right foreground)
        matrices.push();
        float rFwd = !leftPunch ? punchVal * (uppercut ? 0.52f : 0.66f) : -Math.max(0.0f, punchVal) * 0.09f;
        float rUp = !leftPunch ? punchVal * (uppercut ? 0.44f : 0.12f) : 0.0f;
        float rAcross = !leftPunch ? -punchVal * (uppercut ? 0.22f : 0.26f) : 0.0f;
        matrices.translate(0.44f - bobX + rAcross, -0.34f - bobY + rUp, -0.64f - rFwd);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-28.0f + (!leftPunch ? punchVal * 36.0f : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-16.0f + (!leftPunch ? punchVal * (uppercut ? 62.0f : 28.0f) : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(22.0f - (!leftPunch ? punchVal * 28.0f : 0.0f)));
        drawAnatomicalArmAndFist(matrices, consumers, fistTex, light, false, chains);
        matrices.pop();
    }

    /**
     * Multi-part sculpted anatomical hand & forearm (UV-mapped cleanly to 128x128 shaded fist texture):
     * - Sleeve cuff + muscular tapered forearm
     * - Taped wrist joint
     * - Broad metacarpal palm
     * - 4 individually segmented curled fingers with protruding knuckles
     * - Angled thumb tucked over index/middle fingers
     * - Optional 3D wrapped metal chain links on knuckles!
     */
    private static void drawAnatomicalArmAndFist(MatrixStack matrices, VertexConsumerProvider consumers,
                                                 Identifier tex, int light, boolean isLeft, boolean withChains) {
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(tex));
        float side = isLeft ? 1.0f : -1.0f;

        // 1. Dark jacket sleeve cuff (rear)
        drawBoxUV(matrices, vc, -0.095f, -0.095f, 0.34f, 0.095f, 0.095f, 0.62f, 0.0f, 0.72f, 0.48f, 1.0f, light);
        // 2. Tapered muscular forearm (skin + forearm tape)
        drawBoxUV(matrices, vc, -0.082f, -0.078f, 0.08f, 0.082f, 0.080f, 0.36f, 0.0f, 0.42f, 0.50f, 0.72f, light);
        // 3. Thick wrapped wrist cuff
        drawBoxUV(matrices, vc, -0.088f, -0.082f, -0.02f, 0.088f, 0.084f, 0.11f, 0.50f, 0.42f, 1.0f, 0.72f, light);
        // 4. Broad clenched palm / back of hand (wrapped)
        drawBoxUV(matrices, vc, -0.105f, -0.085f, -0.17f, 0.105f, 0.092f, 0.00f, 0.0f, 0.0f, 0.50f, 0.42f, light);

        // 5. Four sculpted curled fingers with knuckle ridge across the front!
        for (int f = 0; f < 4; f++) {
            float fx1 = -0.102f + f * 0.052f;
            float fx2 = fx1 + 0.047f;
            float fyBoost = (f == 1 || f == 2) ? 0.012f : 0.0f; // Middle knuckles higher
            // Upper knuckle bump
            drawBoxUV(matrices, vc, fx1, -0.02f + fyBoost, -0.235f, fx2, 0.086f + fyBoost, -0.155f, 0.52f, 0.02f, 0.96f, 0.38f, light);
            // Curled lower finger phalanx tucked into palm
            drawBoxUV(matrices, vc, fx1 + 0.003f, -0.095f, -0.215f, fx2 - 0.003f, -0.012f + fyBoost, -0.145f, 0.52f, 0.02f, 0.96f, 0.38f, light);
        }

        // 6. Sculpted thumb tucked diagonally across the inner side of the fist!
        matrices.push();
        matrices.translate(side * 0.092f, -0.035f, -0.145f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-side * 32.0f));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 22.0f));
        drawBoxUV(matrices, vc, -0.036f, -0.036f, -0.085f, 0.036f, 0.038f, 0.055f, 0.52f, 0.02f, 0.96f, 0.38f, light);
        matrices.pop();

        // 7. Extra 3D Chain Links around knuckles when wearing CHAIN_WRAPS
        if (withChains) {
            drawBoxUV(matrices, vc, -0.114f, 0.01f, -0.246f, 0.114f, 0.072f, -0.162f, 0.52f, 0.74f, 0.98f, 0.98f, light);
        }
    }

    /**
     * Real 3D Sculpted Mask held in BOTH hands during inspection & smoothly pulled onto the face!
     */
    private static void renderMaskInspectAndEquip(float tickDelta, MatrixStack matrices,
                                                  VertexConsumerProvider consumers, Identifier fistTex, int light) {
        float progress = 1.0f - ((ClientState.maskAnimTicks - tickDelta) / (float) ClientState.MASK_ANIM_MAX);
        progress = MathHelper.clamp(progress, 0.0f, 1.0f);
        MaskType mask = (ClientState.activeMask == MaskType.NONE) ? MaskType.ROOSTER : ClientState.activeMask;
        Identifier maskTex = new Identifier(LastTrainMod.MOD_ID, "textures/entity/mask3d_" + mask.id + ".png");

        float posY, posZ, rotY, rotX;
        if (progress < 0.22f) {
            // Phase 1: Lift mask smoothly from below
            float p = progress / 0.22f;
            float ease = 1.0f - (1.0f - p) * (1.0f - p);
            posY = MathHelper.lerp(ease, -0.58f, -0.02f);
            posZ = MathHelper.lerp(ease, -0.52f, -0.56f);
            rotY = 0.0f;
            rotX = MathHelper.lerp(ease, 25.0f, -6.0f);
        } else if (progress < 0.72f) {
            // Phase 2: Inspect the 3D mask — turn left & right to examine details!
            float p = (progress - 0.22f) / 0.50f;
            posY = -0.02f + MathHelper.sin(p * (float) Math.PI * 2.0f) * 0.025f;
            posZ = -0.56f;
            rotY = MathHelper.sin(p * (float) Math.PI * 2.0f) * 42.0f;
            rotX = -6.0f + MathHelper.cos(p * (float) Math.PI * 2.0f) * 8.0f;
        } else {
            // Phase 3: Pull the 3D mask straight over the camera onto your face!
            float p = (progress - 0.72f) / 0.28f;
            float ease = p * p * (3.0f - 2.0f * p);
            posY = MathHelper.lerp(ease, -0.02f, 0.02f);
            posZ = MathHelper.lerp(ease, -0.56f, -0.06f);
            rotY = MathHelper.lerp(ease, 0.0f, 180.0f); // Flip inward as you pull it over face!
            rotX = 0.0f;
        }

        matrices.push();
        matrices.translate(0.0f, posY, posZ);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rotY));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rotX));

        // Render the sculpted 3D Mask geometry!
        drawSculptedMask3D(matrices, consumers, mask, maskTex, light);

        // Render BOTH hands gripping the left & right edges of the 3D mask!
        matrices.push();
        matrices.translate(-0.26f, -0.10f, 0.06f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(40.0f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-25.0f));
        matrices.scale(0.85f, 0.85f, 0.85f);
        drawAnatomicalArmAndFist(matrices, consumers, fistTex, light, true, false);
        matrices.pop();

        matrices.push();
        matrices.translate(0.26f, -0.10f, 0.06f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-40.0f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-25.0f));
        matrices.scale(0.85f, 0.85f, 0.85f);
        drawAnatomicalArmAndFist(matrices, consumers, fistTex, light, false, false);
        matrices.pop();

        matrices.pop();
    }

    private static void drawSculptedMask3D(MatrixStack matrices, VertexConsumerProvider consumers,
                                          MaskType mask, Identifier tex, int light) {
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(tex));

        // Base contoured mask shell (front faceplate + curved side temples + top brow)
        drawBoxUV(matrices, vc, -0.16f, -0.17f, -0.05f, 0.16f, 0.17f, 0.05f, 0.0f, 0.0f, 0.5f, 0.5f, light);
        drawBoxUV(matrices, vc, -0.18f, -0.14f, -0.02f, -0.14f, 0.14f, 0.14f, 0.5f, 0.0f, 0.75f, 0.5f, light);
        drawBoxUV(matrices, vc, 0.14f, -0.14f, -0.02f, 0.18f, 0.14f, 0.14f, 0.5f, 0.0f, 0.75f, 0.5f, light);
        drawBoxUV(matrices, vc, -0.15f, 0.14f, -0.03f, 0.15f, 0.19f, 0.12f, 0.0f, 0.5f, 0.5f, 0.75f, light);

        // Eye socket rims (recessed dark frames on front)
        drawBoxUV(matrices, vc, -0.12f, 0.01f, -0.065f, -0.03f, 0.09f, -0.045f, 0.76f, 0.0f, 1.0f, 0.25f, light);
        drawBoxUV(matrices, vc, 0.03f, 0.01f, -0.065f, 0.12f, 0.09f, -0.045f, 0.76f, 0.0f, 1.0f, 0.25f, light);

        // Unique 3D sculpted attachments per mask type!
        switch (mask) {
            case ROOSTER -> {
                // Sharp 3D yellow beak + iconic red comb crest on top!
                drawBoxUV(matrices, vc, -0.05f, -0.08f, -0.17f, 0.05f, 0.00f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.025f, 0.18f, -0.04f, 0.025f, 0.29f, 0.09f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, -0.04f, -0.18f, -0.11f, 0.04f, -0.10f, -0.04f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case WOLF -> {
                // Protruding wolf snout + two sharp pointed ears!
                drawBoxUV(matrices, vc, -0.065f, -0.11f, -0.18f, 0.065f, -0.01f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.16f, 0.18f, -0.02f, -0.08f, 0.30f, 0.06f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, 0.08f, 0.18f, -0.02f, 0.16f, 0.30f, 0.06f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case WELDER -> {
                // Heavy armored steel visor hood + bolted viewing slit bar!
                drawBoxUV(matrices, vc, -0.18f, -0.18f, -0.08f, 0.18f, 0.18f, -0.04f, 0.0f, 0.0f, 0.5f, 0.5f, light);
                drawBoxUV(matrices, vc, -0.13f, 0.02f, -0.10f, 0.13f, 0.07f, -0.07f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case RESPIRATOR -> {
                // Twin cylindrical cheek filter canisters + central breathing valve + round goggle rims!
                drawBoxUV(matrices, vc, -0.19f, -0.15f, -0.15f, -0.08f, -0.05f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, 0.08f, -0.15f, -0.15f, 0.19f, -0.05f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.05f, -0.14f, -0.12f, 0.05f, -0.03f, -0.04f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case PIG -> {
                // Wide fleshy pig snout + floppy ears!
                drawBoxUV(matrices, vc, -0.075f, -0.10f, -0.14f, 0.075f, -0.01f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.21f, 0.11f, -0.04f, -0.13f, 0.22f, 0.05f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, 0.13f, 0.11f, -0.04f, 0.21f, 0.22f, 0.05f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case SKELETON -> {
                // Prominent cheekbones + protruding skull teeth jaw!
                drawBoxUV(matrices, vc, -0.10f, -0.18f, -0.09f, 0.10f, -0.06f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.17f, -0.04f, -0.08f, -0.10f, 0.02f, -0.03f, 0.75f, 0.5f, 1.0f, 1.0f, light);
                drawBoxUV(matrices, vc, 0.10f, -0.04f, -0.08f, 0.17f, 0.02f, -0.03f, 0.75f, 0.5f, 1.0f, 1.0f, light);
            }
            case RAVEN -> {
                // Long dramatic curved plague-doctor beak!
                drawBoxUV(matrices, vc, -0.045f, -0.08f, -0.17f, 0.045f, 0.01f, -0.04f, 0.5f, 0.5f, 0.75f, 0.75f, light);
                drawBoxUV(matrices, vc, -0.03f, -0.12f, -0.26f, 0.03f, -0.03f, -0.16f, 0.75f, 0.5f, 1.0f, 1.0f, light);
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
