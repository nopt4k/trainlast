package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.entity.RaiderEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class RaiderRenderer extends GeoEntityRenderer<RaiderEntity> {
    public RaiderRenderer(EntityRendererFactory.Context renderManager) {
        super(renderManager, new RaiderModel());
        this.addRenderLayer(new InjuryRenderLayer(this));
    }
}
