package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.combat.HitZone;
import com.brawler.lasttrain.combat.InjuryType;
import com.brawler.lasttrain.entity.RaiderClass;
import com.brawler.lasttrain.entity.RaiderEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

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
        CoreGeoBone body = getAnimationProcessor().getBone("body");
        CoreGeoBone rightArm = getAnimationProcessor().getBone("right_arm");
        CoreGeoBone leftArm = getAnimationProcessor().getBone("left_arm");
        CoreGeoBone rightLeg = getAnimationProcessor().getBone("right_leg");

        // Sculpted multi-piece 3D Gore Bones!
        CoreGeoBone boneArm = getAnimationProcessor().getBone("bone_protrude_arm");
        CoreGeoBone boneLeg = getAnimationProcessor().getBone("bone_protrude_leg");
        CoreGeoBone boneRibs = getAnimationProcessor().getBone("bone_protrude_ribs");
        CoreGeoBone goreNeck = getAnimationProcessor().getBone("gore_neck_stump");

        // Visible 3D Weapon bones attached to right_arm!
        CoreGeoBone wKnife = getAnimationProcessor().getBone("weapon_knife");
        CoreGeoBone wBat = getAnimationProcessor().getBone("weapon_bat");
        CoreGeoBone wGun = getAnimationProcessor().getBone("weapon_gun");

        int mask = entity.getInjuryMask();
        int hitTicks = entity.getHitReactionTicks();
        float dirX = entity.getHitDirX();

        if (!entity.isDowned() && !entity.isChoked() && hitTicks > 0) {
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
        boolean headDestroyed = (entity.getDismemberMask() & 1) != 0;

        if (!entity.isDowned() && !entity.isChoked()) {
            if (armBroken && rightArm != null) { rightArm.setRotZ(-0.54f); rightArm.setRotX(0.30f); }
            if (InjuryType.DISLOCATED_SHOULDER.isPresent(mask) && leftArm != null) leftArm.setRotZ(0.50f);
            if (InjuryType.hasJawBreak(mask) && head != null) head.setRotZ(head.getRotZ() + 0.18f);
            if (legBroken && rightLeg != null) rightLeg.setRotZ(-0.24f);
        }

        if (boneArm != null) boneArm.setHidden(!armBroken);
        if (boneLeg != null) boneLeg.setHidden(!legBroken);
        if (boneRibs != null) boneRibs.setHidden(!ribsBroken);
        if (goreNeck != null) goreNeck.setHidden(!headDestroyed);
        if (head != null) head.setHidden(headDestroyed);

        // Show held 3D weapon matching RaiderClass unless disarmed, downed, or choked!
        boolean hasWeapon = !entity.isDisarmed() && !entity.isDowned() && !entity.isChoked();
        RaiderClass rc = entity.getRaiderClass();
        if (wKnife != null) wKnife.setHidden(!(hasWeapon && rc == RaiderClass.SCOUT));
        if (wBat != null) wBat.setHidden(!(hasWeapon && (rc == RaiderClass.BRUTE || rc == RaiderClass.HEAVY_TROOPER || rc == RaiderClass.PYRO_MANIAC)));
        if (wGun != null) wGun.setHidden(!(hasWeapon && rc.ranged));
    }
}
