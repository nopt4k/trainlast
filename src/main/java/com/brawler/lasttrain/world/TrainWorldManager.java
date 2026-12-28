package com.brawler.lasttrain.world;

import com.brawler.lasttrain.combat.MaskType;
import com.brawler.lasttrain.combat.PlayerCombatState;
import com.brawler.lasttrain.entity.*;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModBlocks;
import com.brawler.lasttrain.registry.ModEntities;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/**
 * Manages the 4-car moving post-apocalyptic train, living passing wasteland scenery,
 * 6 rest stops, random transit events (fire, tunnel, uncoupling), and Final Station boss arena.
 */
public class TrainWorldManager {
    public enum RandomEvent {
        NONE(""),
        CABIN_FIRE("ПОЖАР В ВАГОНЕ — ДЫМ!"),
        DARK_TUNNEL("ТЁМНЫЙ ТУННЕЛЬ"),
        UNCOUPLING("ОТЦЕПКА ХВОСТОВОГО ВАГОНА!");

        public final String label;
        RandomEvent(String label) { this.label = label; }
    }

    private static final Random RNG = new Random();
    private static boolean active = false;
    private static BlockPos trainOrigin = new BlockPos(0, 72, 0);
    private static CampaignChapter currentChapter = CampaignChapter.ACT1_DEPOT_ESCAPE;
    private static int chapterTicks = 0;
    private static boolean atRestStop = false;
    private static int restTicks = 0;
    private static float trainSpeed = 0.0f; // 0.0 (stopped) .. 1.0 (full speed)
    private static int sceneryOffset = 0;
    private static RandomEvent activeEvent = RandomEvent.NONE;
    private static int eventTicks = 0;
    private static boolean bossSpawned = false;

    public static void startCampaign(ServerWorld world, ServerPlayerEntity leader) {
        active = true;
        trainOrigin = new BlockPos(0, 80, 0);
        currentChapter = CampaignChapter.ACT1_DEPOT_ESCAPE;
        chapterTicks = 0;
        atRestStop = false;
        trainSpeed = 1.0f;
        activeEvent = RandomEvent.NONE;
        bossSpawned = false;

        buildPostApocTrain(world, trainOrigin);
        clearStationPlatform(world, trainOrigin);

        leader.teleport(world, trainOrigin.getX() + 0.5, trainOrigin.getY() + 1.2, trainOrigin.getZ() + 4.5, 0.0f, 0.0f);
        leader.playSound(SoundEvents.EVENT_RAID_HORN.value(), 1.2f, 0.65f);
        ModPackets.sendDialogue(leader, currentChapter.startDialogue);
        leader.sendMessage(Text.literal("§c§l[ПОСЛЕДНИЙ ПОЕЗД] §fКампания запущена! Поезд набрал ход."), false);
    }

    public static void stopCampaign() {
        active = false;
        trainSpeed = 0.0f;
    }

    public static void jumpToChapter(ServerWorld world, ServerPlayerEntity player, int chapterNum) {
        if (!active) startCampaign(world, player);
        currentChapter = CampaignChapter.byNumber(chapterNum);
        chapterTicks = 0;
        atRestStop = false;
        activeEvent = RandomEvent.NONE;
        bossSpawned = false;

        if (currentChapter.isFinalStation) {
            enterFinalStation(world, player);
        } else {
            clearStationPlatform(world, trainOrigin);
            trainSpeed = 1.0f;
            ModPackets.sendDialogue(player, currentChapter.startDialogue);
        }
    }

    public static void forceRestStop(ServerWorld world, ServerPlayerEntity player) {
        if (!active) startCampaign(world, player);
        enterRestStop(world);
    }

    public static void triggerEvent(RandomEvent event, ServerWorld world) {
        activeEvent = event;
        eventTicks = 20 * 40; // 40 seconds
        for (ServerPlayerEntity p : world.getPlayers()) {
            p.sendMessage(Text.literal("§4§l[СОБЫТИЕ] §c" + event.label), false);
            p.playSound(SoundEvents.ENTITY_WITHER_AMBIENT, 0.9f, 0.7f);
        }
        if (event == RandomEvent.CABIN_FIRE) {
            world.setBlockState(trainOrigin.add(0, 1, 10), Blocks.FIRE.getDefaultState());
        }
    }

    public static void onThrottlePulled(ServerPlayerEntity player) {
        if (!active) {
            startCampaign((ServerWorld) player.getWorld(), player);
            return;
        }
        if (atRestStop) {
            departFromRestStop((ServerWorld) player.getWorld());
            player.sendMessage(Text.literal("§e[КАБИНА] §fДёрнул рычаг хода — поезд трогается!"), true);
        } else {
            player.sendMessage(Text.literal("§7Поезд уже идёт на полном ходу."), true);
        }
    }

    public static void tickServer(MinecraftServer server) {
        if (!active) return;
        ServerWorld world = server.getOverworld();
        if (world == null || world.getPlayers().isEmpty()) return;

        // Smooth speed transitions
        float targetSpeed = (atRestStop || currentChapter.isFinalStation) ? 0.0f : 1.0f;
        trainSpeed += (targetSpeed - trainSpeed) * 0.05f;

        if (atRestStop) {
            tickRestStop(world);
        } else if (currentChapter.isFinalStation) {
            if (!bossSpawned) {
                enterFinalStation(world, world.getPlayers().get(0));
            }
        } else {
            tickMovingTrain(world);
        }

        // Sync campaign HUD every 5 ticks
        if (world.getTime() % 5 == 0) {
            float progress = Math.min(1.0f, (float) chapterTicks / Math.max(1, currentChapter.durationTicks));
            String status = atRestStop
                    ? "ОСТАНОВКА: " + currentChapter.nextStopName + " (Рычаг в кабине — поехать)"
                    : (currentChapter.isFinalStation ? "БОЙ НА ПОСЛЕДНЕЙ СТАНЦИИ" : "В пути • " + currentChapter.nextStopName);
            for (ServerPlayerEntity p : world.getPlayers()) {
                ModPackets.sendCampaignHud(p, currentChapter.title, status, trainSpeed, progress, activeEvent.label, atRestStop);
            }
        }
    }

    private static void tickMovingTrain(ServerWorld world) {
        chapterTicks++;

        // 1. Living world scenery scrolling past the train!
        if (world.getTime() % 8 == 0) {
            scrollLivingScenery(world);
        }

        // Locomotive smoke, sparks, passing wind dust & ambient crow particles
        if (world.getTime() % 3 == 0) {
            world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    trainOrigin.getX() + 0.5, trainOrigin.getY() + 6.2, trainOrigin.getZ() + 20.5,
                    2, 0.3, 0.2, 0.6, 0.03);
            world.spawnParticles(ParticleTypes.LAVA,
                    trainOrigin.getX() + 0.5, trainOrigin.getY() + 5.8, trainOrigin.getZ() + 20.0,
                    1, 0.2, 0.2, 0.5, 0.01);
            // Passing dust along train windows
            world.spawnParticles(ParticleTypes.ASH,
                    trainOrigin.getX() + (RNG.nextBoolean() ? 5.5 : -5.5),
                    trainOrigin.getY() + 2.2,
                    trainOrigin.getZ() + RNG.nextInt(32) - 10,
                    6, 0.5, 1.5, 4.0, 0.02);
        }

        // Rail clack rhythm sound
        if (world.getTime() % 30 == 0) {
            for (ServerPlayerEntity p : world.getPlayers()) {
                p.playSound(SoundEvents.BLOCK_ANVIL_STEP, 0.35f, 0.55f);
            }
        }

        // 2. Spawn pursuing post-apocalyptic bikes & cars!
        if (chapterTicks % 240 == 80) {
            spawnPursuitVehicle(world);
        }

        // 3. Random transit events (cabin fire, dark tunnel, rear uncoupling)
        if (activeEvent != RandomEvent.NONE) {
            eventTicks--;
            tickActiveEvent(world);
            if (eventTicks <= 0) {
                activeEvent = RandomEvent.NONE;
            }
        } else if (chapterTicks > 400 && chapterTicks % 1800 == 0) {
            RandomEvent[] evs = {RandomEvent.CABIN_FIRE, RandomEvent.DARK_TUNNEL, RandomEvent.UNCOUPLING};
            triggerEvent(evs[RNG.nextInt(evs.length)], world);
        }

        // 4. Mini-bosses in Act I Ch2 & Act II Ch5
        if (!bossSpawned && chapterTicks == currentChapter.durationTicks / 2) {
            if (currentChapter == CampaignChapter.ACT1_BIKER_RUN) {
                spawnBoss(world, StationBossEntity.BossKind.BIKER_CHIEF, trainOrigin.add(0, 1, -14));
                bossSpawned = true;
            } else if (currentChapter == CampaignChapter.ACT2_RIFT_BRIDGE) {
                spawnBoss(world, StationBossEntity.BossKind.THE_BUTCHER, trainOrigin.add(0, 1, -14));
                bossSpawned = true;
            }
        }

        // 5. Arrive at Rest Stop when chapter ends!
        if (chapterTicks >= currentChapter.durationTicks) {
            enterRestStop(world);
        }
    }

    private static void tickActiveEvent(ServerWorld world) {
        if (activeEvent == RandomEvent.CABIN_FIRE && world.getTime() % 10 == 0) {
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, trainOrigin.getX(), trainOrigin.getY() + 2.0, trainOrigin.getZ() + 8, 12, 2.2, 1.0, 5.0, 0.02);
            for (ServerPlayerEntity p : world.getPlayers()) {
                PlayerCombatState st = PlayerCombatState.get(p);
                // Respirator mask protects against cabin smoke!
                if (st.activeMask != MaskType.RESPIRATOR) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 60, 0, false, false));
                }
            }
        } else if (activeEvent == RandomEvent.DARK_TUNNEL && world.getTime() % 15 == 0) {
            for (ServerPlayerEntity p : world.getPlayers()) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 45, 0, false, false));
            }
        } else if (activeEvent == RandomEvent.UNCOUPLING && eventTicks % 100 == 0) {
            for (ServerPlayerEntity p : world.getPlayers()) {
                p.sendMessage(Text.literal("§c[ТРЕВОГА] §fРейдеры отцепляют хвостовой вагон! Защити платформу!"), true);
            }
        }
    }

    private static void enterRestStop(ServerWorld world) {
        atRestStop = true;
        restTicks = 20 * 180; // 3 min rest stop (or pull throttle lever anytime to leave)
        activeEvent = RandomEvent.NONE;
        buildStationPlatform(world, trainOrigin);
        // Patch broken train windows & give rest stop dialogue
        for (ServerPlayerEntity p : world.getPlayers()) {
            p.playSound(SoundEvents.ENTITY_MINECART_RIDING, 1.0f, 0.5f);
            ModPackets.sendDialogue(p, currentChapter.stopDialogue);
            p.sendMessage(Text.literal("§a§l[ОСТАНОВКА] §f" + currentChapter.nextStopName
                    + ". Отдохни у бочки, поешь, поторгуйся или дёрни рычаг в кабине."), false);
        }
    }

    private static void tickRestStop(ServerWorld world) {
        restTicks--;
        // Campfire/burning barrel passive heal at rest stop
        if (world.getTime() % 40 == 0) {
            for (ServerPlayerEntity p : world.getPlayers()) {
                if (p.getHealth() < p.getMaxHealth()) p.heal(1.0f);
            }
        }
        if (restTicks <= 0) {
            departFromRestStop(world);
        }
    }

    private static void departFromRestStop(ServerWorld world) {
        atRestStop = false;
        clearStationPlatform(world, trainOrigin);
        repairTrainWindows(world, trainOrigin);
        currentChapter = currentChapter.next();
        chapterTicks = 0;
        bossSpawned = false;

        if (currentChapter.isFinalStation) {
            enterFinalStation(world, world.getPlayers().get(0));
        } else {
            for (ServerPlayerEntity p : world.getPlayers()) {
                p.playSound(SoundEvents.EVENT_RAID_HORN.value(), 1.2f, 0.7f);
                ModPackets.sendDialogue(p, currentChapter.startDialogue);
            }
        }
    }

    private static void enterFinalStation(ServerWorld world, ServerPlayerEntity player) {
        bossSpawned = true;
        trainSpeed = 0.0f;
        buildFinalStationArena(world, trainOrigin);
        spawnBoss(world, StationBossEntity.BossKind.IRON_WARDEN, trainOrigin.add(11, 1, 2));
        for (ServerPlayerEntity p : world.getPlayers()) {
            ModPackets.sendDialogue(p, "boss_intro");
            p.sendMessage(Text.literal("§4§l[ПОСЛЕДНЯЯ СТАНЦИЯ] §cНадзиратель ждёт тебя на перроне!"), false);
        }
    }

    private static void spawnBoss(ServerWorld world, StationBossEntity.BossKind kind, BlockPos pos) {
        StationBossEntity boss = ModEntities.STATION_BOSS.create(world);
        if (boss == null) return;
        boss.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 90.0f, 0.0f);
        boss.setupBoss(kind);
        world.spawnEntity(boss);
    }

    public static void spawnPursuitVehicle(ServerWorld world) {
        int existing = world.getEntitiesByClass(WastelandVehicleEntity.class,
                new net.minecraft.util.math.Box(trainOrigin).expand(45), e -> true).size();
        if (existing >= 3) return;

        WastelandVehicleEntity veh = ModEntities.WASTELAND_VEHICLE.create(world);
        if (veh == null) return;
        double sideX = RNG.nextBoolean() ? 7.0 : -7.0;
        veh.refreshPositionAndAngles(trainOrigin.getX() + sideX, trainOrigin.getY(), trainOrigin.getZ() - 10 + RNG.nextInt(22), 0, 0);

        WastelandVehicleEntity.VehicleType[] pool = switch (currentChapter.index) {
            case 1 -> new WastelandVehicleEntity.VehicleType[]{WastelandVehicleEntity.VehicleType.DIRT_BIKE, WastelandVehicleEntity.VehicleType.RUSTY_BUGGY};
            case 2, 3 -> new WastelandVehicleEntity.VehicleType[]{WastelandVehicleEntity.VehicleType.DIRT_BIKE, WastelandVehicleEntity.VehicleType.SIDECAR_CHOPPER, WastelandVehicleEntity.VehicleType.HEAVY_TRIKE};
            default -> WastelandVehicleEntity.VehicleType.values();
        };
        veh.configure(pool[RNG.nextInt(pool.length)]);
        world.spawnEntity(veh);
    }

    private static void scrollLivingScenery(ServerWorld world) {
        sceneryOffset = (sceneryOffset + 1) % 16;
        BlockState poleBlock = switch (currentChapter.index) {
            case 1, 2 -> Blocks.OAK_FENCE.getDefaultState();
            case 3, 4, 5 -> Blocks.BASALT.getDefaultState();
            default -> Blocks.IRON_BARS.getDefaultState();
        };
        BlockState groundBlock = switch (currentChapter.index) {
            case 1, 2 -> Blocks.SANDSTONE.getDefaultState();
            case 3, 4, 5 -> Blocks.TERRACOTTA.getDefaultState();
            default -> Blocks.CRACKED_STONE_BRICKS.getDefaultState();
        };

        // Maintain road/wasteland bed on both sides of the train so vehicles can drive and poles flash past
        for (int z = -22; z <= 26; z += 4) {
            for (int side : new int[]{-11, -7, 7, 11}) {
                BlockPos base = trainOrigin.add(side, -1, z);
                world.setBlockState(base, groundBlock);
                if (Math.abs(side) == 11) {
                    boolean isPole = ((z + sceneryOffset) & 7) == 0;
                    for (int h = 0; h < 5; h++) {
                        world.setBlockState(base.up(1 + h), isPole ? poleBlock : Blocks.AIR.getDefaultState());
                    }
                    if (isPole) {
                        world.setBlockState(base.up(6), Blocks.LANTERN.getDefaultState());
                    } else {
                        world.setBlockState(base.up(6), Blocks.AIR.getDefaultState());
                    }
                }
            }
        }
    }

    /**
     * Builds a detailed 4-car post-apocalyptic train:
     * z = -22..-10 : Open Cargo Flatbed (ideal for jumping onto pursuing bikes & cars!)
     * z = -9..4    : Brawler Passenger Car (windows, seats, radio, mirror, supply crates)
     * z = 5..15    : Armored Workshop Car (walls for slams, burning barrel)
     * z = 16..24   : Heavy Locomotive with Throttle Lever
     */
    public static void buildPostApocTrain(ServerWorld world, BlockPos origin) {
        // Clear interior & surrounding air box first
        for (int x = -14; x <= 14; x++) {
            for (int y = -1; y <= 8; y++) {
                for (int z = -26; z <= 28; z++) {
                    BlockPos p = origin.add(x, y, z);
                    if (y == -1) {
                        world.setBlockState(p, (Math.abs(x) <= 2) ? Blocks.GRAVEL.getDefaultState() : Blocks.COARSE_DIRT.getDefaultState());
                    } else {
                        world.setBlockState(p, Blocks.AIR.getDefaultState());
                    }
                }
            }
        }

        // Tracks
        for (int z = -26; z <= 28; z++) {
            world.setBlockState(origin.add(-2, 0, z), Blocks.IRON_BLOCK.getDefaultState());
            world.setBlockState(origin.add(2, 0, z), Blocks.IRON_BLOCK.getDefaultState());
        }

        // Car 1: Open Cargo Flatbed (z = -22..-10)
        for (int z = -22; z <= -10; z++) {
            for (int x = -3; x <= 3; x++) {
                world.setBlockState(origin.add(x, 0, z), Blocks.DARK_OAK_PLANKS.getDefaultState());
                if (Math.abs(x) == 3 && z % 2 == 0) {
                    world.setBlockState(origin.add(x, 1, z), Blocks.IRON_BARS.getDefaultState());
                }
            }
        }
        world.setBlockState(origin.add(-2, 1, -16), ModBlocks.SUPPLY_CRATE.getDefaultState());
        world.setBlockState(origin.add(2, 1, -13), ModBlocks.SUPPLY_CRATE.getDefaultState());

        // Car 2 & 3: Passenger Brawler Car & Workshop Car (z = -9..15)
        for (int z = -9; z <= 15; z++) {
            for (int x = -3; x <= 3; x++) {
                world.setBlockState(origin.add(x, 0, z), Blocks.POLISHED_DEEPSLATE.getDefaultState());
                world.setBlockState(origin.add(x, 4, z), Blocks.DEEPSLATE_TILES.getDefaultState());
                if (Math.abs(x) == 3) {
                    world.setBlockState(origin.add(x, 1, z), Blocks.IRON_BLOCK.getDefaultState());
                    boolean isWindow = (z % 3 != 0);
                    world.setBlockState(origin.add(x, 2, z), isWindow ? Blocks.GRAY_STAINED_GLASS_PANE.getDefaultState() : Blocks.DEEPSLATE_BRICKS.getDefaultState());
                    world.setBlockState(origin.add(x, 3, z), Blocks.IRON_BLOCK.getDefaultState());
                }
            }
            if (z % 5 == 0) {
                world.setBlockState(origin.add(0, 3, z), Blocks.SOUL_LANTERN.getDefaultState());
            }
        }

        // Interactive Train Props: Radio, Mirror, Supply Crates, Burning Barrel
        world.setBlockState(origin.add(-2, 1, 2), ModBlocks.TRAIN_RADIO.getDefaultState());
        world.setBlockState(origin.add(2, 2, 4), ModBlocks.TRAIN_MIRROR.getDefaultState());
        world.setBlockState(origin.add(-2, 1, 10), ModBlocks.SUPPLY_CRATE.getDefaultState());
        world.setBlockState(origin.add(2, 1, 12), ModBlocks.BURNING_BARREL.getDefaultState());

        // Car 4: Heavy Locomotive (z = 16..24)
        for (int z = 16; z <= 24; z++) {
            for (int x = -3; x <= 3; x++) {
                world.setBlockState(origin.add(x, 0, z), Blocks.NETHERITE_BLOCK.getDefaultState());
                world.setBlockState(origin.add(x, 4, z), Blocks.BLACKSTONE.getDefaultState());
                if (Math.abs(x) == 3 || z == 24) {
                    world.setBlockState(origin.add(x, 1, z), Blocks.BLACKSTONE.getDefaultState());
                    world.setBlockState(origin.add(x, 2, z), (z == 24 && Math.abs(x) <= 1) ? Blocks.GLASS.getDefaultState() : Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
                    world.setBlockState(origin.add(x, 3, z), Blocks.BLACKSTONE.getDefaultState());
                }
            }
        }
        // Chimney & Throttle Lever
        world.setBlockState(origin.add(0, 5, 20), Blocks.BLAST_FURNACE.getDefaultState());
        world.setBlockState(origin.add(0, 1, 22), ModBlocks.TRAIN_THROTTLE.getDefaultState());
    }

    private static void repairTrainWindows(ServerWorld world, BlockPos origin) {
        for (int z = -9; z <= 15; z++) {
            if (z % 3 != 0) {
                world.setBlockState(origin.add(-3, 2, z), Blocks.GRAY_STAINED_GLASS_PANE.getDefaultState());
                world.setBlockState(origin.add(3, 2, z), Blocks.GRAY_STAINED_GLASS_PANE.getDefaultState());
            }
        }
    }

    private static void buildStationPlatform(ServerWorld world, BlockPos origin) {
        for (int x = 5; x <= 12; x++) {
            for (int z = -12; z <= 14; z++) {
                world.setBlockState(origin.add(x, 0, z), Blocks.STONE_BRICKS.getDefaultState());
                if (x == 12 && z % 4 == 0) {
                    for (int h = 1; h <= 4; h++) world.setBlockState(origin.add(x, h, z), Blocks.DARK_OAK_FENCE.getDefaultState());
                }
                if (x >= 7) {
                    world.setBlockState(origin.add(x, 5, z), Blocks.SMOOTH_STONE_SLAB.getDefaultState());
                }
            }
        }
        world.setBlockState(origin.add(8, 1, 0), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(origin.add(9, 1, 4), ModBlocks.SUPPLY_CRATE.getDefaultState());
        world.setBlockState(origin.add(9, 1, -4), ModBlocks.SUPPLY_CRATE.getDefaultState());

        // Spawn Masked Trader NPC on platform
        StoryNpcEntity trader = ModEntities.STORY_NPC.create(world);
        if (trader != null) {
            trader.refreshPositionAndAngles(origin.getX() + 9.5, origin.getY() + 1.0, origin.getZ() + 0.5, 90.0f, 0.0f);
            trader.configure(StoryNpcEntity.NpcRole.TRADER);
            world.spawnEntity(trader);
        }
    }

    private static void clearStationPlatform(ServerWorld world, BlockPos origin) {
        for (int x = 5; x <= 14; x++) {
            for (int y = 0; y <= 6; y++) {
                for (int z = -14; z <= 16; z++) {
                    world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState());
                }
            }
        }
    }

    private static void buildFinalStationArena(ServerWorld world, BlockPos origin) {
        for (int x = 5; x <= 24; x++) {
            for (int z = -16; z <= 18; z++) {
                world.setBlockState(origin.add(x, 0, z), Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
                if (x == 24 || z == -16 || z == 18) {
                    for (int h = 1; h <= 5; h++) {
                        world.setBlockState(origin.add(x, h, z), Blocks.CRACKED_STONE_BRICKS.getDefaultState());
                    }
                }
            }
        }
        world.setBlockState(origin.add(10, 1, -10), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(origin.add(10, 1, 10), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(origin.add(18, 1, -10), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(origin.add(18, 1, 10), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(origin.add(14, 1, -6), ModBlocks.SUPPLY_CRATE.getDefaultState());
        world.setBlockState(origin.add(14, 1, 6), ModBlocks.SUPPLY_CRATE.getDefaultState());
    }
}
