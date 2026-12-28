package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.entity.StationBossEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class StationBossRenderer extends GeoEntityRenderer<StationBossEntity> {
    public StationBossRenderer(EntityRendererFactory.Context renderManager) {
        super(renderManager, new BossModel());
    }

    @Override
    public void render(StationBossEntity entity, float entityYaw, float partialTick, MatrixStack poseStack,
                       VertexConsumerProvider bufferSource, int packedLight) {
        poseStack.push();
        poseStack.scale(1.22f, 1.22f, 1.22f);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.pop();
    }

    private static class BossModel extends GeoModel<StationBossEntity> {
        @Override
        public Identifier getModelResource(StationBossEntity animatable) {
            return new Identifier(LastTrainMod.MOD_ID, "geo/boss.geo.json");
        }

        @Override
        public Identifier getTextureResource(StationBossEntity animatable) {
            return new Identifier(LastTrainMod.MOD_ID, "textures/entity/boss_warden.png");
        }

        @Override
        public Identifier getAnimationResource(StationBossEntity animatable) {
            return new Identifier(LastTrainMod.MOD_ID, "animations/raider.animation.json");
        }

        @Override
        public void setCustomAnimations(StationBossEntity entity, long instanceId, AnimationState<StationBossEntity> state) {
            super.setCustomAnimations(entity, instanceId, state);
            // Phase 2: Boss sheds heavy steel armor & helmet for pure bare-knuckle fight!
            boolean phase2 = entity.getPhase() >= 2;
            CoreGeoBone armor = getAnimationProcessor().getBone("chest_armor");
            CoreGeoBone helmet = getAnimationProcessor().getBone("helmet");
            if (armor != null) armor.setHidden(phase2);
            if (helmet != null) helmet.setHidden(phase2);
        }
    }
}
