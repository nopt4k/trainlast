package com.brawler.lasttrain.combat;

import com.brawler.lasttrain.entity.WastelandVehicleEntity;
import com.brawler.lasttrain.network.ModPackets;
import net.minecraft.block.Blocks;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/**
 * Interactive 2-Phase Hijack QTE Mini-Game when leaping onto a speeding bike or car:
 * - Phase 1 (Balance): Tap [A] / [D] to keep the swerving needle inside the center green zone until 100%!
 * - Phase 2 (Smash & Kill): Rapidly tap [LMB] to shatter the windshield (cars) or pummel the driver (bikes),
 *   kill the driver, crash the vehicle in flames, and unlock [V] bounce back onto the train!
 */
public class VehicleHijackHandler {
    private static class HijackSession {
        final WastelandVehicleEntity vehicle;
        int phase = 1; // 1 = Balance (A/D), 2 = Smash & Kill (LMB)
        float balancePos = 0.0f; // -1.0 .. +1.0 (safe zone is -0.45 .. +0.45)
        float balanceVel = 0.0f;
        float driftDir = 1.0f;
        float progress = 0.0f; // 0.0 .. 1.0
        int outOfBoundsTicks = 0;
        int smashHits = 0;
        final int smashNeeded;
        int ticks = 0;

        HijackSession(WastelandVehicleEntity vehicle) {
            this.vehicle = vehicle;
            this.smashNeeded = vehicle.getVehicleType().isBike ? 5 : 6;
            this.driftDir = vehicle.getRandom().nextBoolean() ? 1.0f : -1.0f;
        }
    }

    private static final Map<UUID, HijackSession> SESSIONS = new HashMap<>();

    public static boolean isInMiniGame(ServerPlayerEntity player) {
        return SESSIONS.containsKey(player.getUuid());
    }

    public static void tryLeapOrBounce(ServerPlayerEntity player) {
        if (isInMiniGame(player)) return;
        PlayerCombatState st = PlayerCombatState.get(player);

        if (st.bounceBackTicks > 0) {
            st.bounceBackTicks = 0;
            Vec3d backToTrain = new Vec3d(0.0 - player.getX(), 0.0, 0.0).normalize();
            player.setVelocity(backToTrain.x * 1.05, 0.88, 0.0);
            player.velocityModified = true;
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1.0f, 0.8f);
            player.sendMessage(Text.literal("§a[ОТСКОК] §fПрыжок обратно на поезд!"), true);
            return;
        }

        WastelandVehicleEntity vehicle = player.getWorld().getEntitiesByClass(
                        WastelandVehicleEntity.class,
                        player.getBoundingBox().expand(10.5),
                        v -> v.isAlive() && !v.isCrashing() && !v.isBeingHijacked())
                .stream()
                .min(Comparator.comparingDouble(v -> v.distanceTo(player)))
                .orElse(null);

        if (vehicle == null) return;

        // Start 2-Phase Hijack QTE right on top of the vehicle!
        vehicle.setBeingHijacked(true);
        HijackSession session = new HijackSession(vehicle);
        SESSIONS.put(player.getUuid(), session);
        player.fallDistance = 0.0f;
        player.playSound(SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1.0f, 0.7f);
        player.sendMessage(Text.literal("§e§l[РАВНОВЕСИЕ!] §fТапай §a[A]§f и §a[D]§f чтобы удержаться на крыше!"), true);
        syncSession(player, session);
    }

    public static void handleInput(ServerPlayerEntity player, int action) {
        HijackSession s = SESSIONS.get(player.getUuid());
        if (s == null || !s.vehicle.isAlive() || s.vehicle.isCrashing()) return;
        ServerWorld sw = (ServerWorld) player.getWorld();

        if (s.phase == 1) {
            // Balance taps: 0 = A (push left), 1 = D (push right)
            if (action == 0) {
                s.balancePos = MathHelper.clamp(s.balancePos - 0.16f, -1.0f, 1.0f);
                s.balanceVel -= 0.025f;
            } else if (action == 1) {
                s.balancePos = MathHelper.clamp(s.balancePos + 0.16f, -1.0f, 1.0f);
                s.balanceVel += 0.025f;
            }
            syncSession(player, s);
        } else if (s.phase == 2 && action == 2) {
            // Phase 2: Rapidly tap LMB to shatter windshield & kill driver!
            s.smashHits++;
            boolean isBike = s.vehicle.getVehicleType().isBike;
            Vec3d fxPos = s.vehicle.getPos().add(0, isBike ? 1.7 : 2.1, isBike ? 0.0 : 0.7);

            if (!isBike && s.smashHits <= 3) {
                // Shattering the car windshield!
                sw.playSound(null, s.vehicle.getBlockPos(), SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 1.3f, 0.9f + s.smashHits * 0.1f);
                sw.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.GLASS.getDefaultState()),
                        fxPos.x, fxPos.y, fxPos.z, 22, 0.45, 0.25, 0.45, 0.16);
                player.sendMessage(Text.literal("§b[СТЕКЛО ТРЕСКАЕТСЯ] §fДобивай водителя §c[ЛКМ]§f! (" + s.smashHits + "/" + s.smashNeeded + ")"), true);
            } else {
                // Brutal punches directly into the driver's face!
                CombatSystem.spawnBloodSpray(sw, fxPos, player.getRotationVec(1.0f), 22);
                sw.playSound(null, s.vehicle.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.2f, 0.75f);
                player.sendMessage(Text.literal("§c[УДАР ВОДИТЕЛЮ] §fТапай §c[ЛКМ]§f! (" + s.smashHits + "/" + s.smashNeeded + ")"), true);
            }

            ModPackets.sendCameraImpulse(player, 0.85f, -5.0f, (s.smashHits % 2 == 0) ? 4.5f : -4.5f, 1, 0.3f);

            if (s.smashHits >= s.smashNeeded) {
                // VICTORY: Kill driver, crash vehicle in flames, allow instant jump back to train!
                CombatSystem.playBoneCrunch(sw, s.vehicle);
                CombatSystem.spawnBloodSpray(sw, fxPos, player.getRotationVec(1.0f), 40);
                s.vehicle.triggerHijackCrash(player);
                SESSIONS.remove(player.getUuid());
                ModPackets.sendHijackQte(player, false, 0, 0, 0, 0, 1, isBike);

                PlayerCombatState st = PlayerCombatState.get(player);
                st.adrenaline = Math.min(100.0f, st.adrenaline + 40.0f);
                st.knuckleBlood = 1.0f;
                st.totalKills++;
                st.bounceBackTicks = 60; // 3 full seconds to press [V] back onto train!
                player.sendMessage(Text.literal(isBike
                        ? "§6§l[БАЙКЕР УНИЧТОЖЕН!] §eЖми [V] чтобы отпрыгнуть обратно на поезд!"
                        : "§6§l[СТЕКЛО ПРОБИТО — ВОДИТЕЛЬ МЁРТВ!] §eЖми [V] обратно на поезд!"), true);
                ModPackets.sendCameraImpulse(player, 1.4f, -7.0f, 8.0f, 3, 0.7f);
                ModPackets.syncPlayerState(player, false);
            } else {
                syncSession(player, s);
            }
        }
    }

    public static void tickServer(MinecraftServer server) {
        Iterator<Map.Entry<UUID, HijackSession>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, HijackSession> entry = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            HijackSession s = entry.getValue();

            if (player == null || !player.isAlive() || !s.vehicle.isAlive() || s.vehicle.isCrashing()) {
                if (s.vehicle.isAlive()) s.vehicle.setBeingHijacked(false);
                if (player != null) ModPackets.sendHijackQte(player, false, 0, 0, 0, 0, 1, false);
                it.remove();
                continue;
            }

            s.ticks++;
            boolean isBike = s.vehicle.getVehicleType().isBike;
            double mountY = isBike ? 1.85 : 2.35;
            player.refreshPositionAndAngles(s.vehicle.getX(), s.vehicle.getY() + mountY, s.vehicle.getZ(), player.getYaw(), player.getPitch());
            player.setVelocity(Vec3d.ZERO);
            player.fallDistance = 0.0f;

            if (s.phase == 1) {
                // Vehicle swerves left/right — player must tap A/D to stay balanced!
                if (s.ticks % 22 == 0) {
                    s.driftDir = s.vehicle.getRandom().nextBoolean() ? 1.0f : -1.0f;
                }
                s.balanceVel = MathHelper.clamp(s.balanceVel * 0.85f + s.driftDir * 0.011f, -0.055f, 0.055f);
                s.balancePos = MathHelper.clamp(s.balancePos + s.balanceVel, -1.0f, 1.0f);

                if (Math.abs(s.balancePos) <= 0.48f) {
                    s.progress = Math.min(1.0f, s.progress + 0.022f); // ~2.3 seconds in green zone!
                    s.outOfBoundsTicks = Math.max(0, s.outOfBoundsTicks - 1);
                } else {
                    s.outOfBoundsTicks++;
                    if (s.outOfBoundsTicks > 36) {
                        // Thrown off! Give bounce back window so it's exciting, not instant unfair death
                        s.vehicle.setBeingHijacked(false);
                        PlayerCombatState st = PlayerCombatState.get(player);
                        st.bounceBackTicks = 45;
                        player.damage(player.getDamageSources().flyIntoWall(), 3.0f);
                        player.setVelocity((0.0 - player.getX() > 0 ? 0.7 : -0.7), 0.75, 0.0);
                        player.velocityModified = true;
                        player.sendMessage(Text.literal("§c[ПОТЕРЯЛ РАВНОВЕСИЕ!] §fТебя скинуло с крыши — жми [V] чтобы запрыгнуть на поезд!"), true);
                        ModPackets.sendHijackQte(player, false, 0, 0, 0, 0, 1, isBike);
                        it.remove();
                        continue;
                    }
                }

                if (s.progress >= 1.0f) {
                    s.phase = 2;
                    player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.4f);
                    player.sendMessage(Text.literal(isBike
                            ? "§a§l[УДЕРЖАЛСЯ!] §cБЫСТРО ТАПАЙ [ЛКМ] ЧТОБЫ СНЕСТИ БАЙКЕРА!"
                            : "§a§l[УДЕРЖАЛСЯ!] §cБЫСТРО ТАПАЙ [ЛКМ] ЧТОБЫ ПРОБИТЬ СТЕКЛО И УБИТЬ ВОДИТЕЛЯ!"), true);
                }
            }

            if (s.ticks % 2 == 0) {
                syncSession(player, s);
            }
        }
    }

    private static void syncSession(ServerPlayerEntity player, HijackSession s) {
        ModPackets.sendHijackQte(player, true, s.phase, s.balancePos, s.progress,
                s.smashHits, s.smashNeeded, s.vehicle.getVehicleType().isBike);
    }

    public static void tickPlayer(ServerPlayerEntity player) {
        PlayerCombatState st = PlayerCombatState.get(player);
        if (st.bounceBackTicks > 0) st.bounceBackTicks--;
        if (st.adrenaline > 0) st.adrenaline = Math.max(0.0f, st.adrenaline - 0.07f);

        if (!isInMiniGame(player) && !player.isOnGround() && player.getVelocity().y < 0.05) {
            WastelandVehicleEntity near = player.getWorld().getEntitiesByClass(
                            WastelandVehicleEntity.class,
                            player.getBoundingBox().expand(2.6),
                            v -> v.isAlive() && !v.isCrashing() && !v.isBeingHijacked())
                    .stream().findFirst().orElse(null);
            if (near != null) {
                tryLeapOrBounce(player);
            }
        }
    }
}
