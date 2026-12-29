package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.entity.StoryNpcEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Renders Story NPCs (Old Man Machinist, Masked Trader, Witness) using clean human proportions & distinct human skins!
 */
public class StoryNpcRenderer extends GeoEntityRenderer<StoryNpcEntity> {
    public StoryNpcRenderer(EntityRendererFactory.Context renderManager) {
        super(renderManager, new GeoModel<>() {
            @Override
            public Identifier getModelResource(StoryNpcEntity animatable) {
                return new Identifier(LastTrainMod.MOD_ID, "geo/raider.geo.json");
            }

            @Override
            public Identifier getTextureResource(StoryNpcEntity animatable) {
                return new Identifier(LastTrainMod.MOD_ID, "textures/entity/" + animatable.getRole().texId + ".png");
            }

            @Override
            public Identifier getAnimationResource(StoryNpcEntity animatable) {
                return new Identifier(LastTrainMod.MOD_ID, "animations/raider.animation.json");
            }

            @Override
            public void setCustomAnimations(StoryNpcEntity entity, long instanceId, AnimationState<StoryNpcEntity> state) {
                super.setCustomAnimations(entity, instanceId, state);
                for (String b : new String[]{"weapon_knife", "weapon_bat", "weapon_gun", "bone_protrude_arm", "bone_protrude_leg", "bone_protrude_ribs", "gore_neck_stump"}) {
                    CoreGeoBone g = getAnimationProcessor().getBone(b);
                    if (g != null) g.setHidden(true);
                }
            }
        });
    }
}
