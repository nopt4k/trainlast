package com.brawler.lasttrain.client.render;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.entity.WastelandVehicleEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public class WastelandVehicleModel extends GeoModel<WastelandVehicleEntity> {
    @Override
    public Identifier getModelResource(WastelandVehicleEntity animatable) {
        return new Identifier(LastTrainMod.MOD_ID,
                animatable.getVehicleType().isBike ? "geo/wasteland_bike.geo.json" : "geo/wasteland_car.geo.json");
    }

    @Override
    public Identifier getTextureResource(WastelandVehicleEntity animatable) {
        return new Identifier(LastTrainMod.MOD_ID, "textures/entity/vehicle_" + animatable.getVehicleType().id + ".png");
    }

    @Override
    public Identifier getAnimationResource(WastelandVehicleEntity animatable) {
        return new Identifier(LastTrainMod.MOD_ID, "animations/vehicle.animation.json");
    }

    @Override
    public void setCustomAnimations(WastelandVehicleEntity entity, long instanceId, AnimationState<WastelandVehicleEntity> state) {
        super.setCustomAnimations(entity, instanceId, state);
        float spinRad = (float) Math.toRadians(entity.getWheelSpin());
        CoreGeoBone fw = getAnimationProcessor().getBone("wheel_front");
        CoreGeoBone rw = getAnimationProcessor().getBone("wheel_rear");
        CoreGeoBone chassis = getAnimationProcessor().getBone("chassis");
        CoreGeoBone driver = getAnimationProcessor().getBone("driver");
        if (fw != null) fw.setRotX(spinRad);
        if (rw != null) rw.setRotX(spinRad);
        if (driver != null) driver.setHidden(entity.isCrashing());
        if (chassis != null && entity.isCrashing()) chassis.setRotZ(spinRad * 0.45f);
    }
}
