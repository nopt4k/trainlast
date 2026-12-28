package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.entity.StoryNpcEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class StoryNpcRenderer extends GeoEntityRenderer<StoryNpcEntity> {
    public StoryNpcRenderer(EntityRendererFactory.Context renderManager) {
        super(renderManager, new GeoModel<>() {
            @Override
            public Identifier getModelResource(StoryNpcEntity animatable) {
                return new Identifier(LastTrainMod.MOD_ID, "geo/raider.geo.json");
            }

            @Override
            public Identifier getTextureResource(StoryNpcEntity animatable) {
                return new Identifier(LastTrainMod.MOD_ID, "textures/entity/npc_trader.png");
            }

            @Override
            public Identifier getAnimationResource(StoryNpcEntity animatable) {
                return new Identifier(LastTrainMod.MOD_ID, "animations/raider.animation.json");
            }
        });
    }
}
