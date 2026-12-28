package com.brawler.lasttrain.combat;

import com.brawler.lasttrain.entity.WastelandVehicleEntity;
import com.brawler.lasttrain.network.ModPackets;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;

public class VehicleHijackHandler {
    public static void tryLeapOrBounce(ServerPlayerEntity player) {
        PlayerCombatState st = PlayerCombatState.get(player);

        // Bounce back onto the train if recently hijacked a vehicle!
        if (st.bounceBackTicks > 0) {
            st.bounceBackTicks = 0;
            Vec3d backToTrain = new Vec3d(0.0 - player.getX(), 0.0, 0.0).normalize();
            player.setVelocity(backToTrain.x * 0.85, 0.78, 0.0);
            player.velocityModified = true;
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1.0f, 0.8f);
            player.sendMessage(Text.literal("§a[ОТСКОК] §fПрыжок обратно на поезд!"), true);
            return;
        }

        // Look for a nearby WastelandVehicleEntity to leap onto (soft-lock magnetism within 7 blocks)
        WastelandVehicleEntity vehicle = player.getWorld().getEntitiesByClass(
                        WastelandVehicleEntity.class,
                        player.getBoundingBox().expand(7.5),
                        v -> v.isAlive() && !v.isCrashing())
                .stream()
                .min(Comparator.comparingDouble(v -> v.distanceTo(player)))
                .orElse(null);

        if (vehicle == null) return;

        // Magnetic jump onto bike/car + brutal vehicle takedown!
        Vec3d landing = vehicle.getPos().add(0, 1.15, 0);
        player.refreshPositionAndAngles(landing.x, landing.y, landing.z, player.getYaw(), 18.0f);
        player.fallDistance = 0.0f;

        boolean isBike = vehicle.getVehicleType().isBike;
        vehicle.triggerHijackCrash(player);
        CombatSystem.spawnBloodSpray((ServerWorld) player.getWorld(), landing, player.getRotationVec(1.0f), 26);
        CombatSystem.playBoneCrunch((ServerWorld) player.getWorld(), vehicle);

        st.adrenaline = Math.min(100.0f, st.adrenaline + 35.0f);
        st.bounceBackTicks = 45; // 2.25 sec window to press Space/Jump back to train!

        player.sendMessage(Text.literal(isBike
                ? "§6§l[СНОС БАЙКЕРА!] §eВыбил водителя в прыжке! Жми [ПРОБЕЛ] чтобы отпрыгнуть на поезд!"
                : "§6§l[ШТУРМ МАШИНЫ!] §eПробил лобовое и сорвал руль! Жми [ПРОБЕЛ] обратно на поезд!"), true);

        ModPackets.sendCameraImpulse(player, 1.6f, -8.0f, 9.0f, 3, 0.6f);
        ModPackets.syncPlayerState(player, false);
    }

    public static void tickPlayer(ServerPlayerEntity player) {
        PlayerCombatState st = PlayerCombatState.get(player);
        if (st.bounceBackTicks > 0) st.bounceBackTicks--;
        if (st.adrenaline > 0) {
            st.adrenaline = Math.max(0.0f, st.adrenaline - 0.08f);
        }

        // Auto-detect airborne collision near vehicle!
        if (!player.isOnGround() && player.getVelocity().y < 0.05) {
            WastelandVehicleEntity near = player.getWorld().getEntitiesByClass(
                            WastelandVehicleEntity.class,
                            player.getBoundingBox().expand(2.2),
                            v -> v.isAlive() && !v.isCrashing())
                    .stream().findFirst().orElse(null);
            if (near != null) {
                tryLeapOrBounce(player);
            }
        }
    }
}
