package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.entity.WastelandVehicleEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * BIGGER scale for Bikes (1.58x) & Cars (1.68x) so they tower menacingly beside the train!
 */
public class WastelandVehicleRenderer extends GeoEntityRenderer<WastelandVehicleEntity> {
    public WastelandVehicleRenderer(EntityRendererFactory.Context renderManager) {
        super(renderManager, new WastelandVehicleModel());
    }

    @Override
    public void render(WastelandVehicleEntity entity, float entityYaw, float partialTick, MatrixStack poseStack,
                       VertexConsumerProvider bufferSource, int packedLight) {
        float scale = entity.getVehicleType().isBike ? 1.58f : 1.68f;
        poseStack.push();
        poseStack.scale(scale, scale, scale);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.pop();
    }
}
