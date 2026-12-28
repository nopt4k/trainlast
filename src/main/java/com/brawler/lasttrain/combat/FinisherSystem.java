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

public class FinisherSystem {
    private static final Map<UUID, ActiveFinisher> ACTIVE = new HashMap<>();
    private static final Random RNG = new Random();

    public static class ActiveFinisher {
        public final LivingEntity target;
        public final FinisherType type;
        public final BlockPos envPos;
        public int ticksElapsed = 0;

        public ActiveFinisher(LivingEntity target, FinisherType type, BlockPos envPos) {
            this.target = target;
            this.type = type;
            this.envPos = envPos;
        }
    }

    public static boolean isInFinisher(ServerPlayerEntity player) {
        return ACTIVE.containsKey(player.getUuid());
    }

    public static void tryExecuteNearby(ServerPlayerEntity player) {
        if (isInFinisher(player)) return;
        LivingEntity target = player.getWorld().getEntitiesByClass(LivingEntity.class,
                        player.getBoundingBox().expand(3.3),
                        e -> e != player && e.isAlive() && e.distanceTo(player) <= 3.2)
                .stream()
                .filter(e -> {
                    boolean lowHp = e.getHealth() <= e.getMaxHealth() * 0.45f;
                    boolean staggered = (e instanceof RaiderEntity r && r.isStaggered());
                    return lowHp || staggered;
                })
                .min(Comparator.comparingDouble(e -> e.distanceTo(player)))
                .orElse(null);

        if (target == null) {
            player.sendMessage(Text.literal("§7Ослабь или оглуши врага (≤45% HP) для добивания [F]!"), true);
            return;
        }

        startFinisher(player, target, null);
    }

    public static void startFinisher(ServerPlayerEntity player, LivingEntity target, FinisherType forcedType) {
        BlockPos envPos = null;
        FinisherType chosen = forcedType;

        if (chosen == null) {
            // Scan surroundings for environment finisher props
            BlockPos center = target.getBlockPos();
            outer:
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        BlockPos p = center.add(dx, dy, dz);
                        BlockState bs = player.getWorld().getBlockState(p);
                        if (bs.isOf(Blocks.GLASS) || bs.isOf(Blocks.GLASS_PANE) || bs.isOf(Blocks.GRAY_STAINED_GLASS_PANE)) {
                            chosen = FinisherType.ENV_WINDOW_THROW;
                            envPos = p;
                            break outer;
                        }
                        if (bs.isOf(ModBlocks.BURNING_BARREL)) {
                            chosen = FinisherType.ENV_BARREL_BURN;
                            envPos = p;
                            break outer;
                        }
                        if (bs.isOf(ModBlocks.SUPPLY_CRATE)) {
                            chosen = FinisherType.ENV_CRATE_SMASH;
                            envPos = p;
                            break outer;
                        }
                        if (dy == 1 && bs.isSolidBlock(player.getWorld(), p) && (Math.abs(dx) == 1 || Math.abs(dz) == 1)) {
                            chosen = FinisherType.ENV_WALL_SLAM;
                            envPos = p;
                        }
                    }
                }
            }
            if (chosen == null) {
                FinisherType[] standard = {
                        FinisherType.GROUND_POUND,
                        FinisherType.UPPERCUT_LAUNCH,
                        FinisherType.CLINCH_KNEE_BARRAGE,
                        FinisherType.NECK_SNAP_SLAM,
                        FinisherType.BRUTAL_HOOK_COMBO,
                        FinisherType.CURB_STOMP
                };
                chosen = standard[RNG.nextInt(standard.length)];
            }
        }

        ACTIVE.put(player.getUuid(), new ActiveFinisher(target, chosen, envPos));
        if (target instanceof MobEntity mob) mob.setAiDisabled(true);
        player.setInvulnerable(true);
        player.sendMessage(Text.literal("§4§l[ДОБИВАНИЕ] §c" + chosen.ruLabel), true);
    }

    public static void tickServer(MinecraftServer server) {
        Iterator<Map.Entry<UUID, ActiveFinisher>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveFinisher> entry = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            ActiveFinisher af = entry.getValue();

            if (player == null || !player.isAlive() || af.target == null || !af.target.isAlive()) {
                if (player != null) player.setInvulnerable(false);
                if (af.target instanceof MobEntity mob) mob.setAiDisabled(false);
                it.remove();
                continue;
            }

            ServerWorld sw = (ServerWorld) player.getWorld();
            af.ticksElapsed++;

            // Lock positions in brutal close-up clinch
            Vec3d look = player.getRotationVec(1.0f).normalize();
            Vec3d targetPos = player.getPos().add(look.multiply(1.15));
            af.target.refreshPositionAndAngles(targetPos.x, player.getY(), targetPos.z, player.getYaw() + 180.0f, 0.0f);
            af.target.setVelocity(Vec3d.ZERO);

            // Multi-hit brutal beats during the finisher (like Ground & Pound / Knee Barrage!)
            if (af.ticksElapsed % 10 == 0 && af.ticksElapsed < af.type.durationTicks) {
                CombatSystem.spawnBloodSpray(sw, af.target.getPos().add(0, 1.35, 0), look, 20);
                sw.playSound(null, af.target.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.15f, 0.7f);
                if (af.target instanceof RaiderEntity r) {
                    r.applyLocalHit(HitZone.HEAD, af.type.signatureInjury, (af.ticksElapsed % 20 == 0) ? 1.0f : -1.0f, true);
                }
                ModPackets.sendCameraImpulse(player, 1.1f, -6.0f, (af.ticksElapsed % 20 == 0) ? 5.5f : -5.5f, 2, 0.55f);
            }

            // Final lethal blow!
            if (af.ticksElapsed >= af.type.durationTicks) {
                finishKill(player, af, sw);
                player.setInvulnerable(false);
                it.remove();
            }
        }
    }

    private static void finishKill(ServerPlayerEntity player, ActiveFinisher af, ServerWorld sw) {
        CombatSystem.playBoneCrunch(sw, af.target);
        CombatSystem.spawnBloodSpray(sw, af.target.getPos().add(0, 1.4, 0), player.getRotationVec(1.0f), 42);
        CombatSystem.placeBloodDecal(sw, af.target.getBlockPos());

        // Environment destruction + gore bone hide!
        if (af.envPos != null) {
            if (af.type == FinisherType.ENV_WINDOW_THROW) {
                sw.breakBlock(af.envPos, false);
                sw.playSound(null, af.envPos, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 1.4f, 0.8f);
            } else if (af.type == FinisherType.ENV_CRATE_SMASH) {
                sw.breakBlock(af.envPos, false);
                SupplyCrateBlock.spawnCrateLoot(sw, af.envPos);
            } else if (af.type == FinisherType.ENV_BARREL_BURN) {
                af.target.setOnFireFor(6);
            }
        }

        if (af.target instanceof RaiderEntity r) {
            r.setDismemberFlag(0); // brutal head/limb gore state on death
        }

        af.target.damage(player.getDamageSources().playerAttack(player), 250.0f);
        PlayerCombatState st = PlayerCombatState.get(player);
        st.adrenaline = Math.min(100.0f, st.adrenaline + 30.0f);
        st.knuckleBlood = 1.0f;
        st.totalBonesBroken += 2;
        st.totalKills++;
        player.heal(3.0f); // Adrenaline rush heal on finisher

        ModPackets.sendCameraImpulse(player, 1.5f, -9.0f, 7.0f, 3, 0.85f);
        ModPackets.syncPlayerState(player, false);

        // Hotline Miami surreal Witness vision every 12 kills!
        if (st.totalKills > 0 && st.totalKills % 12 == 0) {
            ModPackets.sendDialogue(player, "witness_vision_1");
        }
    }
}
