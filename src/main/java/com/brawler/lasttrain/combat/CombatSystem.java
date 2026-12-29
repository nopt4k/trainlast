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
    public static final DustParticleEffect BLOOD_DUST = new DustParticleEffect(new Vector3f(0.72f, 0.01f, 0.02f), 1.65f);
    public static final DustParticleEffect DARK_GORE_DUST = new DustParticleEffect(new Vector3f(0.36f, 0.01f, 0.02f), 1.95f);
    public static final DustParticleEffect BONE_DUST = new DustParticleEffect(new Vector3f(0.96f, 0.94f, 0.84f), 1.2f);

    public static boolean isValidTarget(ServerPlayerEntity attacker, Entity e) {
        if (!(e instanceof LivingEntity living)) return false;
        if (e == attacker || !living.isAlive()) return false;
        if (e instanceof StoryNpcEntity) return false;
        if (e instanceof PlayerEntity && !friendlyFire) return false;
        return true;
    }

    public static void handleMeleeAttack(ServerPlayerEntity player, int clientCombo, int targetEntityId) {
        if (FinisherSystem.isInFinisher(player)) return;

        // If holding someone by the throat, LMB slams/throws them into walls, windows, or barrels!
        if (GrappleHandler.isGrappling(player)) {
            GrappleHandler.slamOrThrow(player);
            return;
        }

        MeleeWeaponStyle style = MeleeWeaponStyle.fromStack(player.getMainHandStack());
        PlayerCombatState st = PlayerCombatState.get(player);
        long now = player.getWorld().getTime();
        int cd = st.isBeastMode() ? Math.max(3, style.cooldownTicks - 1) : style.cooldownTicks;
        if (now - st.lastPunchTick < cd) return;
        st.lastPunchTick = now;
        st.comboStep = (clientCombo >= 0) ? clientCombo : ((st.comboStep + 1) % 4);

        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f).normalize();
        double reach = (style == MeleeWeaponStyle.BAT) ? 4.9 : 4.5;
        Vec3d reachEnd = eye.add(look.multiply(reach));

        LivingEntity best = null;
        if (targetEntityId >= 0) {
            Entity direct = player.getWorld().getEntityById(targetEntityId);
            if (isValidTarget(player, direct) && direct.getBoundingBox().getCenter().distanceTo(eye) <= reach + 0.4) {
                best = (LivingEntity) direct;
            }
        }

        if (best == null) {
            Box search = player.getBoundingBox().expand(reach + 0.4);
            List<LivingEntity> candidates = player.getWorld().getEntitiesByClass(LivingEntity.class, search,
                    e -> isValidTarget(player, e) && e.getBoundingBox().getCenter().distanceTo(eye) <= reach + 0.2);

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
            for (double d = 1.0; d <= 3.3; d += 0.5) {
                BlockPos bp = BlockPos.ofFloored(eye.add(look.multiply(d)));
                if (player.getWorld().getBlockState(bp).isOf(ModBlocks.SUPPLY_CRATE)) {
                    player.getWorld().breakBlock(bp, false, player);
                    SupplyCrateBlock.spawnCrateLoot(player.getWorld(), bp);
                    ModPackets.sendCameraImpulse(player, 0.35f, -2.5f, 2.0f, 1, 0.0f);
                    return;
                }
            }
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.65f, style == MeleeWeaponStyle.BAT ? 0.72f : 1.35f);
            return;
        }

        ServerWorld sw = (ServerWorld) player.getWorld();
        boolean isHeavy = (st.comboStep == 3);
        float baseDamage = isHeavy ? style.heavyDmg : style.lightDmg;
        if (style == MeleeWeaponStyle.FISTS || style == MeleeWeaponStyle.KNUCKLES) {
            baseDamage += st.fistWrap.bonusDamage;
        }
        if (st.isBeastMode()) baseDamage *= 1.35f;

        HitZone zone = HitZone.detect(player, best);
        if (zone == HitZone.HEAD) baseDamage *= 1.25f;

        // DOWNED SYSTEM: Beaten raiders collapse onto the floor, crawl backward & beg for mercy!
        if (best instanceof RaiderEntity raider && !(raider instanceof StationBossEntity) && !raider.isDowned()) {
            float afterHp = raider.getHealth() - baseDamage;
            if (afterHp <= raider.getMaxHealth() * 0.35f) {
                float clampDmg = Math.max(0.5f, raider.getHealth() - 3.5f);
                raider.timeUntilRegen = 0;
                raider.hurtTime = 0;
                raider.damage(player.getDamageSources().playerAttack(player), clampDmg);
                raider.enterDownedState();
                InjuryType injury = InjuryType.pickForZone(zone, raider.getInjuryMask(), true, RNG);
                raider.applyLocalHit(zone, injury, 1.0f, false);
                playBoneCrunch(sw, raider);
                spawnArterialFountain(sw, raider.getPos().add(0, 0.6, 0), look, 32);
                player.sendMessage(Text.literal("§4§l[ПОВЕРЖЕН!] §fВраг отползает и просит пощады — жми §c[X]§f или §c[ПКМ]§f чтобы добить!"), true);
                ModPackets.sendCameraImpulse(player, 0.85f, -4.5f, 3.5f, 2, 0.42f);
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

        // PAIN SCREAMS ON EVERY HIT!
        VoiceSoundEffects.playPainScream(sw, best, isHeavy || style == MeleeWeaponStyle.BAT, style.causesSlashBleed);

        st.adrenaline = Math.min(100.0f, st.adrenaline + (isHeavy ? 14.0f : 8.5f));
        st.knuckleBlood = Math.min(1.0f, st.knuckleBlood + 0.16f);

        if (!(best instanceof RaiderEntity r && r.isDowned())) {
            double kbPower = (style == MeleeWeaponStyle.BAT) ? (isHeavy ? 0.85 : 0.45) : (isHeavy ? 0.52 : 0.25);
            Vec3d kb = look.multiply(kbPower).add(0, isHeavy ? 0.36 : 0.10, 0);
            best.setVelocity(kb);
            best.velocityModified = true;
        }

        float breakChance = (isHeavy ? 0.62f : 0.34f) * style.boneBreakMult * st.fistWrap.boneBreakMult * st.activeMask.boneBreakChanceMult;
        if (st.isBeastMode()) breakChance += 0.25f;
        boolean triggerBoneBreak = RNG.nextFloat() < breakChance;

        if (best instanceof RaiderEntity raider) {
            InjuryType injury = InjuryType.pickForZone(zone, raider.getInjuryMask(), triggerBoneBreak, RNG);
            float dirX = (st.comboStep % 2 == 0) ? 1.0f : -1.0f;
            raider.applyLocalHit(zone, injury, dirX, isHeavy || injury.breaksBone);
            if (style.causesSlashBleed) {
                raider.applySlashBleed(100); // 5 sec arterial bleed!
            }
            if (injury.breaksBone) {
                st.totalBonesBroken++;
                playBoneCrunch(sw, best);
                VoiceSoundEffects.playAgonyScream(sw, best);
                player.sendMessage(Text.literal("§4[ОТКРЫТЫЙ ПЕРЕЛОМ] §c" + injury.ruName + "!"), true);
            }
        }

        // Weapon-specific impact sound & gore particles
        if (style == MeleeWeaponStyle.BAT) {
            sw.playSound(null, best.getBlockPos(), SoundEvents.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, SoundCategory.PLAYERS, 1.15f, 0.72f);
        } else if (style == MeleeWeaponStyle.KNUCKLES) {
            sw.playSound(null, best.getBlockPos(), SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, SoundCategory.PLAYERS, 0.9f, 1.15f);
        } else if (style == MeleeWeaponStyle.KNIFE) {
            spawnArterialFountain(sw, best.getBoundingBox().getCenter().add(0, 0.2, 0), look, 26);
        } else {
            sw.playSound(null, best.getBlockPos(),
                    isHeavy ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
                    SoundCategory.PLAYERS, 1.05f, isHeavy ? 0.75f : 0.95f);
        }

        spawnBloodSpray(sw, best.getBoundingBox().getCenter().add(0, 0.2, 0), look, isHeavy ? 30 : 18);
        if (RNG.nextFloat() < 0.60f) placeBloodDecal(sw, best.getBlockPos());

        float recoil = st.fistWrap.cameraRecoilMult * (style == MeleeWeaponStyle.BAT ? 1.25f : 1.0f);
        ModPackets.sendCameraImpulse(player,
                (isHeavy ? 0.75f : 0.36f) * recoil,
                (isHeavy ? -4.4f : -1.8f) * recoil,
                ((st.comboStep % 2 == 0) ? 2.8f : -2.8f) * recoil,
                isHeavy ? 2 : 1,
                zone == HitZone.HEAD ? 0.38f : 0.16f);

        if (!best.isAlive()) {
            VoiceSoundEffects.playDeathScream(sw, best);
            st.totalKills++;
        }
        ModPackets.syncPlayerState(player, false);
    }

    public static void playBoneCrunch(ServerWorld world, Entity target) {
        world.playSound(null, target.getBlockPos(), SoundEvents.ENTITY_SKELETON_HURT, SoundCategory.HOSTILE, 1.35f, 0.52f);
        world.playSound(null, target.getBlockPos(), SoundEvents.BLOCK_BONE_BLOCK_BREAK, SoundCategory.HOSTILE, 1.35f, 0.68f);
        world.spawnParticles(BONE_DUST, target.getX(), target.getY() + target.getHeight() * 0.65, target.getZ(), 16, 0.24, 0.24, 0.24, 0.12);
        world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.getDefaultState()),
                target.getX(), target.getY() + target.getHeight() * 0.65, target.getZ(), 10, 0.2, 0.2, 0.2, 0.16);
    }

    public static void spawnBloodSpray(ServerWorld world, Vec3d pos, Vec3d dir, int count) {
        world.spawnParticles(BLOOD_DUST, pos.x, pos.y, pos.z, count, 0.24, 0.26, 0.24, 0.12);
        world.spawnParticles(DARK_GORE_DUST, pos.x, pos.y, pos.z, Math.max(5, count / 3), 0.20, 0.20, 0.20, 0.08);
        world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState()),
                pos.x + dir.x * 0.2, pos.y, pos.z + dir.z * 0.2, Math.max(7, count / 2), 0.2, 0.22, 0.2, 0.18);
    }

    public static void spawnArterialFountain(ServerWorld world, Vec3d pos, Vec3d dir, int count) {
        for (int i = 0; i < count; i++) {
            double rx = (RNG.nextDouble() - 0.5) * 0.35 + dir.x * 0.4;
            double ry = 0.25 + RNG.nextDouble() * 0.45;
            double rz = (RNG.nextDouble() - 0.5) * 0.35 + dir.z * 0.4;
            world.spawnParticles(BLOOD_DUST, pos.x + rx * 0.4, pos.y + ry * 0.3, pos.z + rz * 0.4, 2, 0.06, 0.06, 0.06, 0.05);
        }
        world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState()),
                pos.x, pos.y, pos.z, count / 2, 0.22, 0.28, 0.22, 0.22);
    }

    public static void placeBloodDecal(net.minecraft.world.World world, BlockPos pos) {
        if (world.getBlockState(pos).isAir() && world.getBlockState(pos.down()).isSolidBlock(world, pos.down())) {
            world.setBlockState(pos, ModBlocks.BLOOD_STAIN.getDefaultState());
        }
    }
}
