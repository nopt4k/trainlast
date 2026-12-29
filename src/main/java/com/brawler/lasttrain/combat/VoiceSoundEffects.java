package com.brawler.lasttrain.combat;

import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

import java.util.Random;

/**
 * Gritty layered human pain screams, grunts, pleading whimpers, choking gurgles & death screams.
 */
public class VoiceSoundEffects {
    private static final Random RNG = new Random();

    public static void playPainScream(ServerWorld world, Entity victim, boolean heavy, boolean slash) {
        float pitch = 0.80f + RNG.nextFloat() * 0.34f;
        var primary = switch (RNG.nextInt(4)) {
            case 0 -> SoundEvents.ENTITY_VINDICATOR_HURT;
            case 1 -> SoundEvents.ENTITY_PILLAGER_HURT;
            case 2 -> SoundEvents.ENTITY_EVOKER_HURT;
            default -> SoundEvents.ENTITY_VILLAGER_HURT;
        };
        world.playSound(null, victim.getBlockPos(), primary, SoundCategory.HOSTILE, heavy ? 1.35f : 1.0f, pitch);
        if (heavy) {
            // Layered second lower agonizing shout on heavy hits & bone breaks!
            world.playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_PLAYER_HURT, SoundCategory.HOSTILE, 1.15f, pitch - 0.14f);
        }
        if (slash) {
            world.playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1.1f, 1.45f);
            world.playSound(null, victim.getBlockPos(), SoundEvents.BLOCK_SLIME_BLOCK_BREAK, SoundCategory.HOSTILE, 0.9f, 0.65f);
        }
    }

    public static void playAgonyScream(ServerWorld world, Entity victim) {
        float pitch = 0.72f + RNG.nextFloat() * 0.25f;
        world.playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_VINDICATOR_DEATH, SoundCategory.HOSTILE, 1.4f, pitch);
        world.playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_EVOKER_HURT, SoundCategory.HOSTILE, 1.2f, pitch + 0.18f);
    }

    public static void playDeathScream(ServerWorld world, Entity victim) {
        float pitch = 0.68f + RNG.nextFloat() * 0.28f;
        var sound = RNG.nextBoolean() ? SoundEvents.ENTITY_PILLAGER_DEATH : SoundEvents.ENTITY_VINDICATOR_DEATH;
        world.playSound(null, victim.getBlockPos(), sound, SoundCategory.HOSTILE, 1.45f, pitch);
        world.playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_EVOKER_DEATH, SoundCategory.HOSTILE, 0.9f, pitch + 0.12f);
    }

    public static void playPleadWhimper(ServerWorld world, Entity victim) {
        float pitch = 0.92f + RNG.nextFloat() * 0.26f;
        world.playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.HOSTILE, 1.0f, pitch);
    }

    public static void playChokeGasp(ServerWorld world, Entity victim) {
        float pitch = 0.65f + RNG.nextFloat() * 0.25f;
        world.playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_DROWNED_HURT, SoundCategory.HOSTILE, 1.1f, pitch);
        world.playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_PLAYER_HURT_DROWN, SoundCategory.HOSTILE, 0.95f, pitch + 0.15f);
    }

    public static void playNeckSnap(ServerWorld world, Entity victim) {
        world.playSound(null, victim.getBlockPos(), SoundEvents.BLOCK_BONE_BLOCK_BREAK, SoundCategory.HOSTILE, 1.6f, 0.55f);
        world.playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_SKELETON_DEATH, SoundCategory.HOSTILE, 1.4f, 0.52f);
        world.playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, SoundCategory.HOSTILE, 0.7f, 1.45f);
    }
}
