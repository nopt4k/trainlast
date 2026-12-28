package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.combat.InjuryType;
import com.brawler.lasttrain.entity.RaiderEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Draws layered 3D wound/bruise/blood textures directly onto Raider & Boss 3D models
 * driven by the 32-bit InjuryType bitmask.
 */
public class InjuryRenderLayer extends GeoRenderLayer<RaiderEntity> {
    private static final Identifier WOUND_HEAD = new Identifier(LastTrainMod.MOD_ID, "textures/entity/wounds_head.png");
    private static final Identifier WOUND_TORSO = new Identifier(LastTrainMod.MOD_ID, "textures/entity/wounds_torso.png");
    private static final Identifier WOUND_ARMS = new Identifier(LastTrainMod.MOD_ID, "textures/entity/wounds_arms.png");
    private static final Identifier WOUND_LEGS = new Identifier(LastTrainMod.MOD_ID, "textures/entity/wounds_legs.png");
    private static final Identifier WOUND_HEAVY_GORE = new Identifier(LastTrainMod.MOD_ID, "textures/entity/wounds_heavy_gore.png");

    public InjuryRenderLayer(GeoRenderer<RaiderEntity> entityRendererIn) {
        super(entityRendererIn);
    }

    @Override
    public void render(MatrixStack poseStack, RaiderEntity animatable, BakedGeoModel bakedModel,
                       RenderLayer renderType, VertexConsumerProvider bufferSource, VertexConsumer buffer,
                       float partialTick, int packedLight, int packedOverlay) {
        int mask = animatable.getInjuryMask();
        if (mask == 0) return;

        if (InjuryType.hasHeadInjury(mask)) {
            drawLayer(poseStack, animatable, bakedModel, bufferSource, partialTick, packedLight, WOUND_HEAD);
        }
        if (InjuryType.hasTorsoInjury(mask)) {
            drawLayer(poseStack, animatable, bakedModel, bufferSource, partialTick, packedLight, WOUND_TORSO);
        }
        if (InjuryType.hasArmInjury(mask)) {
            drawLayer(poseStack, animatable, bakedModel, bufferSource, partialTick, packedLight, WOUND_ARMS);
        }
        if (InjuryType.hasLegInjury(mask)) {
            drawLayer(poseStack, animatable, bakedModel, bufferSource, partialTick, packedLight, WOUND_LEGS);
        }
        if (InjuryType.countInjuries(mask) >= 4) {
            drawLayer(poseStack, animatable, bakedModel, bufferSource, partialTick, packedLight, WOUND_HEAVY_GORE);
        }
    }

    private void drawLayer(MatrixStack poseStack, RaiderEntity entity, BakedGeoModel bakedModel,
                           VertexConsumerProvider bufferSource, float partialTick, int packedLight, Identifier tex) {
        RenderLayer layer = RenderLayer.getEntityTranslucent(tex);
        getRenderer().reRender(bakedModel, poseStack, bufferSource, entity, layer,
                bufferSource.getBuffer(layer), partialTick, packedLight, OverlayTexture.DEFAULT_UV, 1f, 1f, 1f, 1f);
    }
}
