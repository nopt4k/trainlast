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
        double dist = Math.max(0.5, eye.distanceTo(target.getPos().add(0, target.getHeight() * 0.5, 0)));
        Vec3d hitPoint = eye.add(look.multiply(dist));

        double relY = (hitPoint.y - target.getY()) / Math.max(0.1, target.getHeight());
        if (relY >= 0.76) {
            return HEAD;
        }
        if (relY <= 0.34) {
            return LEGS;
        }
        // Determine left vs right arm relative to target facing
        Vec3d toHit = hitPoint.subtract(target.getPos()).normalize();
        Vec3d targetRight = Vec3d.fromPolar(0, target.getYaw() + 90.0f).normalize();
        double sideDot = toHit.x * targetRight.x + toHit.z * targetRight.z;
        if (sideDot > 0.42) {
            return RIGHT_ARM;
        } else if (sideDot < -0.42) {
            return LEFT_ARM;
        }
        return TORSO;
    }
}
