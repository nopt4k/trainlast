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
        public final MeleeWeaponStyle style;
        public final BlockPos envPos;
        public final boolean onGround;
        public int ticksElapsed = 0;

        public ActiveFinisher(LivingEntity target, FinisherType type, MeleeWeaponStyle style, BlockPos envPos, boolean onGround) {
            this.target = target;
            this.type = type;
            this.style = style;
            this.envPos = envPos;
            this.onGround = onGround;
        }
    }

    public static boolean isInFinisher(ServerPlayerEntity player) {
        return ACTIVE.containsKey(player.getUuid());
    }

    public static void tryExecuteNearby(ServerPlayerEntity player) {
        if (isInFinisher(player)) return;
        LivingEntity target = player.getWorld().getEntitiesByClass(LivingEntity.class,
                        player.getBoundingBox().expand(4.5),
                        e -> CombatSystem.isValidTarget(player, e) && e.distanceTo(player) <= 4.3)
                .stream()
                .filter(e -> {
                    boolean downed = (e instanceof RaiderEntity r && r.isDowned());
                    boolean lowHp = e.getHealth() <= e.getMaxHealth() * 0.55f;
                    boolean staggered = (e instanceof RaiderEntity r && r.isStaggered());
                    return downed || lowHp || staggered;
                })
                .min(Comparator.comparingInt((LivingEntity e) -> (e instanceof RaiderEntity r && r.isDowned()) ? 0 : 1)
                        .thenComparingDouble(e -> e.distanceTo(player)))
                .orElse(null);

        if (target == null) {
            player.sendMessage(Text.literal("§7Ослабь врага (≤55% HP) или повали на пол, затем жми §c[X]§7 или §c[ПКМ]§7!"), true);
            return;
        }
        startFinisher(player, target, null);
    }

    public static void startFinisher(ServerPlayerEntity player, LivingEntity target, FinisherType forcedType) {
        if (isInFinisher(player)) return;
        boolean isDowned = (target instanceof RaiderEntity r && r.isDowned());
        MeleeWeaponStyle style = MeleeWeaponStyle.fromStack(player.getMainHandStack());
        BlockPos envPos = null;
        FinisherType chosen = forcedType;

        if (chosen == null) {
            // 1. Weapon-specific brutal finishers for Knuckles, Spiked Bat & Knife!
            if (style == MeleeWeaponStyle.KNUCKLES) {
                FinisherType[] pool = isDowned
                        ? new FinisherType[]{FinisherType.KNUCKLE_SKULL_CRUSH, FinisherType.KNUCKLE_RIB_SHATTER}
                        : new FinisherType[]{FinisherType.KNUCKLE_SKULL_CRUSH, FinisherType.KNUCKLE_RIB_SHATTER, FinisherType.KNUCKLE_JAW_RIP};
                chosen = pool[RNG.nextInt(pool.length)];
            } else if (style == MeleeWeaponStyle.BAT) {
                FinisherType[] pool = isDowned
                        ? new FinisherType[]{FinisherType.BAT_SKULL_CAVE, FinisherType.BAT_KNEECAP_EXECUTION}
                        : new FinisherType[]{FinisherType.BAT_HOME_RUN, FinisherType.BAT_SKULL_CAVE, FinisherType.BAT_KNEECAP_EXECUTION};
                chosen = pool[RNG.nextInt(pool.length)];
            } else if (style == MeleeWeaponStyle.KNIFE) {
                FinisherType[] pool = isDowned
                        ? new FinisherType[]{FinisherType.KNIFE_FRENZY_STABS, FinisherType.KNIFE_SKULL_IMPALE}
                        : new FinisherType[]{FinisherType.KNIFE_THROAT_SLIT, FinisherType.KNIFE_FRENZY_STABS, FinisherType.KNIFE_SKULL_IMPALE};
                chosen = pool[RNG.nextInt(pool.length)];
            } else if (isDowned) {
                FinisherType[] groundPool = {
                        FinisherType.GROUND_POUND, FinisherType.CURB_STOMP,
                        FinisherType.BRUTAL_HOOK_COMBO, FinisherType.SPINE_SLAM
                };
                chosen = groundPool[RNG.nextInt(groundPool.length)];
            } else {
                // Environment check for bare-hand finishers
                BlockPos center = target.getBlockPos();
                outer:
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = 0; dy <= 1; dy++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            BlockPos p = center.add(dx, dy, dz);
                            BlockState bs = player.getWorld().getBlockState(p);
                            if (bs.isOf(Blocks.GLASS) || bs.isOf(Blocks.GLASS_PANE) || bs.isOf(Blocks.GRAY_STAINED_GLASS_PANE)) {
                                chosen = FinisherType.ENV_WINDOW_THROW; envPos = p; break outer;
                            }
                            if (bs.isOf(ModBlocks.BURNING_BARREL)) {
                                chosen = FinisherType.ENV_BARREL_BURN; envPos = p; break outer;
                            }
                            if (bs.isOf(ModBlocks.SUPPLY_CRATE)) {
                                chosen = FinisherType.ENV_CRATE_SMASH; envPos = p; break outer;
                            }
                            if (dy == 1 && bs.isSolidBlock(player.getWorld(), p) && (Math.abs(dx) == 1 || Math.abs(dz) == 1)) {
                                chosen = FinisherType.ENV_WALL_SLAM; envPos = p;
                            }
                        }
                    }
                }
                if (chosen == null) {
                    FinisherType[] standard = {
                            FinisherType.GROUND_POUND, FinisherType.UPPERCUT_LAUNCH,
                            FinisherType.CLINCH_KNEE_BARRAGE, FinisherType.SPINE_SLAM,
                            FinisherType.BRUTAL_HOOK_COMBO, FinisherType.CURB_STOMP
                    };
                    chosen = standard[RNG.nextInt(standard.length)];
                }
            }
        }

        if (target instanceof RaiderEntity r && chosen.groundFinisher) {
            r.enterDownedState();
            isDowned = true;
        }

        ACTIVE.put(player.getUuid(), new ActiveFinisher(target, chosen, style, envPos, isDowned));
        if (target instanceof MobEntity mob) mob.setAiDisabled(true);
        player.setInvulnerable(true);
        VoiceSoundEffects.playAgonyScream((ServerWorld) player.getWorld(), target);
        ModPackets.sendFinisherAnim(player, true, style.id, true);
        player.sendMessage(Text.literal("§4§l[ДОБИВАНИЕ] §c" + chosen.ruLabel), true);
    }

    public static void tickServer(MinecraftServer server) {
        Iterator<Map.Entry<UUID, ActiveFinisher>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveFinisher> entry = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            ActiveFinisher af = entry.getValue();

            if (player == null || !player.isAlive() || af.target == null || !af.target.isAlive()) {
                if (player != null) {
                    player.setInvulnerable(false);
                    ModPackets.sendFinisherAnim(player, false, 0, false);
                }
                if (af.target instanceof MobEntity mob) mob.setAiDisabled(false);
                it.remove();
                continue;
            }

            ServerWorld sw = (ServerWorld) player.getWorld();
            af.ticksElapsed++;

            Vec3d flatLook = new Vec3d(player.getRotationVec(1.0f).x, 0, player.getRotationVec(1.0f).z);
            if (flatLook.lengthSquared() < 0.001) flatLook = new Vec3d(0, 0, 1);
            flatLook = flatLook.normalize();

            if (af.onGround) {
                Vec3d over = af.target.getPos().subtract(flatLook.multiply(0.75));
                player.refreshPositionAndAngles(over.x, af.target.getY(), over.z, player.getYaw(), 50.0f);
                af.target.setVelocity(Vec3d.ZERO);
            } else {
                Vec3d targetPos = player.getPos().add(flatLook.multiply(1.15));
                af.target.refreshPositionAndAngles(targetPos.x, player.getY(), targetPos.z, player.getYaw() + 180.0f, 0.0f);
                af.target.setVelocity(Vec3d.ZERO);
            }

            // Brutal rhythmic impact beats synced with first-person weapon/fist swing!
            if (af.ticksElapsed % 8 == 0 && af.ticksElapsed < af.type.durationTicks) {
                double hitY = af.onGround ? 0.35 : 1.35;
                if (af.style == MeleeWeaponStyle.KNIFE) {
                    CombatSystem.spawnArterialFountain(sw, af.target.getPos().add(0, hitY, 0), flatLook, 28);
                    sw.playSound(null, af.target.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1.25f, 1.45f);
                } else if (af.style == MeleeWeaponStyle.BAT) {
                    CombatSystem.spawnBloodSpray(sw, af.target.getPos().add(0, hitY, 0), flatLook, 30);
                    sw.playSound(null, af.target.getBlockPos(), SoundEvents.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, SoundCategory.PLAYERS, 1.3f, 0.68f);
                } else {
                    CombatSystem.spawnBloodSpray(sw, af.target.getPos().add(0, hitY, 0), flatLook, 28);
                    sw.playSound(null, af.target.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.2f, 0.68f);
                }
                VoiceSoundEffects.playPainScream(sw, af.target, true, af.style == MeleeWeaponStyle.KNIFE);
                if (af.target instanceof RaiderEntity r) {
                    r.applyLocalHit(HitZone.HEAD, af.type.signatureInjury, (af.ticksElapsed % 16 == 0) ? 1.0f : -1.0f, true);
                }
                ModPackets.sendFinisherAnim(player, true, af.style.id, true);
                ModPackets.sendCameraImpulse(player, 1.05f, -5.8f, (af.ticksElapsed % 16 == 0) ? 5.2f : -5.2f, 2, 0.58f);
            }

            if (af.ticksElapsed >= af.type.durationTicks) {
                finishKill(player, af, sw);
                player.setInvulnerable(false);
                ModPackets.sendFinisherAnim(player, false, 0, false);
                it.remove();
            }
        }
    }

    private static void finishKill(ServerPlayerEntity player, ActiveFinisher af, ServerWorld sw) {
        CombatSystem.playBoneCrunch(sw, af.target);
        VoiceSoundEffects.playDeathScream(sw, af.target);
        CombatSystem.spawnArterialFountain(sw, af.target.getPos().add(0, af.onGround ? 0.35 : 1.4, 0), player.getRotationVec(1.0f), 48);
        CombatSystem.placeBloodDecal(sw, af.target.getBlockPos());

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
            r.setDismemberFlag(0); // Exposes 3D spine neck stump on brutal head-crush kill!
        }

        af.target.timeUntilRegen = 0;
        af.target.damage(player.getDamageSources().playerAttack(player), 250.0f);
        PlayerCombatState st = PlayerCombatState.get(player);
        st.adrenaline = Math.min(100.0f, st.adrenaline + 34.0f);
        st.knuckleBlood = 1.0f;
        st.totalBonesBroken += 2;
        st.totalKills++;
        player.heal(3.0f);

        ModPackets.sendCameraImpulse(player, 1.4f, -7.8f, 6.5f, 3, 0.88f);
        ModPackets.syncPlayerState(player, false);

        if (st.totalKills > 0 && st.totalKills % 12 == 0) {
            ModPackets.sendDialogue(player, "witness_vision_1");
        }
    }
}
