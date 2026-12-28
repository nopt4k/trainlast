package com.brawler.lasttrain.combat;

import com.brawler.lasttrain.block.SupplyCrateBlock;
import com.brawler.lasttrain.entity.RaiderEntity;
import com.brawler.lasttrain.entity.StoryNpcEntity;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModBlocks;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Reworked bullet-proof melee hit registration:
 * - Uses client-reported targetEntityId when valid within reach (4.8 blocks)
 * - Falls back to exact expanded AABB raycast along eye look vector
 * - Falls back to generous close-range melee cone using bounding-box center
 * - Clears vanilla invulnerability frames (timeUntilRegen = 0) so rapid boxing combos ALWAYS deal damage!
 * - Co-op friendly-fire disabled by default (toggleable via /lasttrain pvp)
 */
public class CombatSystem {
    private static final Random RNG = new Random();
    public static boolean friendlyFire = false;
    public static final DustParticleEffect BLOOD_DUST = new DustParticleEffect(new Vector3f(0.74f, 0.02f, 0.02f), 1.5f);
    public static final DustParticleEffect BONE_DUST = new DustParticleEffect(new Vector3f(0.95f, 0.93f, 0.85f), 0.9f);

    public static boolean isValidTarget(ServerPlayerEntity attacker, Entity e) {
        if (!(e instanceof LivingEntity living)) return false;
        if (e == attacker || !living.isAlive()) return false;
        if (e instanceof StoryNpcEntity) return false;
        if (e instanceof PlayerEntity && !friendlyFire) return false;
        return true;
    }

    public static void handleFistPunch(ServerPlayerEntity player, int clientCombo, int targetEntityId) {
        if (FinisherSystem.isInFinisher(player)) return;

        if (GrappleHandler.isGrappling(player)) {
            GrappleHandler.slamOrThrow(player);
            return;
        }

        PlayerCombatState st = PlayerCombatState.get(player);
        long now = player.getWorld().getTime();
        if (now - st.lastPunchTick < (st.isBeastMode() ? 3 : 4)) return;
        st.lastPunchTick = now;
        st.comboStep = (clientCombo >= 0) ? clientCombo : ((st.comboStep + 1) % 4);

        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f).normalize();
        Vec3d reachEnd = eye.add(look.multiply(4.5));

        LivingEntity best = null;

        // 1. Direct client-targeted entity check (100% accurate when crosshair is on mob!)
        if (targetEntityId >= 0) {
            Entity direct = player.getWorld().getEntityById(targetEntityId);
            if (isValidTarget(player, direct) && direct.getBoundingBox().getCenter().distanceTo(eye) <= 4.8) {
                best = (LivingEntity) direct;
            }
        }

        // 2. Exact ray-to-AABB hit check along look ray
        if (best == null) {
            Box search = player.getBoundingBox().expand(4.8);
            List<LivingEntity> candidates = player.getWorld().getEntitiesByClass(LivingEntity.class, search,
                    e -> isValidTarget(player, e) && e.getBoundingBox().getCenter().distanceTo(eye) <= 4.6);

            double bestDist = Double.MAX_VALUE;
            for (LivingEntity cand : candidates) {
                Box inflated = cand.getBoundingBox().expand(0.45);
                var hitOpt = inflated.raycast(eye, reachEnd);
                if (hitOpt.isPresent()) {
                    double d = eye.distanceTo(hitOpt.get());
                    if (d < bestDist) {
                        bestDist = d;
                        best = cand;
                    }
                }
            }

            // 3. Close-range melee cone fallback (using bounding box center so tall/short mobs never miss!)
            if (best == null) {
                best = candidates.stream()
                        .filter(e -> {
                            Vec3d toCenter = e.getBoundingBox().getCenter().subtract(eye).normalize();
                            return toCenter.dotProduct(look) > 0.28;
                        })
                        .min(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceTo(eye)))
                        .orElse(null);
            }
        }

        // Smash supply crates if no mob hit
        if (best == null) {
            for (double d = 1.0; d <= 3.2; d += 0.5) {
                BlockPos bp = BlockPos.ofFloored(eye.add(look.multiply(d)));
                if (player.getWorld().getBlockState(bp).isOf(ModBlocks.SUPPLY_CRATE)) {
                    player.getWorld().breakBlock(bp, false, player);
                    SupplyCrateBlock.spawnCrateLoot(player.getWorld(), bp);
                    ModPackets.sendCameraImpulse(player, 0.35f, -2.5f, 2.0f, 1, 0.0f);
                    return;
                }
            }
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.55f, 1.35f);
            return;
        }

        // Compute fists damage & CLEAR vanilla invulnerability frames so every punch registers!
        boolean isHeavyUppercut = (st.comboStep == 3);
        float baseDamage = isHeavyUppercut ? 9.5f : 6.0f;
        baseDamage += st.fistWrap.bonusDamage;
        if (st.isBeastMode()) baseDamage *= 1.35f;

        HitZone zone = HitZone.detect(player, best);
        if (zone == HitZone.HEAD) baseDamage *= 1.25f;

        best.timeUntilRegen = 0;
        best.hurtTime = 0;
        boolean damaged = best.damage(player.getDamageSources().playerAttack(player), baseDamage);
        if (!damaged) {
            // Force-apply generic damage if a custom damage source was resisted
            best.timeUntilRegen = 0;
            best.damage(player.getDamageSources().generic(), baseDamage);
        }

        st.adrenaline = Math.min(100.0f, st.adrenaline + (isHeavyUppercut ? 14.0f : 8.0f));
        st.knuckleBlood = Math.min(1.0f, st.knuckleBlood + 0.14f);

        Vec3d kb = look.multiply(isHeavyUppercut ? 0.52 : 0.26).add(0, isHeavyUppercut ? 0.38 : 0.10, 0);
        best.setVelocity(kb);
        best.velocityModified = true;

        float breakChance = (isHeavyUppercut ? 0.48f : 0.24f) * st.fistWrap.boneBreakMult * st.activeMask.boneBreakChanceMult;
        if (st.isBeastMode()) breakChance += 0.25f;
        boolean triggerBoneBreak = RNG.nextFloat() < breakChance;

        if (best instanceof RaiderEntity raider) {
            InjuryType injury = InjuryType.pickForZone(zone, raider.getInjuryMask(), triggerBoneBreak, RNG);
            float dirX = (st.comboStep % 2 == 0) ? 1.0f : -1.0f;
            raider.applyLocalHit(zone, injury, dirX, isHeavyUppercut || injury.breaksBone);

            if (injury.breaksBone) {
                st.totalBonesBroken++;
                playBoneCrunch((ServerWorld) player.getWorld(), best);
                player.sendMessage(Text.literal("§4[ПЕРЕЛОМ] §c" + injury.ruName + "!"), true);
            }
        }

        spawnBloodSpray((ServerWorld) player.getWorld(), best.getBoundingBox().getCenter().add(0, 0.25, 0), look, isHeavyUppercut ? 24 : 14);
        if (RNG.nextFloat() < 0.45f) placeBloodDecal(player.getWorld(), best.getBlockPos());

        player.getWorld().playSound(null, best.getBlockPos(),
                isHeavyUppercut ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
                SoundCategory.PLAYERS, 1.0f, isHeavyUppercut ? 0.75f : 0.95f);

        float recoil = st.fistWrap.cameraRecoilMult;
        ModPackets.sendCameraImpulse(player,
                (isHeavyUppercut ? 0.75f : 0.36f) * recoil,
                (isHeavyUppercut ? -4.5f : -1.8f) * recoil,
                ((st.comboStep % 2 == 0) ? 2.8f : -2.8f) * recoil,
                isHeavyUppercut ? 2 : 1,
                zone == HitZone.HEAD ? 0.32f : 0.12f);

        if (!best.isAlive()) st.totalKills++;
        ModPackets.syncPlayerState(player, false);
    }

    public static void playBoneCrunch(ServerWorld world, Entity target) {
        world.playSound(null, target.getBlockPos(), SoundEvents.ENTITY_SKELETON_HURT, SoundCategory.HOSTILE, 1.25f, 0.55f);
        world.playSound(null, target.getBlockPos(), SoundEvents.BLOCK_BONE_BLOCK_BREAK, SoundCategory.HOSTILE, 1.2f, 0.75f);
        world.spawnParticles(BONE_DUST, target.getX(), target.getY() + target.getHeight() * 0.7, target.getZ(), 10, 0.2, 0.2, 0.2, 0.08);
    }

    public static void spawnBloodSpray(ServerWorld world, Vec3d pos, Vec3d dir, int count) {
        world.spawnParticles(BLOOD_DUST, pos.x, pos.y, pos.z, count, 0.22, 0.25, 0.22, 0.09);
        world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState()),
                pos.x + dir.x * 0.2, pos.y, pos.z + dir.z * 0.2, Math.max(4, count / 2), 0.18, 0.2, 0.18, 0.14);
    }

    public static void placeBloodDecal(net.minecraft.world.World world, BlockPos pos) {
        if (world.getBlockState(pos).isAir() && world.getBlockState(pos.down()).isSolidBlock(world, pos.down())) {
            world.setBlockState(pos, ModBlocks.BLOOD_STAIN.getDefaultState());
        }
    }
}
