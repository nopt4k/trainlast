package com.brawler.lasttrain.client;

import com.brawler.lasttrain.LastTrainMod;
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
 * Renders BOTH first-person 3D brawler fists & forearms right before the camera
 * (inspired by boxing/first-person brawler perspective), dynamically showing:
 * - Active Fist Wrap tier texture (dirty bandages, leather pads, chain wraps, tactical)
 * - Blood stains on knuckles as you fight
 * - Alternating Jab / Cross / Hook / Uppercut animations
 * - 3D Mask Inspect & Pull-Over-Camera animation!
 */
public class FirstPersonFistsRenderer {
    public static void renderBothFists(AbstractClientPlayerEntity player, float tickDelta,
                                       MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        float t = (player.age + tickDelta) * 0.14f;
        float bobX = (float) Math.sin(t) * 0.018f;
        float bobY = (float) Math.cos(t * 2.0f) * 0.022f;

        float punchProg = 0.0f;
        if (ClientState.punchTicks > 0) {
            float norm = 1.0f - ((ClientState.punchTicks - tickDelta) / Math.max(1.0f, ClientState.punchDuration));
            punchProg = MathHelper.sin(MathHelper.clamp(norm, 0.0f, 1.0f) * (float) Math.PI);
        }

        // Check if currently inspecting / equipping a mask!
        if (ClientState.maskAnimTicks > 0) {
            renderMaskInspectAndEquip(tickDelta, matrices, consumers, light);
            return;
        }

        boolean leftPunch = (ClientState.comboIndex == 0 || ClientState.comboIndex == 2);
        boolean uppercut = (ClientState.comboIndex == 3);
        boolean hook = (ClientState.comboIndex == 2);

        Identifier fistTex = new Identifier(LastTrainMod.MOD_ID,
                "textures/entity/fists_" + ClientState.fistWrap.id + (ClientState.knuckleBlood > 0.35f ? "_blood" : "") + ".png");

        // LEFT FIST & FOREARM (Boxing guard left foreground)
        matrices.push();
        float lForward = leftPunch ? punchProg * 0.62f : -punchProg * 0.08f;
        float lUp = leftPunch ? punchProg * (hook ? 0.16f : 0.10f) : 0.0f;
        float lAcross = (leftPunch && hook) ? punchProg * 0.38f : 0.0f;
        matrices.translate(-0.44f + bobX + lAcross, -0.38f + bobY + lUp, -0.68f - lForward);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(22.0f - (leftPunch ? punchProg * 36.0f : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-24.0f + (leftPunch ? punchProg * 32.0f : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-16.0f + (leftPunch && hook ? punchProg * 45.0f : 0.0f)));
        drawArmAndFistBox(matrices, consumers, fistTex, light);
        matrices.pop();

        // RIGHT FIST & FOREARM (Boxing guard right foreground)
        matrices.push();
        float rForward = !leftPunch ? punchProg * (uppercut ? 0.56f : 0.65f) : -punchProg * 0.08f;
        float rUp = !leftPunch ? punchProg * (uppercut ? 0.42f : 0.14f) : 0.0f;
        float rAcross = !leftPunch ? -punchProg * 0.28f : 0.0f;
        matrices.translate(0.46f - bobX + rAcross, -0.36f - bobY + rUp, -0.65f - rForward);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-24.0f + (!leftPunch ? punchProg * 38.0f : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-22.0f + (!leftPunch ? punchProg * (uppercut ? 65.0f : 34.0f) : 0.0f)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(18.0f - (!leftPunch ? punchProg * 28.0f : 0.0f)));
        drawArmAndFistBox(matrices, consumers, fistTex, light);
        matrices.pop();
    }

    private static void renderMaskInspectAndEquip(float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        float progress = 1.0f - ((ClientState.maskAnimTicks - tickDelta) / (float) ClientState.MASK_ANIM_MAX);
        MaskType mask = ClientState.activeMask == MaskType.NONE ? MaskType.ROOSTER : ClientState.activeMask;
        Identifier maskTex = new Identifier(LastTrainMod.MOD_ID, "textures/item/mask_" + mask.id + ".png");

        matrices.push();
        if (progress < 0.65f) {
            // Phase 1: Hold mask in front of face and rotate it to inspect details!
            float p = progress / 0.65f;
            float rotY = MathHelper.sin(p * (float) Math.PI * 1.5f) * 38.0f;
            matrices.translate(0.0f, -0.05f + MathHelper.sin(p * (float) Math.PI) * 0.08f, -0.55f);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rotY));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-10.0f));
        } else {
            // Phase 2: Pull mask straight over the camera lens!
            float p = (progress - 0.65f) / 0.35f;
            matrices.translate(0.0f, 0.0f, MathHelper.lerp(p, -0.55f, -0.08f));
        }
        drawTexturedBox(matrices, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(maskTex)),
                -0.18f, -0.18f, -0.14f, 0.18f, 0.18f, 0.14f, light);
        matrices.pop();
    }

    private static void drawArmAndFistBox(MatrixStack matrices, VertexConsumerProvider consumers, Identifier tex, int light) {
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(tex));
        // Muscular forearm
        drawTexturedBox(matrices, vc, -0.09f, -0.09f, 0.0f, 0.09f, 0.09f, 0.52f, light);
        // Wrapped clenched fist / boxing glove profile at the tip
        drawTexturedBox(matrices, vc, -0.115f, -0.11f, -0.22f, 0.115f, 0.115f, 0.02f, light);
    }

    private static void drawTexturedBox(MatrixStack matrices, VertexConsumer vc,
                                        float x1, float y1, float z1, float x2, float y2, float z2, int light) {
        Matrix4f m = matrices.peek().getPositionMatrix();
        Matrix3f n = matrices.peek().getNormalMatrix();
        // Front (z1)
        quad(vc, m, n, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, 0, 0, -1, light);
        // Back (z2)
        quad(vc, m, n, x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2, 0, 0, 1, light);
        // Top (y2)
        quad(vc, m, n, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, 0, 1, 0, light);
        // Bottom (y1)
        quad(vc, m, n, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, 0, -1, 0, light);
        // Left (x1)
        quad(vc, m, n, x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2, -1, 0, 0, light);
        // Right (x2)
        quad(vc, m, n, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, 1, 0, 0, light);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float nx, float ny, float nz, int light) {
        vc.vertex(m, x1, y1, z1).color(255, 255, 255, 255).texture(0f, 1f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n, nx, ny, nz).next();
        vc.vertex(m, x2, y2, z2).color(255, 255, 255, 255).texture(1f, 1f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n, nx, ny, nz).next();
        vc.vertex(m, x3, y3, z3).color(255, 255, 255, 255).texture(1f, 0f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n, nx, ny, nz).next();
        vc.vertex(m, x4, y4, z4).color(255, 255, 255, 255).texture(0f, 0f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n, nx, ny, nz).next();
    }
}
