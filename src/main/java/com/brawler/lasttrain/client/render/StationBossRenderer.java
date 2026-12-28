package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.entity.StationBossEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class StationBossRenderer extends GeoEntityRenderer<StationBossEntity> {
    public StationBossRenderer(EntityRendererFactory.Context renderManager) {
        super(renderManager, new BossModel());
    }

    @Override
    public void render(StationBossEntity entity, float entityYaw, float partialTick, MatrixStack poseStack,
                       VertexConsumerProvider bufferSource, int packedLight) {
        poseStack.push();
        poseStack.scale(1.25f, 1.25f, 1.25f);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.pop();
    }

    private static class BossModel extends software.bernie.geckolib.model.GeoModel<StationBossEntity> {
        @Override
        public net.minecraft.util.Identifier getModelResource(StationBossEntity animatable) {
            return new net.minecraft.util.Identifier(com.brawler.lasttrain.LastTrainMod.MOD_ID, "geo/raider.geo.json");
        }

        @Override
        public net.minecraft.util.Identifier getTextureResource(StationBossEntity animatable) {
            return new net.minecraft.util.Identifier(com.brawler.lasttrain.LastTrainMod.MOD_ID, "textures/entity/boss_warden.png");
        }

        @Override
        public net.minecraft.util.Identifier getAnimationResource(StationBossEntity animatable) {
            return new net.minecraft.util.Identifier(com.brawler.lasttrain.LastTrainMod.MOD_ID, "animations/raider.animation.json");
        }
    }
}
