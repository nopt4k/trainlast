package com.brawler.lasttrain.combat;

import com.brawler.lasttrain.block.SupplyCrateBlock;
import com.brawler.lasttrain.entity.RaiderEntity;
import com.brawler.lasttrain.entity.StationBossEntity;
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

public class CombatSystem {
    private static final Random RNG = new Random();
    public static boolean friendlyFire = false;
    public static final DustParticleEffect BLOOD_DUST = new DustParticleEffect(new Vector3f(0.70f, 0.01f, 0.02f), 1.65f);
    public static final DustParticleEffect DARK_GORE_DUST = new DustParticleEffect(new Vector3f(0.38f, 0.01f, 0.02f), 1.9f);
    public static final DustParticleEffect BONE_DUST = new DustParticleEffect(new Vector3f(0.96f, 0.94f, 0.84f), 1.15f);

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
        if (targetEntityId >= 0) {
            Entity direct = player.getWorld().getEntityById(targetEntityId);
            if (isValidTarget(player, direct) && direct.getBoundingBox().getCenter().distanceTo(eye) <= 4.8) {
                best = (LivingEntity) direct;
            }
        }

        if (best == null) {
            Box search = player.getBoundingBox().expand(4.8);
            List<LivingEntity> candidates = player.getWorld().getEntitiesByClass(LivingEntity.class, search,
                    e -> isValidTarget(player, e) && e.getBoundingBox().getCenter().distanceTo(eye) <= 4.6);

            double bestDist = Double.MAX_VALUE;
            for (LivingEntity cand : candidates) {
                var hitOpt = cand.getBoundingBox().expand(0.45).raycast(eye, reachEnd);
                if (hitOpt.isPresent()) {
                    double d = eye.distanceTo(hitOpt.get());
                    if (d < bestDist) { bestDist = d; best = cand; }
                }
            }

            if (best == null) {
                best = candidates.stream()
                        .filter(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look) > 0.28)
                        .min(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceTo(eye)))
                        .orElse(null);
            }
        }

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

        boolean isHeavyUppercut = (st.comboStep == 3);
        float baseDamage = isHeavyUppercut ? 9.5f : 6.0f;
        baseDamage += st.fistWrap.bonusDamage;
        if (st.isBeastMode()) baseDamage *= 1.35f;

        HitZone zone = HitZone.detect(player, best);
        if (zone == HitZone.HEAD) baseDamage *= 1.25f;

        // DOWNED SYSTEM: If a non-downed Raider is beaten down to <=30% HP (or would die from this punch),
        // they COLLAPSE FLAT ON THE FLOOR so you can execute them brutally with [F]!
        if (best instanceof RaiderEntity raider && !(raider instanceof StationBossEntity) && !raider.isDowned()) {
            float afterHp = raider.getHealth() - baseDamage;
            if (afterHp <= raider.getMaxHealth() * 0.30f) {
                float clampDmg = Math.max(0.5f, raider.getHealth() - 3.0f);
                raider.timeUntilRegen = 0;
                raider.hurtTime = 0;
                raider.damage(player.getDamageSources().playerAttack(player), clampDmg);
                raider.enterDownedState();
                InjuryType injury = InjuryType.pickForZone(zone, raider.getInjuryMask(), true, RNG);
                raider.applyLocalHit(zone, injury, 1.0f, false);
                playBoneCrunch((ServerWorld) player.getWorld(), raider);
                spawnBloodSpray((ServerWorld) player.getWorld(), raider.getPos().add(0, 0.5, 0), look, 28);
                player.sendMessage(Text.literal("§4§l[ПОВЕРЖЕН!] §fВраг упал на пол — жми §c[F]§f чтобы добить!"), true);
                ModPackets.sendCameraImpulse(player, 0.85f, -4.5f, 3.5f, 2, 0.4f);
                ModPackets.syncPlayerState(player, false);
                return;
            }
        }

        best.timeUntilRegen = 0;
        best.hurtTime = 0;
        boolean damaged = best.damage(player.getDamageSources().playerAttack(player), baseDamage);
        if (!damaged) {
            best.timeUntilRegen = 0;
            best.damage(player.getDamageSources().generic(), baseDamage);
        }

        st.adrenaline = Math.min(100.0f, st.adrenaline + (isHeavyUppercut ? 14.0f : 8.0f));
        st.knuckleBlood = Math.min(1.0f, st.knuckleBlood + 0.14f);

        // Don't knock downed enemies flying — keep them on the floor!
        if (!(best instanceof RaiderEntity r && r.isDowned())) {
            Vec3d kb = look.multiply(isHeavyUppercut ? 0.52 : 0.25).add(0, isHeavyUppercut ? 0.36 : 0.10, 0);
            best.setVelocity(kb);
            best.velocityModified = true;
        }

        float breakChance = (isHeavyUppercut ? 0.58f : 0.32f) * st.fistWrap.boneBreakMult * st.activeMask.boneBreakChanceMult;
        if (st.isBeastMode()) breakChance += 0.25f;
        boolean triggerBoneBreak = RNG.nextFloat() < breakChance;

        if (best instanceof RaiderEntity raider) {
            InjuryType injury = InjuryType.pickForZone(zone, raider.getInjuryMask(), triggerBoneBreak, RNG);
            float dirX = (st.comboStep % 2 == 0) ? 1.0f : -1.0f;
            raider.applyLocalHit(zone, injury, dirX, isHeavyUppercut || injury.breaksBone);

            if (injury.breaksBone) {
                st.totalBonesBroken++;
                playBoneCrunch((ServerWorld) player.getWorld(), best);
                player.sendMessage(Text.literal("§4[ОТКРЫТЫЙ ПЕРЕЛОМ] §c" + injury.ruName + "!"), true);
            }
        }

        spawnBloodSpray((ServerWorld) player.getWorld(), best.getBoundingBox().getCenter().add(0, 0.2, 0), look, isHeavyUppercut ? 28 : 16);
        if (RNG.nextFloat() < 0.55f) placeBloodDecal(player.getWorld(), best.getBlockPos());

        player.getWorld().playSound(null, best.getBlockPos(),
                isHeavyUppercut ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
                SoundCategory.PLAYERS, 1.0f, isHeavyUppercut ? 0.75f : 0.95f);

        float recoil = st.fistWrap.cameraRecoilMult;
        ModPackets.sendCameraImpulse(player,
                (isHeavyUppercut ? 0.72f : 0.34f) * recoil,
                (isHeavyUppercut ? -4.2f : -1.7f) * recoil,
                ((st.comboStep % 2 == 0) ? 2.6f : -2.6f) * recoil,
                isHeavyUppercut ? 2 : 1,
                zone == HitZone.HEAD ? 0.35f : 0.14f);

        if (!best.isAlive()) st.totalKills++;
        ModPackets.syncPlayerState(player, false);
    }

    public static void playBoneCrunch(ServerWorld world, Entity target) {
        world.playSound(null, target.getBlockPos(), SoundEvents.ENTITY_SKELETON_HURT, SoundCategory.HOSTILE, 1.35f, 0.52f);
        world.playSound(null, target.getBlockPos(), SoundEvents.BLOCK_BONE_BLOCK_BREAK, SoundCategory.HOSTILE, 1.3f, 0.70f);
        world.spawnParticles(BONE_DUST, target.getX(), target.getY() + target.getHeight() * 0.65, target.getZ(), 14, 0.24, 0.24, 0.24, 0.11);
        world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.getDefaultState()),
                target.getX(), target.getY() + target.getHeight() * 0.65, target.getZ(), 8, 0.2, 0.2, 0.2, 0.15);
    }

    public static void spawnBloodSpray(ServerWorld world, Vec3d pos, Vec3d dir, int count) {
        world.spawnParticles(BLOOD_DUST, pos.x, pos.y, pos.z, count, 0.24, 0.26, 0.24, 0.11);
        world.spawnParticles(DARK_GORE_DUST, pos.x, pos.y, pos.z, Math.max(4, count / 3), 0.20, 0.20, 0.20, 0.08);
        world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState()),
                pos.x + dir.x * 0.2, pos.y, pos.z + dir.z * 0.2, Math.max(6, count / 2), 0.2, 0.22, 0.2, 0.16);
    }

    public static void placeBloodDecal(net.minecraft.world.World world, BlockPos pos) {
        if (world.getBlockState(pos).isAir() && world.getBlockState(pos.down()).isSolidBlock(world, pos.down())) {
            world.setBlockState(pos, ModBlocks.BLOOD_STAIN.getDefaultState());
        }
    }
}
