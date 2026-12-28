package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.entity.WastelandVehicleEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class WastelandVehicleRenderer extends GeoEntityRenderer<WastelandVehicleEntity> {
    public WastelandVehicleRenderer(EntityRendererFactory.Context renderManager) {
        super(renderManager, new WastelandVehicleModel());
    }
}
