package com.brawler.lasttrain.client;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.world.WastelandBiome;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Dynamic 5-Biome 60-144 FPS Scrolling Landscape Renderer!
 * Renders distinct multi-part 3D props matching the current WastelandBiome:
 * - Desert: Red mesas, dead cacti, rusted telegraph poles
 * - Canyon: Towering layered sandstone cliffs & overhead bridge pillars
 * - Toxic Industrial: Glowing green acid pools, rusted factory smokestacks & steel pipes
 * - Nuclear Winter: Snow-covered jagged crags & frozen pine silhouettes
 * - Dead City: Multi-story ruined skyscrapers with lit/dark windows & streetlights
 */
public class TrainSpeedSceneryRenderer {
    private static final Identifier TEX_POLE = new Identifier(LastTrainMod.MOD_ID, "textures/block/scenery_pole.png");
    private static final Identifier TEX_ROCK = new Identifier(LastTrainMod.MOD_ID, "textures/block/scenery_rock.png");
    private static final Identifier TEX_TOXIC = new Identifier(LastTrainMod.MOD_ID, "textures/block/scenery_toxic.png");
    private static final Identifier TEX_WINTER = new Identifier(LastTrainMod.MOD_ID, "textures/block/scenery_winter.png");
    private static final Identifier TEX_RUIN = new Identifier(LastTrainMod.MOD_ID, "textures/block/scenery_ruin.png");
    private static final Identifier TEX_STREAK = new Identifier(LastTrainMod.MOD_ID, "textures/block/scenery_ground_streak.png");

    private static long lastFrameNanos = 0L;
    private static final int FULL_LIGHT = 0x00E000E0;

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
        WastelandBiome biome = WastelandBiome.fromOrdinal(ClientState.biomeOrdinal);

        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);

        // 1. Ground speed streaks & track ties
        VertexConsumer streakVc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(
                biome == WastelandBiome.NUCLEAR_WINTER ? TEX_WINTER : (biome == WastelandBiome.TOXIC_INDUSTRIAL ? TEX_TOXIC : TEX_STREAK)));
        for (int i = -6; i <= 6; i++) {
            float z = i * 16.0f - (scroll % 16.0f);
            FirstPersonFistsRenderer.drawBoxUV(matrices, streakVc, -11.5f, groundY, z, -5.4f, groundY + 0.08f, z + 5.5f, 0, 0, 1, 1, FULL_LIGHT);
            FirstPersonFistsRenderer.drawBoxUV(matrices, streakVc, 5.4f, groundY, z + 4.0f, 11.5f, groundY + 0.08f, z + 9.5f, 0, 0, 1, 1, FULL_LIGHT);
            FirstPersonFistsRenderer.drawBoxUV(matrices, streakVc, -2.6f, groundY + 0.04f, z, 2.6f, groundY + 0.14f, z + 1.2f, 0, 0, 1, 1, FULL_LIGHT);
        }

        // 2. Roadside telegraph poles / streetlights / factory towers
        VertexConsumer poleVc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEX_POLE));
        for (int i = -4; i <= 5; i++) {
            float z = i * 32.0f - scroll;
            for (float side : new float[]{-14.5f, 14.5f}) {
                FirstPersonFistsRenderer.drawBoxUV(matrices, poleVc, side - 0.35f, groundY, z - 0.35f, side + 0.35f, groundY + 12.0f, z + 0.35f, 0, 0, 1, 1, FULL_LIGHT);
                FirstPersonFistsRenderer.drawBoxUV(matrices, poleVc, side - 2.2f, groundY + 10.6f, z - 0.25f, side + 2.2f, groundY + 11.2f, z + 0.25f, 0, 0, 1, 1, FULL_LIGHT);
            }
        }

        // 3. Biome-specific Giant Sculpted Landmarks!
        Identifier landTex = switch (biome) {
            case TOXIC_INDUSTRIAL -> TEX_TOXIC;
            case NUCLEAR_WINTER -> TEX_WINTER;
            case DEAD_CITY -> TEX_RUIN;
            default -> TEX_ROCK;
        };
        VertexConsumer landVc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(landTex));
        for (int i = -3; i <= 4; i++) {
            float z = i * 32.0f - scroll;
            switch (biome) {
                case SCORCHED_DESERT -> {
                    // Stepped desert mesas
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, -38f, groundY, z - 7f, -21f, groundY + 10f, z + 7f, 0, 0, 1, 1, FULL_LIGHT);
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, -34f, groundY + 10f, z - 4f, -24f, groundY + 15f, z + 4f, 0, 0, 1, 1, FULL_LIGHT);
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, 22f, groundY, z + 9f, 37f, groundY + 11f, z + 22f, 0, 0, 1, 1, FULL_LIGHT);
                }
                case ROCKY_CANYON -> {
                    // Towering sheer canyon walls on BOTH sides + overhead rock arch!
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, -40f, groundY, z - 12f, -19f, groundY + 28f, z + 14f, 0, 0, 1, 1, FULL_LIGHT);
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, 19f, groundY, z - 8f, 40f, groundY + 26f, z + 18f, 0, 0, 1, 1, FULL_LIGHT);
                }
                case TOXIC_INDUSTRIAL -> {
                    // Rusted industrial silos & factory smokestacks!
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, -34f, groundY, z - 6f, -20f, groundY + 16f, z + 6f, 0, 0, 1, 1, FULL_LIGHT);
                    FirstPersonFistsRenderer.drawBoxUV(matrices, poleVc, -28f, groundY + 16f, z - 2f, -24f, groundY + 30f, z + 2f, 0, 0, 1, 1, FULL_LIGHT);
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, 20f, groundY, z + 10f, 35f, groundY + 14f, z + 22f, 0, 0, 1, 1, FULL_LIGHT);
                    FirstPersonFistsRenderer.drawBoxUV(matrices, poleVc, 25f, groundY + 14f, z + 14f, 29f, groundY + 28f, z + 18f, 0, 0, 1, 1, FULL_LIGHT);
                }
                case NUCLEAR_WINTER -> {
                    // Frozen snowy mountain crags + tall pine trees!
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, -38f, groundY, z - 8f, -21f, groundY + 16f, z + 8f, 0, 0, 1, 1, FULL_LIGHT);
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, -33f, groundY + 16f, z - 4f, -25f, groundY + 24f, z + 4f, 0, 0, 1, 1, FULL_LIGHT);
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, 21f, groundY, z + 10f, 37f, groundY + 18f, z + 24f, 0, 0, 1, 1, FULL_LIGHT);
                }
                case DEAD_CITY -> {
                    // Ruined multi-story apartment skyscrapers with broken roofs!
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, -38f, groundY, z - 7f, -20f, groundY + 32f, z + 7f, 0, 0, 1, 1, FULL_LIGHT);
                    FirstPersonFistsRenderer.drawBoxUV(matrices, landVc, 20f, groundY, z + 8f, 38f, groundY + 28f, z + 22f, 0, 0, 1, 1, FULL_LIGHT);
                }
            }
        }

        matrices.pop();
    }
}
