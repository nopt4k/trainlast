package com.brawler.lasttrain.client;

import com.brawler.lasttrain.LastTrainMod;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public class TrainSpeedSceneryRenderer {
    private static final Identifier TEX_POLE = new Identifier(LastTrainMod.MOD_ID, "textures/block/scenery_pole.png");
    private static final Identifier TEX_ROCK = new Identifier(LastTrainMod.MOD_ID, "textures/block/scenery_rock.png");
    private static final Identifier TEX_RUIN = new Identifier(LastTrainMod.MOD_ID, "textures/block/scenery_ruin.png");
    private static final Identifier TEX_STREAK = new Identifier(LastTrainMod.MOD_ID, "textures/block/scenery_ground_streak.png");

    private static long lastFrameNanos = 0L;
    private static final int FULL_OUTDOOR_LIGHT = 0x00E000E0;

    public static void render(WorldRenderContext context) {
        if (ClientState.trainSpeed < 0.02f) {
            lastFrameNanos = System.nanoTime();
            return;
        }
        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;

        long now = System.nanoTime();
        double dt = (lastFrameNanos == 0L) ? 0.016 : Math.min(0.05, (now - lastFrameNanos) / 1_000_000_000.0);
        lastFrameNanos = now;

        ClientState.sceneryScrollZ = (ClientState.sceneryScrollZ + dt * 46.0 * ClientState.trainSpeed) % 32.0;
        float scroll = (float) ClientState.sceneryScrollZ;

        MatrixStack matrices = context.matrixStack();
        Vec3d cam = context.camera().getPos();
        float groundY = 64.05f;

        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);

        VertexConsumer streakVc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEX_STREAK));
        for (int i = -6; i <= 6; i++) {
            float z = i * 16.0f - (scroll % 16.0f);
            FirstPersonFistsRenderer.drawBoxUV(matrices, streakVc, -11.5f, groundY, z, -5.2f, groundY + 0.08f, z + 5.5f, 0, 0, 1, 1, FULL_OUTDOOR_LIGHT);
            FirstPersonFistsRenderer.drawBoxUV(matrices, streakVc, 5.2f, groundY, z + 4.0f, 11.5f, groundY + 0.08f, z + 9.5f, 0, 0, 1, 1, FULL_OUTDOOR_LIGHT);
            FirstPersonFistsRenderer.drawBoxUV(matrices, streakVc, -2.6f, groundY + 0.04f, z, 2.6f, groundY + 0.14f, z + 1.2f, 0, 0, 1, 1, FULL_OUTDOOR_LIGHT);
        }

        VertexConsumer poleVc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEX_POLE));
        for (int i = -4; i <= 5; i++) {
            float z = i * 32.0f - scroll;
            for (float side : new float[]{-14.5f, 14.5f}) {
                FirstPersonFistsRenderer.drawBoxUV(matrices, poleVc, side - 0.35f, groundY, z - 0.35f, side + 0.35f, groundY + 12.0f, z + 0.35f, 0, 0, 1, 1, FULL_OUTDOOR_LIGHT);
                FirstPersonFistsRenderer.drawBoxUV(matrices, poleVc, side - 2.2f, groundY + 10.6f, z - 0.25f, side + 2.2f, groundY + 11.2f, z + 0.25f, 0, 0, 1, 1, FULL_OUTDOOR_LIGHT);
            }
        }

        boolean isCity = (ClientState.actNumber >= 3);
        VertexConsumer landVc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(isCity ? TEX_RUIN : TEX_ROCK));
        for (int i = -3; i <= 4; i++) {
            float z = i * 32.0f - scroll;
            float hLeft = (ClientState.actNumber == 2) ? 26.0f : (isCity ? 30.0f : 14.0f);
            float hRight = (ClientState.actNumber == 2) ? 24.0f : (isCity ? 26.0f : 11.0f);
            FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, -36.0f, groundY, z - 6.0f, -22.0f, groundY + hLeft, z + 6.0f, 0, 0, 1, 1, FULL_OUTDOOR_LIGHT);
            FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, 22.0f, groundY, z + 10.0f, 36.0f, groundY + hRight, z + 22.0f, 0, 0, 1, 1, FULL_OUTDOOR_LIGHT);
        }

        matrices.pop();
    }
}
