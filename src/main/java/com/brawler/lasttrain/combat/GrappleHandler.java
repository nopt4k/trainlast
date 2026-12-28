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

public class GrappleHandler {
    private static final Map<UUID, LivingEntity> GRAPPLED = new HashMap<>();
    private static final Map<UUID, Integer> GRAPPLE_TICKS = new HashMap<>();

    public static boolean isGrappling(ServerPlayerEntity player) {
        LivingEntity e = GRAPPLED.get(player.getUuid());
        return e != null && e.isAlive();
    }

    public static void toggleOrThrow(ServerPlayerEntity player) {
        if (isGrappling(player)) {
            slamOrThrow(player);
            return;
        }
        // Grab closest living entity in front within 2.9 blocks
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f);
        LivingEntity target = player.getWorld().getEntitiesByClass(LivingEntity.class,
                        player.getBoundingBox().expand(3.0),
                        e -> e != player && e.isAlive() && e.distanceTo(player) <= 2.9)
                .stream()
                .filter(e -> e.getPos().add(0, 1.0, 0).subtract(eye).normalize().dotProduct(look) > 0.45)
                .min(Comparator.comparingDouble(e -> e.distanceTo(player)))
                .orElse(null);

        if (target == null) {
            player.sendMessage(Text.literal("§7Нет врага рядом для захвата."), true);
            return;
        }

        GRAPPLED.put(player.getUuid(), target);
        GRAPPLE_TICKS.put(player.getUuid(), 80); // up to 4 seconds hold
        if (target instanceof MobEntity mob) mob.setAiDisabled(true);
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, SoundCategory.PLAYERS, 1.0f, 0.7f);
        player.sendMessage(Text.literal("§e[ЗАХВАТ] §fНажми ЛКМ/G чтобы швырнуть врага об стену или окно!"), true);
    }

    public static void slamOrThrow(ServerPlayerEntity player) {
        LivingEntity target = GRAPPLED.remove(player.getUuid());
        GRAPPLE_TICKS.remove(player.getUuid());
        if (target == null || !target.isAlive()) return;
        if (target instanceof MobEntity mob) mob.setAiDisabled(false);

        PlayerCombatState st = PlayerCombatState.get(player);
        Vec3d look = player.getRotationVec(1.0f);
        ServerWorld sw = (ServerWorld) player.getWorld();

        // Check for immediate wall, glass window, crate, or burning barrel ahead
        boolean smashedEnv = false;
        for (double d = 1.0; d <= 2.8; d += 0.6) {
            BlockPos check = BlockPos.ofFloored(player.getEyePos().add(look.multiply(d)));
            BlockState bs = sw.getBlockState(check);
            if (bs.isOf(Blocks.GLASS) || bs.isOf(Blocks.GLASS_PANE) || bs.isOf(Blocks.GRAY_STAINED_GLASS_PANE)) {
                sw.breakBlock(check, false);
                sw.playSound(null, check, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 1.3f, 0.85f);
                target.damage(player.getDamageSources().playerAttack(player), 14.0f * st.activeMask.throwDamageMult);
                if (target instanceof RaiderEntity r) r.applyLocalHit(HitZone.TORSO, InjuryType.GLASS_BACK_CUTS, 1.0f, true);
                player.sendMessage(Text.literal("§c[ОКНО ПРОБИТО] §fШвырнул врага сквозь стекло!"), true);
                smashedEnv = true;
                break;
            } else if (bs.isOf(ModBlocks.SUPPLY_CRATE)) {
                sw.breakBlock(check, false);
                SupplyCrateBlock.spawnCrateLoot(sw, check);
                target.damage(player.getDamageSources().playerAttack(player), 13.0f * st.activeMask.throwDamageMult);
                if (target instanceof RaiderEntity r) r.applyLocalHit(HitZone.LEGS, InjuryType.WOOD_SPLINTERS, 1.0f, true);
                smashedEnv = true;
                break;
            } else if (bs.isOf(ModBlocks.BURNING_BARREL)) {
                target.setOnFireFor(5);
                target.damage(player.getDamageSources().playerAttack(player), 15.0f * st.activeMask.throwDamageMult);
                if (target instanceof RaiderEntity r) r.applyLocalHit(HitZone.TORSO, InjuryType.PIPE_BURN, 1.0f, true);
                smashedEnv = true;
                break;
            } else if (bs.isSolidBlock(sw, check)) {
                // Wall slam!
                sw.playSound(null, check, SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, SoundCategory.PLAYERS, 1.2f, 0.7f);
                CombatSystem.playBoneCrunch(sw, target);
                target.damage(player.getDamageSources().playerAttack(player), 13.5f * st.activeMask.throwDamageMult);
                if (target instanceof RaiderEntity r) r.applyLocalHit(HitZone.HEAD, InjuryType.WALL_SLAM_SCAR, 1.0f, true);
                player.sendMessage(Text.literal("§4[УДАР ОБ СТЕНУ] §cВпечатал головой в перегородку!"), true);
                smashedEnv = true;
                break;
            }
        }

        Vec3d launch = look.multiply(smashedEnv ? 0.35 : 1.25).add(0, 0.32, 0);
        target.setVelocity(launch);
        target.velocityModified = true;
        if (!smashedEnv) {
            target.damage(player.getDamageSources().playerAttack(player), 7.5f * st.activeMask.throwDamageMult);
        }
        CombatSystem.spawnBloodSpray(sw, target.getPos().add(0, 1.3, 0), look, 18);
        CombatSystem.placeBloodDecal(sw, target.getBlockPos());
        ModPackets.sendCameraImpulse(player, 0.9f, -4.5f, 4.0f, 2, 0.4f);
    }

    public static void tickServer(MinecraftServer server) {
        Iterator<Map.Entry<UUID, LivingEntity>> it = GRAPPLED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, LivingEntity> entry = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            LivingEntity target = entry.getValue();
            int left = GRAPPLE_TICKS.getOrDefault(entry.getKey(), 0) - 1;

            if (player == null || !player.isAlive() || target == null || !target.isAlive() || left <= 0) {
                if (target instanceof MobEntity mob) mob.setAiDisabled(false);
                it.remove();
                GRAPPLE_TICKS.remove(entry.getKey());
                continue;
            }

            GRAPPLE_TICKS.put(entry.getKey(), left);
            Vec3d holdPos = player.getPos().add(player.getRotationVec(1.0f).multiply(1.35));
            target.refreshPositionAndAngles(holdPos.x, player.getY(), holdPos.z, player.getYaw() + 180.0f, 0.0f);
            target.setVelocity(Vec3d.ZERO);
        }
    }
}
