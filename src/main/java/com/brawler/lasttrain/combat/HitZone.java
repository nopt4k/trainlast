package com.brawler.lasttrain.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

public enum HitZone {
    HEAD,
    TORSO,
    LEFT_ARM,
    RIGHT_ARM,
    LEGS;

    public static HitZone detect(PlayerEntity attacker, Entity target) {
        Vec3d eye = attacker.getEyePos();
        Vec3d look = attacker.getRotationVec(1.0f);
        double dist = Math.max(0.4, eye.distanceTo(target.getBoundingBox().getCenter()));
        Vec3d hitPoint = eye.add(look.multiply(dist));

        double relY = (hitPoint.y - target.getY()) / Math.max(0.1, target.getHeight());
        if (relY >= 0.72) return HEAD;
        if (relY <= 0.32) return LEGS;

        Vec3d toHit = hitPoint.subtract(target.getPos()).normalize();
        Vec3d targetRight = Vec3d.fromPolar(0, target.getYaw() + 90.0f).normalize();
        double sideDot = toHit.x * targetRight.x + toHit.z * targetRight.z;
        if (sideDot > 0.38) return RIGHT_ARM;
        if (sideDot < -0.38) return LEFT_ARM;
        return TORSO;
    }
}
