package com.brawler.lasttrain.combat;

import com.brawler.lasttrain.block.SupplyCrateBlock;
import com.brawler.lasttrain.entity.RaiderEntity;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModBlocks;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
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

public class CombatSystem {
    private static final Random RNG = new Random();
    public static final DustParticleEffect BLOOD_DUST = new DustParticleEffect(new Vector3f(0.72f, 0.02f, 0.02f), 1.45f);
    public static final DustParticleEffect BONE_DUST = new DustParticleEffect(new Vector3f(0.95f, 0.93f, 0.85f), 0.9f);

    public static void handleFistPunch(ServerPlayerEntity player, int clientCombo) {
        if (FinisherSystem.isInFinisher(player)) return;

        // If player is currently grappling someone, punching slams/throws them into walls/windows!
        if (GrappleHandler.isGrappling(player)) {
            GrappleHandler.slamOrThrow(player);
            return;
        }

        PlayerCombatState st = PlayerCombatState.get(player);
        long now = player.getWorld().getTime();
        if (now - st.lastPunchTick < (st.isBeastMode() ? 4 : 6)) return;
        st.lastPunchTick = now;
        st.comboStep = (clientCombo >= 0) ? clientCombo : ((st.comboStep + 1) % 4);

        // Find target in front cone (~3.4 blocks)
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f);
        Box search = player.getBoundingBox().expand(3.6);
        List<LivingEntity> targets = player.getWorld().getEntitiesByClass(LivingEntity.class, search,
                e -> e != player && e.isAlive() && e.distanceTo(player) <= 3.5);

        LivingEntity best = targets.stream()
                .filter(e -> {
                    Vec3d to = e.getPos().add(0, e.getHeight() * 0.5, 0).subtract(eye).normalize();
                    return to.dotProduct(look) > 0.52;
                })
                .min(Comparator.comparingDouble(e -> e.distanceTo(player)))
                .orElse(null);

        // Smash nearby supply crate if no entity in front
        if (best == null) {
            BlockPos frontPos = BlockPos.ofFloored(eye.add(look.multiply(2.2)));
            if (player.getWorld().getBlockState(frontPos).isOf(ModBlocks.SUPPLY_CRATE)) {
                player.getWorld().breakBlock(frontPos, false, player);
                SupplyCrateBlock.spawnCrateLoot(player.getWorld(), frontPos);
                ModPackets.sendCameraImpulse(player, 0.4f, -3.0f, 2.5f, 1, 0.0f);
            } else {
                player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.55f, 1.35f);
            }
            return;
        }

        // Compute fists-only brawler damage
        boolean isHeavyUppercut = (st.comboStep == 3);
        float baseDamage = isHeavyUppercut ? 8.5f : 5.5f;
        baseDamage += st.fistWrap.bonusDamage;
        if (st.isBeastMode()) baseDamage *= 1.35f;

        HitZone zone = HitZone.detect(player, best);
        if (zone == HitZone.HEAD) baseDamage *= 1.25f;

        boolean damaged = best.damage(player.getDamageSources().playerAttack(player), baseDamage);
        if (!damaged) return;

        // Adrenaline & knuckle blood
        st.adrenaline = Math.min(100.0f, st.adrenaline + (isHeavyUppercut ? 14.0f : 8.0f));
        st.knuckleBlood = Math.min(1.0f, st.knuckleBlood + 0.14f);

        // Directional knockback & uppercut launch
        Vec3d kb = look.multiply(isHeavyUppercut ? 0.55 : 0.30).add(0, isHeavyUppercut ? 0.42 : 0.12, 0);
        best.setVelocity(kb);
        best.velocityModified = true;

        // Apply one of 32 local injuries + bone-break checks on Raiders/Bosses
        float breakChance = (isHeavyUppercut ? 0.48f : 0.22f) * st.fistWrap.boneBreakMult * st.activeMask.boneBreakChanceMult;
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

        // Blood spray + ground decal
        spawnBloodSpray((ServerWorld) player.getWorld(), best.getPos().add(0, best.getHeight() * 0.72, 0), look, isHeavyUppercut ? 22 : 12);
        if (RNG.nextFloat() < 0.45f) {
            placeBloodDecal(player.getWorld(), best.getBlockPos());
        }

        // Sound + Camera punch impulse & hit-stop
        player.getWorld().playSound(null, best.getBlockPos(),
                isHeavyUppercut ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
                SoundCategory.PLAYERS, 1.0f, isHeavyUppercut ? 0.75f : 0.95f);

        float recoil = st.fistWrap.cameraRecoilMult;
        ModPackets.sendCameraImpulse(player,
                (isHeavyUppercut ? 0.85f : 0.42f) * recoil,
                (isHeavyUppercut ? -5.5f : -2.2f) * recoil,
                ((st.comboStep % 2 == 0) ? 3.5f : -3.5f) * recoil,
                isHeavyUppercut ? 2 : 1,
                zone == HitZone.HEAD ? 0.35f : 0.12f);

        if (!best.isAlive()) {
            st.totalKills++;
        }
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
