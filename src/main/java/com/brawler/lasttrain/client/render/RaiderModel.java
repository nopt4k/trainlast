package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.combat.HitZone;
import com.brawler.lasttrain.combat.InjuryType;
import com.brawler.lasttrain.entity.RaiderEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * v3 RaiderModel with REAL 3D PROTRUDING BROKEN BONES & GORE:
 * - bone_protrude_arm pops out on arm fracture!
 * - bone_protrude_leg pops out on leg fracture!
 * - bone_protrude_ribs pops out on broken ribs!
 * - bone_protrude_jaw pops out on broken jaw!
 * - gore_neck_stump pops out when head is obliterated on finisher!
 */
public class RaiderModel extends GeoModel<RaiderEntity> {
    @Override
    public Identifier getModelResource(RaiderEntity animatable) {
        return new Identifier(LastTrainMod.MOD_ID, "geo/raider.geo.json");
    }

    @Override
    public Identifier getTextureResource(RaiderEntity animatable) {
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
        CoreGeoBone helmet = getAnimationProcessor().getBone("helmet");
        CoreGeoBone body = getAnimationProcessor().getBone("body");
        CoreGeoBone rightArm = getAnimationProcessor().getBone("right_arm");
        CoreGeoBone leftArm = getAnimationProcessor().getBone("left_arm");
        CoreGeoBone rightLeg = getAnimationProcessor().getBone("right_leg");
        CoreGeoBone armorPlate = getAnimationProcessor().getBone("chest_armor");

        // 3D Protruding Gore Bones!
        CoreGeoBone boneArm = getAnimationProcessor().getBone("bone_protrude_arm");
        CoreGeoBone boneLeg = getAnimationProcessor().getBone("bone_protrude_leg");
        CoreGeoBone boneRibs = getAnimationProcessor().getBone("bone_protrude_ribs");
        CoreGeoBone boneJaw = getAnimationProcessor().getBone("bone_protrude_jaw");
        CoreGeoBone goreNeck = getAnimationProcessor().getBone("gore_neck_stump");

        int mask = entity.getInjuryMask();
        int hitTicks = entity.getHitReactionTicks();
        float dirX = entity.getHitDirX();

        if (!entity.isDowned() && hitTicks > 0) {
            float strength = hitTicks / 12.0f;
            HitZone zone = entity.getLastHitZone();
            if (zone == HitZone.HEAD && head != null) {
                head.setRotX(0.68f * strength);
                head.setRotZ(0.58f * dirX * strength);
                if (body != null) body.setRotX(0.24f * strength);
            } else if (zone == HitZone.TORSO && body != null) {
                body.setRotX(-0.50f * strength);
            } else if (zone == HitZone.RIGHT_ARM && rightArm != null) {
                rightArm.setRotX(-0.78f * strength);
                rightArm.setRotZ(-0.45f * strength);
            } else if (zone == HitZone.LEFT_ARM && leftArm != null) {
                leftArm.setRotX(-0.78f * strength);
                leftArm.setRotZ(0.45f * strength);
            } else if (zone == HitZone.LEGS && rightLeg != null) {
                rightLeg.setRotX(0.68f * strength);
            }
        }

        boolean armBroken = InjuryType.hasArmBreak(mask);
        boolean legBroken = InjuryType.hasLegBreak(mask);
        boolean ribsBroken = InjuryType.hasRibBreak(mask);
        boolean jawBroken = InjuryType.hasJawBreak(mask);
        boolean headDestroyed = (entity.getDismemberMask() & 1) != 0;

        if (!entity.isDowned()) {
            if (armBroken && rightArm != null) { rightArm.setRotZ(-0.54f); rightArm.setRotX(0.30f); }
            if (InjuryType.DISLOCATED_SHOULDER.isPresent(mask) && leftArm != null) leftArm.setRotZ(0.50f);
            if (jawBroken && head != null) head.setRotZ(head.getRotZ() + 0.20f);
            if (legBroken && rightLeg != null) rightLeg.setRotZ(-0.24f);
        }

        // Toggle 3D protruding broken bones & neck gore stump!
        if (boneArm != null) boneArm.setHidden(!armBroken);
        if (boneLeg != null) boneLeg.setHidden(!legBroken);
        if (boneRibs != null) boneRibs.setHidden(!ribsBroken);
        if (boneJaw != null) boneJaw.setHidden(!jawBroken);
        if (goreNeck != null) goreNeck.setHidden(!headDestroyed);

        if (helmet != null) helmet.setHidden((entity.getDismemberMask() & 2) != 0 || headDestroyed);
        if (armorPlate != null) armorPlate.setHidden(!entity.getRaiderClass().armored || InjuryType.SHATTERED_ARMOR.isPresent(mask));
        if (head != null) head.setHidden(headDestroyed);
    }
}
