package com.brawler.lasttrain.combat;

import com.brawler.lasttrain.block.SupplyCrateBlock;
import com.brawler.lasttrain.entity.RaiderEntity;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModBlocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/**
 * Reworked v4 Neck Chokehold Grapple:
 * - Press [G] to grab an enemy BY THE THROAT in front of you!
 * - Tap [G] again to STRANGLE them (fills choke meter + choking gasps -> strangled to death!)
 * - Press [X] to INSTANTLY SNAP THEIR NECK 180 deg with loud bone-snap crunch!
 * - Press [LMB] to SLAM them head-first into walls, windows, crates or burning barrels!
 */
public class GrappleHandler {
    private static class ChokeHold {
        final LivingEntity target;
        float chokeProgress = 0.0f; // 0.0 .. 1.0
        int holdTicks = 130;

        ChokeHold(LivingEntity target) { this.target = target; }
    }

    private static final Map<UUID, ChokeHold> HOLDS = new HashMap<>();

    public static boolean isGrappling(ServerPlayerEntity player) {
        ChokeHold h = HOLDS.get(player.getUuid());
        return h != null && h.target.isAlive();
    }

    public static void onGrapplePress(ServerPlayerEntity player) {
        // If already holding someone by the throat, tapping [G] SQUEEZES & STRANGLES them!
        if (isGrappling(player)) {
            ChokeHold h = HOLDS.get(player.getUuid());
            ServerWorld sw = (ServerWorld) player.getWorld();
            h.chokeProgress = Math.min(1.0f, h.chokeProgress + 0.24f);
            h.holdTicks = Math.min(140, h.holdTicks + 25);

            VoiceSoundEffects.playChokeGasp(sw, h.target);
            if (h.target instanceof RaiderEntity r) {
                r.applyLocalHit(HitZone.TORSO, InjuryType.CHOKE_MARKS, 0.0f, false);
            }
            ModPackets.sendCameraImpulse(player, 0.35f, 1.5f, (h.holdTicks % 2 == 0) ? 2.0f : -2.0f, 0, 0.0f);

            if (h.chokeProgress >= 1.0f) {
                // Strangled to death!
                completeChokeKill(player, h, false);
            } else {
                ModPackets.sendGrappleHud(player, true, h.chokeProgress, h.target.getName().getString());
            }
            return;
        }

        // Grab closest enemy by the neck!
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f);
        LivingEntity target = player.getWorld().getEntitiesByClass(LivingEntity.class,
                        player.getBoundingBox().expand(3.6),
                        e -> CombatSystem.isValidTarget(player, e) && e.getBoundingBox().getCenter().distanceTo(eye) <= 3.5)
                .stream()
                .filter(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look) > 0.28)
                .min(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceTo(eye)))
                .orElse(null);

        if (target == null) {
            player.sendMessage(Text.literal("§7Нет врага рядом для захвата за шею [G]."), true);
            return;
        }

        ChokeHold hold = new ChokeHold(target);
        HOLDS.put(player.getUuid(), hold);
        if (target instanceof MobEntity mob) mob.setAiDisabled(true);
        if (target instanceof RaiderEntity r) r.setChoked(true);

        ServerWorld sw = (ServerWorld) player.getWorld();
        sw.playSound(null, player.getBlockPos(), SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, SoundCategory.PLAYERS, 1.1f, 0.65f);
        VoiceSoundEffects.playChokeGasp(sw, target);
        player.sendMessage(Text.literal("§e§l[ЗАХВАТ ЗА ШЕЮ] §fТапай §a[G]§f — придушить | §c[X]§f — свернуть шею | §6[ЛКМ]§f — об стену/окно!"), true);
        ModPackets.sendGrappleHud(player, true, 0.0f, target.getName().getString());
    }

    public static void snapNeck(ServerPlayerEntity player) {
        ChokeHold h = HOLDS.get(player.getUuid());
        if (h == null || !h.target.isAlive()) return;
        completeChokeKill(player, h, true);
    }

    private static void completeChokeKill(ServerPlayerEntity player, ChokeHold h, boolean snapNeck) {
        HOLDS.remove(player.getUuid());
        LivingEntity target = h.target;
        if (target instanceof MobEntity mob) mob.setAiDisabled(false);
        if (target instanceof RaiderEntity r) r.setChoked(false);
        ModPackets.sendGrappleHud(player, false, 0.0f, "");

        ServerWorld sw = (ServerWorld) player.getWorld();
        if (snapNeck) {
            VoiceSoundEffects.playNeckSnap(sw, target);
            CombatSystem.playBoneCrunch(sw, target);
            target.setYaw(target.getYaw() + 180.0f);
            target.headYaw = target.getYaw();
            player.sendMessage(Text.literal("§4§l[ШЕЯ СВЕРНУТА!] §cРезкий хруст — враг мёртв!"), true);
            ModPackets.sendCameraImpulse(player, 1.3f, -5.0f, 10.5f, 3, 0.25f);
        } else {
            VoiceSoundEffects.playChokeGasp(sw, target);
            player.sendMessage(Text.literal("§4§l[ПРИДУШЕН!] §cВраг обмяк в твоих руках."), true);
            ModPackets.sendCameraImpulse(player, 0.65f, 3.0f, -3.5f, 2, 0.10f);
        }

        target.timeUntilRegen = 0;
        target.damage(player.getDamageSources().playerAttack(player), 250.0f);
        PlayerCombatState st = PlayerCombatState.get(player);
        st.adrenaline = Math.min(100.0f, st.adrenaline + 25.0f);
        st.totalBonesBroken += snapNeck ? 1 : 0;
        st.totalKills++;
        ModPackets.syncPlayerState(player, false);
    }

    public static void slamOrThrow(ServerPlayerEntity player) {
        ChokeHold h = HOLDS.remove(player.getUuid());
        ModPackets.sendGrappleHud(player, false, 0.0f, "");
        if (h == null || !h.target.isAlive()) return;
        LivingEntity target = h.target;
        if (target instanceof MobEntity mob) mob.setAiDisabled(false);
        if (target instanceof RaiderEntity r) r.setChoked(false);

        PlayerCombatState st = PlayerCombatState.get(player);
        Vec3d look = player.getRotationVec(1.0f);
        ServerWorld sw = (ServerWorld) player.getWorld();

        target.timeUntilRegen = 0;
        boolean smashedEnv = false;
        for (double d = 1.0; d <= 3.0; d += 0.5) {
            BlockPos check = BlockPos.ofFloored(player.getEyePos().add(look.multiply(d)));
            BlockState bs = sw.getBlockState(check);
            if (bs.isOf(Blocks.GLASS) || bs.isOf(Blocks.GLASS_PANE) || bs.isOf(Blocks.GRAY_STAINED_GLASS_PANE)) {
                sw.breakBlock(check, false);
                sw.playSound(null, check, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 1.3f, 0.85f);
                VoiceSoundEffects.playAgonyScream(sw, target);
                target.damage(player.getDamageSources().playerAttack(player), 16.0f * st.activeMask.throwDamageMult);
                if (target instanceof RaiderEntity r) r.applyLocalHit(HitZone.TORSO, InjuryType.GLASS_BACK_CUTS, 1.0f, true);
                player.sendMessage(Text.literal("§c[ОКНО ПРОБИТО] §fШвырнул врага сквозь стекло!"), true);
                smashedEnv = true;
                break;
            } else if (bs.isOf(ModBlocks.SUPPLY_CRATE)) {
                sw.breakBlock(check, false);
                SupplyCrateBlock.spawnCrateLoot(sw, check);
                VoiceSoundEffects.playAgonyScream(sw, target);
                target.damage(player.getDamageSources().playerAttack(player), 15.0f * st.activeMask.throwDamageMult);
                if (target instanceof RaiderEntity r) r.applyLocalHit(HitZone.LEGS, InjuryType.WOOD_SPLINTERS, 1.0f, true);
                smashedEnv = true;
                break;
            } else if (bs.isOf(ModBlocks.BURNING_BARREL)) {
                target.setOnFireFor(5);
                VoiceSoundEffects.playAgonyScream(sw, target);
                target.damage(player.getDamageSources().playerAttack(player), 17.0f * st.activeMask.throwDamageMult);
                if (target instanceof RaiderEntity r) r.applyLocalHit(HitZone.TORSO, InjuryType.PIPE_BURN, 1.0f, true);
                smashedEnv = true;
                break;
            } else if (bs.isSolidBlock(sw, check)) {
                sw.playSound(null, check, SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, SoundCategory.PLAYERS, 1.2f, 0.7f);
                CombatSystem.playBoneCrunch(sw, target);
                VoiceSoundEffects.playAgonyScream(sw, target);
                target.damage(player.getDamageSources().playerAttack(player), 15.5f * st.activeMask.throwDamageMult);
                if (target instanceof RaiderEntity r) r.applyLocalHit(HitZone.HEAD, InjuryType.WALL_SLAM_SCAR, 1.0f, true);
                player.sendMessage(Text.literal("§4[УДАР ОБ СТЕНУ] §cВпечатал головой в перегородку!"), true);
                smashedEnv = true;
                break;
            }
        }

        Vec3d launch = look.multiply(smashedEnv ? 0.35 : 1.35).add(0, 0.32, 0);
        target.setVelocity(launch);
        target.velocityModified = true;
        if (!smashedEnv) {
            VoiceSoundEffects.playPainScream(sw, target, true, false);
            target.damage(player.getDamageSources().playerAttack(player), 8.5f * st.activeMask.throwDamageMult);
        }
        CombatSystem.spawnBloodSpray(sw, target.getBoundingBox().getCenter(), look, 22);
        CombatSystem.placeBloodDecal(sw, target.getBlockPos());
        ModPackets.sendCameraImpulse(player, 0.8f, -4.0f, 3.5f, 2, 0.35f);
    }

    public static void tickServer(MinecraftServer server) {
        Iterator<Map.Entry<UUID, ChokeHold>> it = HOLDS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ChokeHold> entry = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            ChokeHold h = entry.getValue();
            h.holdTicks--;

            if (player == null || !player.isAlive() || !h.target.isAlive() || h.holdTicks <= 0) {
                if (h.target instanceof MobEntity mob) mob.setAiDisabled(false);
                if (h.target instanceof RaiderEntity r) r.setChoked(false);
                if (player != null) ModPackets.sendGrappleHud(player, false, 0.0f, "");
                it.remove();
                continue;
            }

            // Hold victim right in front of player's hands at throat height!
            Vec3d holdPos = player.getPos().add(player.getRotationVec(1.0f).multiply(1.05));
            h.target.refreshPositionAndAngles(holdPos.x, player.getY(), holdPos.z, player.getYaw() + 180.0f, 0.0f);
            h.target.setVelocity(Vec3d.ZERO);

            // Passive slow choke pressure while held
            if (h.holdTicks % 18 == 0) {
                h.chokeProgress = Math.min(0.95f, h.chokeProgress + 0.05f);
                VoiceSoundEffects.playChokeGasp((ServerWorld) player.getWorld(), h.target);
                ModPackets.sendGrappleHud(player, true, h.chokeProgress, h.target.getName().getString());
            }
        }
    }
}
