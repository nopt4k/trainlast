package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.combat.HitZone;
import com.brawler.lasttrain.combat.InjuryType;
import com.brawler.lasttrain.entity.RaiderEntity;
import com.brawler.lasttrain.entity.StationBossEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * GeckoLib 3D Model for Raiders & Bosses with REAL-TIME 3D bone hit reactions:
 * - Head snaps violently backward/sideways on punches
 * - Torso folds when hit in the gut
 * - Broken arm hangs limp at an unnatural angle
 * - Broken leg forces a visible limp pose
 * - Brutal gore finishers hide head/limb bones!
 */
public class RaiderModel extends GeoModel<RaiderEntity> {
    @Override
    public Identifier getModelResource(RaiderEntity animatable) {
        return new Identifier(LastTrainMod.MOD_ID, "geo/raider.geo.json");
    }

    @Override
    public Identifier getTextureResource(RaiderEntity animatable) {
        if (animatable instanceof StationBossEntity) {
            return new Identifier(LastTrainMod.MOD_ID, "textures/entity/boss_warden.png");
        }
        return new Identifier(LastTrainMod.MOD_ID, "textures/entity/raider_" + animatable.getRaiderClass().id + ".png");
    }

    @Override
    public Identifier getAnimationResource(RaiderEntity animatable) {
        return new Identifier(LastTrainMod.MOD_ID, "animations/raider.animation.json");
    }

    @Override
    public void setCustomAnimations(RaiderEntity entity, long instanceId, AnimationState<RaiderEntity> animationState) {
        super.setCustomAnimations(entity, instanceId, animationState);
        CoreGeoBone head = getAnimationProcessor().getBone("head");
        CoreGeoBone body = getAnimationProcessor().getBone("body");
        CoreGeoBone rightArm = getAnimationProcessor().getBone("right_arm");
        CoreGeoBone leftArm = getAnimationProcessor().getBone("left_arm");
        CoreGeoBone rightLeg = getAnimationProcessor().getBone("right_leg");

        int mask = entity.getInjuryMask();
        int hitTicks = entity.getHitReactionTicks();
        float dirX = entity.getHitDirX();

        // Procedural hit-reaction impulse on 3D bones!
        if (hitTicks > 0) {
            float strength = hitTicks / 10.0f;
            HitZone zone = entity.getLastHitZone();
            if (zone == HitZone.HEAD && head != null) {
                head.setRotX(0.65f * strength);
                head.setRotZ(0.55f * dirX * strength);
                if (body != null) body.setRotX(0.22f * strength);
            } else if (zone == HitZone.TORSO && body != null) {
                body.setRotX(-0.48f * strength);
            } else if (zone == HitZone.RIGHT_ARM && rightArm != null) {
                rightArm.setRotX(-0.75f * strength);
                rightArm.setRotZ(-0.45f * strength);
            } else if (zone == HitZone.LEFT_ARM && leftArm != null) {
                leftArm.setRotX(-0.75f * strength);
                leftArm.setRotZ(0.45f * strength);
            } else if (zone == HitZone.LEGS && rightLeg != null) {
                rightLeg.setRotX(0.65f * strength);
            }
        }

        // Permanent 3D bone deformations from broken bones!
        if (InjuryType.hasArmBreak(mask) && rightArm != null) {
            rightArm.setRotZ(-0.52f);
            rightArm.setRotX(0.28f);
        }
        if (InjuryType.DISLOCATED_SHOULDER.isPresent(mask) && leftArm != null) {
            leftArm.setRotZ(0.48f);
        }
        if (InjuryType.hasJawBreak(mask) && head != null) {
            head.setRotZ(head.getRotZ() + 0.18f);
        }
        if (InjuryType.hasLegBreak(mask) && rightLeg != null) {
            rightLeg.setRotZ(-0.22f);
        }

        // Brutal gore dismemberment flag hides head bone on lethal finisher
        if (head != null) {
            head.setHidden((entity.getDismemberMask() & 1) != 0);
        }
    }
}
