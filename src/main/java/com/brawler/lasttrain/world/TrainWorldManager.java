package com.brawler.lasttrain.world;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.combat.MaskType;
import com.brawler.lasttrain.combat.PlayerCombatState;
import com.brawler.lasttrain.combat.VehicleHijackHandler;
import com.brawler.lasttrain.entity.*;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModBlocks;
import com.brawler.lasttrain.registry.ModEntities;
import com.brawler.lasttrain.registry.ModItems;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.PatrolEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

import java.util.List;
import java.util.Random;

public class TrainWorldManager {
    public static final RegistryKey<World> WASTELAND_DIM =
            RegistryKey.of(RegistryKeys.WORLD, new Identifier(LastTrainMod.MOD_ID, "wasteland_rails"));

    public enum RandomEvent {
        NONE(""),
        CABIN_FIRE("ПОЖАР В ВАГОНЕ — ДЫМ!"),
        DARK_TUNNEL("ТЁМНЫЙ ТУННЕЛЬ"),
        UNCOUPLING("ОТЦЕПКА ХВОСТОВОГО ВАГОНА!");

        public final String label;
        RandomEvent(String label) { this.label = label; }
    }

    private static final Random RNG = new Random();
    public static final BlockPos TRAIN_ORIGIN = new BlockPos(0, 65, 0);
    private static boolean active = false;
    private static boolean trainBuilt = false;
    private static CampaignChapter currentChapter = CampaignChapter.ACT1_DEPOT_ESCAPE;
    private static WastelandBiome currentBiome = WastelandBiome.SCORCHED_DESERT;
    private static int biomeSweepZ = 62; // Sweeps front-to-back repainting terrain blocks!
    private static int biomeTimer = 0;
    private static int chapterTicks = 0;
    private static boolean atRestStop = false;
    private static int restTicks = 0;
    private static float trainSpeed = 0.0f;
    private static RandomEvent activeEvent = RandomEvent.NONE;
    private static int eventTicks = 0;
    private static boolean bossSpawned = false;

    public static ServerWorld getTrainWorld(MinecraftServer server) {
        ServerWorld wasteland = server.getWorld(WASTELAND_DIM);
        return (wasteland != null) ? wasteland : server.getOverworld();
    }

    public static void setBiome(ServerWorld world, WastelandBiome biome, boolean announce) {
        currentBiome = biome;
        biomeSweepZ = 64; // Trigger smooth front-to-back ground repaint wave!
        biomeTimer = 0;
        if (announce) {
            for (ServerPlayerEntity p : world.getPlayers()) {
                p.sendMessage(Text.literal("§6§l[НОВЫЙ ЛАНДШАФТ] §eПоезд въезжает в зону: §f" + biome.ruName), false);
            }
        }
    }

    public static void ensurePlayerOnTrain(MinecraftServer server, ServerPlayerEntity player, boolean firstJoin) {
        server.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
        server.getGameRules().get(GameRules.DO_PATROL_SPAWNING).set(false, server);

        ServerWorld world = getTrainWorld(server);
        if (!trainBuilt) {
            buildMassiveSixCarTrain(world, TRAIN_ORIGIN);
            clearStationPlatform(world, TRAIN_ORIGIN);
            trainBuilt = true;
        }
        if (!active) {
            active = true;
            currentChapter = CampaignChapter.ACT1_DEPOT_ESCAPE;
            currentBiome = WastelandBiome.SCORCHED_DESERT;
            chapterTicks = 0;
            biomeTimer = 0;
            atRestStop = false;
            trainSpeed = 1.0f;
            activeEvent = RandomEvent.NONE;
            bossSpawned = false;
        }

        BlockPos safeSpawn = TRAIN_ORIGIN.add(0, 2, -4);
        player.setSpawnPoint(world.getRegistryKey(), safeSpawn, 0.0f, true, false);
        player.teleport(world, safeSpawn.getX() + 0.5, safeSpawn.getY(), safeSpawn.getZ() + 0.5, 0.0f, 0.0f);
        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0.0f;

        if (firstJoin) {
            if (!player.getInventory().contains(new ItemStack(ModItems.MASK_ROOSTER))) {
                player.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_ROOSTER));
                player.getInventory().offerOrDrop(new ItemStack(ModItems.SPIKED_KNUCKLES));
                player.getInventory().offerOrDrop(new ItemStack(ModItems.CANNED_STEW, 3));
                player.getInventory().offerOrDrop(new ItemStack(ModItems.MED_BANDAGE, 2));
            }
            ModPackets.syncPlayerState(player, false);
            ModPackets.sendDialogue(player, currentChapter.startDialogue);
            player.sendMessage(Text.literal("§c§l[ПОСЛЕДНИЙ ПОЕЗД v4] §fБей кулаками/кастетом/битой/ножом, души [G], добивай [X] или [ПКМ]!"), false);
        }
    }

    public static void startCampaign(MinecraftServer server) {
        server.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
        server.getGameRules().get(GameRules.DO_PATROL_SPAWNING).set(false, server);
        ServerWorld world = getTrainWorld(server);
        buildMassiveSixCarTrain(world, TRAIN_ORIGIN);
        clearStationPlatform(world, TRAIN_ORIGIN);
        trainBuilt = true;
        active = true;
        currentChapter = CampaignChapter.ACT1_DEPOT_ESCAPE;
        setBiome(world, WastelandBiome.SCORCHED_DESERT, false);
        chapterTicks = 0;
        atRestStop = false;
        trainSpeed = 1.0f;
        activeEvent = RandomEvent.NONE;
        bossSpawned = false;

        int idx = 0;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            BlockPos spawn = TRAIN_ORIGIN.add((idx % 2 == 0) ? -1 : 1, 2, -4 - idx);
            p.setSpawnPoint(world.getRegistryKey(), spawn, 0.0f, true, false);
            p.teleport(world, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0.0f, 0.0f);
            p.playSound(SoundEvents.EVENT_RAID_HORN.value(), 1.2f, 0.65f);
            ModPackets.syncPlayerState(p, false);
            ModPackets.sendDialogue(p, currentChapter.startDialogue);
            idx++;
        }
    }

    public static void stopCampaign() { active = false; trainSpeed = 0.0f; }

    public static void jumpToChapter(MinecraftServer server, int chapterNum) {
        ServerWorld world = getTrainWorld(server);
        if (!trainBuilt) { buildMassiveSixCarTrain(world, TRAIN_ORIGIN); trainBuilt = true; }
        active = true;
        currentChapter = CampaignChapter.byNumber(chapterNum);
        setBiome(world, currentChapter.defaultBiome, true);
        chapterTicks = 0;
        atRestStop = false;
        activeEvent = RandomEvent.NONE;
        bossSpawned = false;

        if (currentChapter.isFinalStation) {
            enterFinalStation(world);
        } else {
            clearStationPlatform(world, TRAIN_ORIGIN);
            trainSpeed = 1.0f;
            for (ServerPlayerEntity p : world.getPlayers()) ModPackets.sendDialogue(p, currentChapter.startDialogue);
        }
    }

    public static void forceRestStop(MinecraftServer server) {
        ServerWorld world = getTrainWorld(server);
        if (!active) startCampaign(server);
        enterRestStop(world);
    }

    public static void triggerEvent(RandomEvent event, ServerWorld world) {
        activeEvent = event;
        eventTicks = 20 * 40;
        for (ServerPlayerEntity p : world.getPlayers()) {
            p.sendMessage(Text.literal("§4§l[СОБЫТИЕ] §c" + event.label), false);
            p.playSound(SoundEvents.ENTITY_WITHER_AMBIENT, 0.9f, 0.7f);
        }
        if (event == RandomEvent.CABIN_FIRE) {
            world.setBlockState(TRAIN_ORIGIN.add(0, 2, 12), Blocks.FIRE.getDefaultState());
        }
    }

    public static void onThrottlePulled(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        if (!active) { startCampaign(server); return; }
        if (atRestStop) {
            departFromRestStop(getTrainWorld(server));
            player.sendMessage(Text.literal("§e[КАБИНА] §fДёрнул рычаг хода — поезд набирает скорость!"), true);
        } else {
            player.sendMessage(Text.literal("§7Бронепоезд уже летит на полном ходу!"), true);
        }
    }

    public static void tickServer(MinecraftServer server) {
        if (!active) return;
        ServerWorld world = getTrainWorld(server);
        if (world == null || world.getPlayers().isEmpty()) return;

        float targetSpeed = (atRestStop || currentChapter.isFinalStation) ? 0.0f : 1.0f;
        trainSpeed += (targetSpeed - trainSpeed) * 0.05f;

        if (world.getTime() % 20 == 0) {
            scrubStrayVanillaMobsOnRails(world);
        }

        // Smooth front-to-back ground block repaint sweep whenever landscape changes!
        if (biomeSweepZ >= -64) {
            repaintTerrainSlice(world, biomeSweepZ);
            repaintTerrainSlice(world, biomeSweepZ - 1);
            repaintTerrainSlice(world, biomeSweepZ - 2);
            biomeSweepZ -= 3;
        }

        if (atRestStop) {
            tickRestStop(world);
        } else if (currentChapter.isFinalStation) {
            if (!bossSpawned) enterFinalStation(world);
        } else {
            tickMovingTrain(world);
        }

        if (trainSpeed > 0.35f) {
            applyMovingGroundPhysics(world);
        }

        if (world.getTime() % 4 == 0) {
            float progress = Math.min(1.0f, (float) chapterTicks / Math.max(1, currentChapter.durationTicks));
            String status = atRestStop
                    ? "ОСТАНОВКА: " + currentChapter.nextStopName
                    : (currentChapter.isFinalStation ? "БОЙ НА ПОСЛЕДНЕЙ СТАНЦИИ" : currentBiome.ruName + " • " + Math.round(trainSpeed * 115) + " КМ/Ч");
            for (ServerPlayerEntity p : world.getPlayers()) {
                ModPackets.sendCampaignHud(p, currentChapter.title, status, trainSpeed, progress, activeEvent.label, atRestStop, currentBiome.ordinal(), currentBiome.ruName);
            }
        }
    }

    private static void repaintTerrainSlice(ServerWorld world, int relZ) {
        if (relZ < -64 || relZ > 64) return;
        for (int x = -28; x <= 28; x++) {
            if (Math.abs(x) <= 4) continue; // Keep track gravel bed untouched
            BlockPos bp = TRAIN_ORIGIN.add(x, -1, relZ);
            BlockState bs = ((Math.abs(x * 7 + relZ * 3) % 5) == 0) ? currentBiome.groundSecondary : currentBiome.groundPrimary;
            world.setBlockState(bp, bs, 2);
        }
    }

    private static void scrubStrayVanillaMobsOnRails(ServerWorld world) {
        Box wideArea = new Box(TRAIN_ORIGIN.add(-90, -4, -120), TRAIN_ORIGIN.add(90, 24, 130));
        for (HostileEntity h : world.getEntitiesByClass(HostileEntity.class, wideArea, e -> !(e instanceof RaiderEntity))) h.discard();
        for (PatrolEntity p : world.getEntitiesByClass(PatrolEntity.class, wideArea, e -> true)) p.discard();
        if (!atRestStop && !currentChapter.isFinalStation) {
            for (RaiderEntity r : world.getEntitiesByClass(RaiderEntity.class, wideArea, e -> !(e instanceof StationBossEntity))) {
                if (r.getZ() > TRAIN_ORIGIN.getZ() + 58.0 || r.getZ() < TRAIN_ORIGIN.getZ() - 62.0 || Math.abs(r.getX() - TRAIN_ORIGIN.getX()) > 24.0) {
                    r.discard();
                }
            }
        }
    }

    private static void applyMovingGroundPhysics(ServerWorld world) {
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.isCreative() || p.isSpectator()) continue;
            if (VehicleHijackHandler.isInMiniGame(p)) continue;
            PlayerCombatState st = PlayerCombatState.get(p);
            if (st.bounceBackTicks > 0) continue;

            boolean onTrainFootprint = Math.abs(p.getX() - TRAIN_ORIGIN.getX()) <= 4.9
                    && p.getZ() >= TRAIN_ORIGIN.getZ() - 56.0
                    && p.getZ() <= TRAIN_ORIGIN.getZ() + 58.0
                    && p.getY() >= TRAIN_ORIGIN.getY() + 0.8;

            if (!onTrainFootprint && p.getY() <= TRAIN_ORIGIN.getY() + 0.6) {
                Vec3d v = p.getVelocity();
                p.setVelocity(v.x * 0.7, Math.max(v.y, 0.14), -1.65 * trainSpeed);
                p.velocityModified = true;
                if (world.getTime() % 8 == 0) {
                    p.damage(world.getDamageSources().flyIntoWall(), 3.0f);
                    world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX(), p.getY() + 0.2, p.getZ(), 6, 0.3, 0.1, 0.3, 0.04);
                    p.sendMessage(Text.literal("§4§l[ОПАСНОСТЬ] §cПоезд летит на скорости! Возвращайся на борт!"), true);
                }
                if (p.getZ() < TRAIN_ORIGIN.getZ() - 74.0) {
                    p.damage(world.getDamageSources().flyIntoWall(), 4.0f);
                    p.teleport(world, TRAIN_ORIGIN.getX() + 0.5, TRAIN_ORIGIN.getY() + 2.2, TRAIN_ORIGIN.getZ() - 48.0, 0.0f, 0.0f);
                    p.sendMessage(Text.literal("§cЕдва успел зацепиться за хвостовую платформу!"), true);
                }
            }
        }

        Box trackArea = new Box(TRAIN_ORIGIN.add(-30, -2, -80), TRAIN_ORIGIN.add(30, 4, 70));
        List<RaiderEntity> fallen = world.getEntitiesByClass(RaiderEntity.class, trackArea, r -> {
            if (r instanceof StationBossEntity) return false;
            boolean onTrain = Math.abs(r.getX() - TRAIN_ORIGIN.getX()) <= 5.0
                    && r.getZ() >= TRAIN_ORIGIN.getZ() - 56.0
                    && r.getZ() <= TRAIN_ORIGIN.getZ() + 58.0
                    && r.getY() >= TRAIN_ORIGIN.getY() + 0.8;
            return !onTrain && r.getY() <= TRAIN_ORIGIN.getY() + 0.8;
        });
        for (RaiderEntity r : fallen) {
            r.setVelocity(r.getVelocity().x * 0.5, 0.14, -2.1 * trainSpeed);
            r.velocityModified = true;
            if (r.getZ() < TRAIN_ORIGIN.getZ() - 60.0) r.discard();
            else if (world.getTime() % 8 == 0) r.damage(world.getDamageSources().flyIntoWall(), 6.0f);
        }
    }

    private static void tickMovingTrain(ServerWorld world) {
        chapterTicks++;
        biomeTimer++;

        // Automatically transition to a new landscape biome every 65 seconds!
        if (biomeTimer >= 20 * 65) {
            setBiome(world, currentBiome.next(), true);
        }

        // Gently advance time of day so sunset/night/dawn shift across the journey
        if (world.getTime() % 2 == 0) {
            world.setTimeOfDay((world.getTimeOfDay() + 3) % 24000);
        }

        if (world.getTime() % 2 == 0) {
            world.spawnParticles(ParticleTypes.LARGE_SMOKE,
                    TRAIN_ORIGIN.getX() + 0.5, TRAIN_ORIGIN.getY() + 7.5, TRAIN_ORIGIN.getZ() + 50.5,
                    3, 0.35, 0.25, 0.4, 0.02);
            world.spawnParticles(ParticleTypes.FLAME,
                    TRAIN_ORIGIN.getX() + 0.5, TRAIN_ORIGIN.getY() + 7.0, TRAIN_ORIGIN.getZ() + 50.5,
                    2, 0.2, 0.2, 0.3, 0.02);

            // Biome-specific atmospheric particles rushing past!
            var atmParticle = switch (currentBiome) {
                case NUCLEAR_WINTER -> ParticleTypes.SNOWFLAKE;
                case TOXIC_INDUSTRIAL -> ParticleTypes.SPORE_BLOSSOM_AIR;
                case DEAD_CITY -> ParticleTypes.WHITE_ASH;
                default -> ParticleTypes.ASH;
            };
            for (ServerPlayerEntity p : world.getPlayers()) {
                for (int i = 0; i < 4; i++) {
                    double side = RNG.nextBoolean() ? (6.0 + RNG.nextDouble() * 9.0) : -(6.0 + RNG.nextDouble() * 9.0);
                    double pz = p.getZ() + 18.0 + RNG.nextDouble() * 14.0;
                    double py = TRAIN_ORIGIN.getY() + 0.8 + RNG.nextDouble() * 5.5;
                    world.spawnParticles(atmParticle, TRAIN_ORIGIN.getX() + side, py, pz, 1, 0, 0, -1.6, 0.35);
                }
            }
        }

        if (world.getTime() % 24 == 0 || world.getTime() % 24 == 5) {
            for (ServerPlayerEntity p : world.getPlayers()) p.playSound(SoundEvents.BLOCK_ANVIL_STEP, 0.30f, 0.52f);
        }

        int maxVehicles = 2 + world.getPlayers().size();
        if (chapterTicks % 220 == 70) spawnPursuitVehicle(world, maxVehicles);

        if (activeEvent != RandomEvent.NONE) {
            eventTicks--;
            tickActiveEvent(world);
            if (eventTicks <= 0) activeEvent = RandomEvent.NONE;
        } else if (chapterTicks > 500 && chapterTicks % 1800 == 0) {
            RandomEvent[] evs = {RandomEvent.CABIN_FIRE, RandomEvent.DARK_TUNNEL, RandomEvent.UNCOUPLING};
            triggerEvent(evs[RNG.nextInt(evs.length)], world);
        }

        if (!bossSpawned && chapterTicks == currentChapter.durationTicks / 2) {
            if (currentChapter == CampaignChapter.ACT1_BIKER_RUN) {
                spawnBoss(world, StationBossEntity.BossKind.BIKER_CHIEF, TRAIN_ORIGIN.add(0, 2, -42));
                bossSpawned = true;
            } else if (currentChapter == CampaignChapter.ACT2_RIFT_BRIDGE) {
                spawnBoss(world, StationBossEntity.BossKind.THE_BUTCHER, TRAIN_ORIGIN.add(0, 2, -42));
                bossSpawned = true;
            }
        }

        if (chapterTicks >= currentChapter.durationTicks) enterRestStop(world);
    }

    private static void tickActiveEvent(ServerWorld world) {
        if (activeEvent == RandomEvent.CABIN_FIRE && world.getTime() % 10 == 0) {
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, TRAIN_ORIGIN.getX(), TRAIN_ORIGIN.getY() + 3.0, TRAIN_ORIGIN.getZ() + 12, 14, 2.5, 1.2, 6.0, 0.02);
            for (ServerPlayerEntity p : world.getPlayers()) {
                if (PlayerCombatState.get(p).activeMask != MaskType.RESPIRATOR) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 60, 0, false, false));
                }
            }
        } else if (activeEvent == RandomEvent.DARK_TUNNEL && world.getTime() % 15 == 0) {
            for (ServerPlayerEntity p : world.getPlayers()) p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 45, 0, false, false));
        } else if (activeEvent == RandomEvent.UNCOUPLING && eventTicks % 100 == 0) {
            for (ServerPlayerEntity p : world.getPlayers()) p.sendMessage(Text.literal("§c[ТРЕВОГА] §fРейдеры отцепляют хвостовую платформу!"), true);
        }
    }

    private static void enterRestStop(ServerWorld world) {
        atRestStop = true;
        restTicks = 20 * 180;
        activeEvent = RandomEvent.NONE;
        buildStationPlatform(world, TRAIN_ORIGIN);
        for (ServerPlayerEntity p : world.getPlayers()) {
            p.playSound(SoundEvents.ENTITY_MINECART_RIDING, 1.0f, 0.5f);
            ModPackets.sendDialogue(p, currentChapter.stopDialogue);
            p.sendMessage(Text.literal("§a§l[ОСТАНОВКА] §f" + currentChapter.nextStopName + ". Можешь выйти на перрон!"), false);
        }
    }

    private static void tickRestStop(ServerWorld world) {
        restTicks--;
        if (world.getTime() % 40 == 0) {
            for (ServerPlayerEntity p : world.getPlayers()) if (p.getHealth() < p.getMaxHealth()) p.heal(1.0f);
        }
        if (restTicks <= 0) departFromRestStop(world);
    }

    private static void departFromRestStop(ServerWorld world) {
        atRestStop = false;
        clearStationPlatform(world, TRAIN_ORIGIN);
        repairTrainWindows(world, TRAIN_ORIGIN);
        currentChapter = currentChapter.next();
        setBiome(world, currentChapter.defaultBiome, true);
        chapterTicks = 0;
        bossSpawned = false;

        if (currentChapter.isFinalStation) enterFinalStation(world);
        else {
            for (ServerPlayerEntity p : world.getPlayers()) {
                p.playSound(SoundEvents.EVENT_RAID_HORN.value(), 1.2f, 0.7f);
                ModPackets.sendDialogue(p, currentChapter.startDialogue);
            }
        }
    }

    private static void enterFinalStation(ServerWorld world) {
        bossSpawned = true;
        trainSpeed = 0.0f;
        buildFinalStationArena(world, TRAIN_ORIGIN);
        spawnBoss(world, StationBossEntity.BossKind.IRON_WARDEN, TRAIN_ORIGIN.add(14, 2, 0));
        for (ServerPlayerEntity p : world.getPlayers()) {
            ModPackets.sendDialogue(p, "boss_intro");
            p.sendMessage(Text.literal("§4§l[ПОСЛЕДНЯЯ СТАНЦИЯ] §cНадзиратель ждёт вас на перроне!"), false);
        }
    }

    private static void spawnBoss(ServerWorld world, StationBossEntity.BossKind kind, BlockPos pos) {
        StationBossEntity boss = ModEntities.STATION_BOSS.create(world);
        if (boss == null) return;
        boss.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 90.0f, 0.0f);
        boss.setupBoss(kind, Math.max(1, world.getPlayers().size()));
        world.spawnEntity(boss);
    }

    public static void spawnPursuitVehicle(ServerWorld world, int maxVehicles) {
        int existing = world.getEntitiesByClass(WastelandVehicleEntity.class, new Box(TRAIN_ORIGIN).expand(80), Entity::isAlive).size();
        if (existing >= maxVehicles) return;

        WastelandVehicleEntity veh = ModEntities.WASTELAND_VEHICLE.create(world);
        if (veh == null) return;
        double sideX = RNG.nextBoolean() ? 9.5 : -9.5;
        double spawnZ = TRAIN_ORIGIN.getZ() - 40 + RNG.nextInt(74);
        veh.refreshPositionAndAngles(TRAIN_ORIGIN.getX() + sideX, TRAIN_ORIGIN.getY(), spawnZ, 0, 0);

        WastelandVehicleEntity.VehicleType[] pool = switch (currentChapter.index) {
            case 1 -> new WastelandVehicleEntity.VehicleType[]{WastelandVehicleEntity.VehicleType.DIRT_BIKE, WastelandVehicleEntity.VehicleType.RUSTY_BUGGY};
            case 2, 3 -> new WastelandVehicleEntity.VehicleType[]{WastelandVehicleEntity.VehicleType.DIRT_BIKE, WastelandVehicleEntity.VehicleType.SIDECAR_CHOPPER, WastelandVehicleEntity.VehicleType.HEAVY_TRIKE};
            default -> WastelandVehicleEntity.VehicleType.values();
        };
        veh.configure(pool[RNG.nextInt(pool.length)]);
        world.spawnEntity(veh);
    }

    public static void buildMassiveSixCarTrain(ServerWorld world, BlockPos o) {
        for (int z = -60; z <= 62; z++) {
            for (int x = -12; x <= 12; x++) {
                world.setBlockState(o.add(x, -1, z), (Math.abs(x) <= 4) ? Blocks.GRAVEL.getDefaultState() : currentBiome.groundPrimary);
                for (int y = 0; y <= 9; y++) world.setBlockState(o.add(x, y, z), Blocks.AIR.getDefaultState());
            }
            if (z % 2 == 0) {
                for (int tx = -3; tx <= 3; tx++) world.setBlockState(o.add(tx, 0, z), Blocks.DARK_OAK_SLAB.getDefaultState());
            }
            world.setBlockState(o.add(-3, 0, z), Blocks.IRON_BARS.getDefaultState());
            world.setBlockState(o.add(3, 0, z), Blocks.IRON_BARS.getDefaultState());
        }

        for (int z = -52; z <= 52; z += 6) {
            world.setBlockState(o.add(-3, 0, z), Blocks.BLACKSTONE.getDefaultState());
            world.setBlockState(o.add(3, 0, z), Blocks.BLACKSTONE.getDefaultState());
        }

        for (int z = -54; z <= -36; z++) {
            for (int x = -4; x <= 4; x++) {
                world.setBlockState(o.add(x, 1, z), (Math.abs(x) == 4) ? Blocks.DEEPSLATE_BRICKS.getDefaultState() : Blocks.DARK_OAK_PLANKS.getDefaultState());
                if (Math.abs(x) == 4 && z % 2 == 0) world.setBlockState(o.add(x, 2, z), Blocks.IRON_BARS.getDefaultState());
            }
        }
        world.setBlockState(o.add(-3, 2, -48), ModBlocks.SUPPLY_CRATE.getDefaultState());
        world.setBlockState(o.add(3, 2, -42), ModBlocks.SUPPLY_CRATE.getDefaultState());
        world.setBlockState(o.add(-2, 2, -39), ModBlocks.BURNING_BARREL.getDefaultState());

        for (int cz : new int[]{-35, -15, 5, 25, 41}) {
            for (int x = -2; x <= 2; x++) world.setBlockState(o.add(x, 1, cz), Blocks.IRON_BLOCK.getDefaultState());
            world.setBlockState(o.add(-2, 2, cz), Blocks.IRON_BARS.getDefaultState());
            world.setBlockState(o.add(2, 2, cz), Blocks.IRON_BARS.getDefaultState());
        }

        int[][] cars = {{-34, -16}, {-14, 4}, {6, 24}, {26, 40}};
        for (int idx = 0; idx < cars.length; idx++) {
            int zStart = cars[idx][0], zEnd = cars[idx][1];
            for (int z = zStart; z <= zEnd; z++) {
                for (int x = -4; x <= 4; x++) {
                    world.setBlockState(o.add(x, 1, z), (idx == 1) ? Blocks.SPRUCE_PLANKS.getDefaultState() : Blocks.POLISHED_DEEPSLATE.getDefaultState());
                    world.setBlockState(o.add(x, 6, z), (Math.abs(x) == 4) ? Blocks.POLISHED_BLACKSTONE_SLAB.getDefaultState() : Blocks.DEEPSLATE_TILES.getDefaultState());
                    boolean isEndWall = (z == zStart || z == zEnd);
                    boolean isDoorway = Math.abs(x) <= 1;
                    if (Math.abs(x) == 4) {
                        world.setBlockState(o.add(x, 2, z), Blocks.DEEPSLATE_BRICKS.getDefaultState());
                        boolean isWin = (z > zStart + 1 && z < zEnd - 1 && (z - zStart) % 3 != 0);
                        world.setBlockState(o.add(x, 3, z), isWin ? Blocks.GRAY_STAINED_GLASS_PANE.getDefaultState() : Blocks.IRON_BLOCK.getDefaultState());
                        world.setBlockState(o.add(x, 4, z), isWin ? Blocks.GRAY_STAINED_GLASS_PANE.getDefaultState() : Blocks.IRON_BLOCK.getDefaultState());
                        world.setBlockState(o.add(x, 5, z), Blocks.DEEPSLATE_BRICKS.getDefaultState());
                    } else if (isEndWall) {
                        if (!isDoorway) {
                            for (int y = 2; y <= 5; y++) world.setBlockState(o.add(x, y, z), Blocks.DEEPSLATE_BRICKS.getDefaultState());
                        } else {
                            world.setBlockState(o.add(x, 5, z), Blocks.IRON_BLOCK.getDefaultState());
                        }
                    }
                }
                if ((z - zStart) % 5 == 2) world.setBlockState(o.add(0, 5, z), Blocks.SOUL_LANTERN.getDefaultState());
            }
            for (int y = 2; y <= 6; y++) world.setBlockState(o.add(3, y, zStart + 1), Blocks.LADDER.getDefaultState());
        }

        world.setBlockState(o.add(-3, 2, -28), Blocks.RED_WOOL.getDefaultState());
        world.setBlockState(o.add(-3, 2, -27), Blocks.RED_WOOL.getDefaultState());
        world.setBlockState(o.add(3, 2, -22), ModBlocks.SUPPLY_CRATE.getDefaultState());
        world.setBlockState(o.add(-3, 2, -6), ModBlocks.TRAIN_RADIO.getDefaultState());
        world.setBlockState(o.add(3, 3, -4), ModBlocks.TRAIN_MIRROR.getDefaultState());
        world.setBlockState(o.add(-3, 2, 0), ModBlocks.SUPPLY_CRATE.getDefaultState());
        world.setBlockState(o.add(3, 2, -10), Blocks.DARK_OAK_FENCE.getDefaultState());
        world.setBlockState(o.add(3, 3, -10), Blocks.DARK_OAK_PRESSURE_PLATE.getDefaultState());

        for (int z = 9; z <= 21; z += 4) {
            world.setBlockState(o.add(-3, 2, z), Blocks.DARK_OAK_STAIRS.getDefaultState());
            world.setBlockState(o.add(3, 2, z), Blocks.DARK_OAK_STAIRS.getDefaultState());
        }

        world.setBlockState(o.add(-3, 2, 32), Blocks.ANVIL.getDefaultState());
        world.setBlockState(o.add(3, 2, 34), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(o.add(-3, 2, 37), ModBlocks.SUPPLY_CRATE.getDefaultState());

        for (int z = 42; z <= 56; z++) {
            for (int x = -4; x <= 4; x++) {
                world.setBlockState(o.add(x, 1, z), Blocks.NETHERITE_BLOCK.getDefaultState());
                world.setBlockState(o.add(x, 6, z), Blocks.POLISHED_BLACKSTONE.getDefaultState());
                if (Math.abs(x) == 4 || z == 56) {
                    world.setBlockState(o.add(x, 2, z), Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
                    boolean windshield = (z == 56 && Math.abs(x) <= 2);
                    world.setBlockState(o.add(x, 3, z), windshield ? Blocks.GLASS.getDefaultState() : Blocks.BLACKSTONE.getDefaultState());
                    world.setBlockState(o.add(x, 4, z), windshield ? Blocks.GLASS.getDefaultState() : Blocks.BLACKSTONE.getDefaultState());
                    world.setBlockState(o.add(x, 5, z), Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
                }
            }
        }
        for (int x = -3; x <= 3; x++) {
            world.setBlockState(o.add(x, 1, 57), Blocks.IRON_BLOCK.getDefaultState());
            if (Math.abs(x) <= 2) world.setBlockState(o.add(x, 1, 58), Blocks.IRON_BLOCK.getDefaultState());
            if (Math.abs(x) <= 1) world.setBlockState(o.add(x, 2, 57), Blocks.NETHERITE_BLOCK.getDefaultState());
        }
        world.setBlockState(o.add(-3, 3, 57), Blocks.GLOWSTONE.getDefaultState());
        world.setBlockState(o.add(3, 3, 57), Blocks.GLOWSTONE.getDefaultState());
        world.setBlockState(o.add(0, 7, 50), Blocks.BLAST_FURNACE.getDefaultState());
        world.setBlockState(o.add(0, 8, 50), Blocks.IRON_BLOCK.getDefaultState());
        world.setBlockState(o.add(0, 2, 54), ModBlocks.TRAIN_THROTTLE.getDefaultState());

        // Spawn Old Man Machinist NPC inside the Locomotive Cab!
        StoryNpcEntity driver = ModEntities.STORY_NPC.create(world);
        if (driver != null) {
            driver.refreshPositionAndAngles(o.getX() + 2.5, o.getY() + 2.0, o.getZ() + 52.5, 180.0f, 0.0f);
            driver.configure(StoryNpcEntity.NpcRole.OLD_MAN);
            world.spawnEntity(driver);
        }
    }

    private static void repairTrainWindows(ServerWorld world, BlockPos o) {
        int[][] cars = {{-34, -16}, {-14, 4}, {6, 24}, {26, 40}};
        for (int[] c : cars) {
            for (int z = c[0] + 2; z < c[1] - 1; z++) {
                if ((z - c[0]) % 3 != 0) {
                    world.setBlockState(o.add(-4, 3, z), Blocks.GRAY_STAINED_GLASS_PANE.getDefaultState());
                    world.setBlockState(o.add(-4, 4, z), Blocks.GRAY_STAINED_GLASS_PANE.getDefaultState());
                    world.setBlockState(o.add(4, 3, z), Blocks.GRAY_STAINED_GLASS_PANE.getDefaultState());
                    world.setBlockState(o.add(4, 4, z), Blocks.GRAY_STAINED_GLASS_PANE.getDefaultState());
                }
            }
        }
    }

    private static void buildStationPlatform(ServerWorld world, BlockPos o) {
        for (int x = 6; x <= 15; x++) {
            for (int z = -18; z <= 18; z++) {
                world.setBlockState(o.add(x, 1, z), Blocks.STONE_BRICKS.getDefaultState());
                if (x == 15 && z % 5 == 0) {
                    for (int h = 2; h <= 6; h++) world.setBlockState(o.add(x, h, z), Blocks.DARK_OAK_FENCE.getDefaultState());
                }
                if (x >= 9) world.setBlockState(o.add(x, 6, z), Blocks.SMOOTH_STONE_SLAB.getDefaultState());
            }
        }
        world.setBlockState(o.add(10, 2, 0), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(o.add(11, 2, 6), ModBlocks.SUPPLY_CRATE.getDefaultState());
        world.setBlockState(o.add(11, 2, -6), ModBlocks.SUPPLY_CRATE.getDefaultState());

        StoryNpcEntity trader = ModEntities.STORY_NPC.create(world);
        if (trader != null) {
            trader.refreshPositionAndAngles(o.getX() + 11.5, o.getY() + 2.0, o.getZ() + 0.5, 90.0f, 0.0f);
            trader.configure(StoryNpcEntity.NpcRole.TRADER);
            world.spawnEntity(trader);
        }
    }

    private static void clearStationPlatform(ServerWorld world, BlockPos o) {
        for (int x = 6; x <= 28; x++) {
            for (int y = 0; y <= 7; y++) {
                for (int z = -24; z <= 24; z++) world.setBlockState(o.add(x, y, z), Blocks.AIR.getDefaultState());
            }
        }
    }

    private static void buildFinalStationArena(ServerWorld world, BlockPos o) {
        for (int x = 6; x <= 28; x++) {
            for (int z = -22; z <= 22; z++) {
                world.setBlockState(o.add(x, 1, z), Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
                if (x == 28 || z == -22 || z == 22) {
                    for (int h = 2; h <= 7; h++) world.setBlockState(o.add(x, h, z), Blocks.CRACKED_STONE_BRICKS.getDefaultState());
                }
            }
        }
        world.setBlockState(o.add(12, 2, -12), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(o.add(12, 2, 12), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(o.add(22, 2, -12), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(o.add(22, 2, 12), ModBlocks.BURNING_BARREL.getDefaultState());
        world.setBlockState(o.add(16, 2, -7), ModBlocks.SUPPLY_CRATE.getDefaultState());
        world.setBlockState(o.add(16, 2, 7), ModBlocks.SUPPLY_CRATE.getDefaultState());
    }
}
