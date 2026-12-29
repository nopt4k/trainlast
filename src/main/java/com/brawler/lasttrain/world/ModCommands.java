package com.brawler.lasttrain.world;

import com.brawler.lasttrain.combat.CombatSystem;
import com.brawler.lasttrain.entity.WastelandVehicleEntity;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModEntities;
import com.brawler.lasttrain.registry.ModItems;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

public class ModCommands {
    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("lasttrain")
                    .then(CommandManager.literal("start").executes(ctx -> {
                        TrainWorldManager.startCampaign(ctx.getSource().getServer());
                        return 1;
                    }))
                    .then(CommandManager.literal("stop").executes(ctx -> {
                        TrainWorldManager.stopCampaign();
                        ctx.getSource().sendFeedback(() -> Text.literal("§7Кампания остановлена."), false);
                        return 1;
                    }))
                    .then(CommandManager.literal("biome")
                            .then(CommandManager.argument("name", StringArgumentType.word()).executes(ctx -> {
                                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                WastelandBiome b = WastelandBiome.byId(StringArgumentType.getString(ctx, "name"));
                                TrainWorldManager.setBiome((ServerWorld) p.getWorld(), b, true);
                                return 1;
                            })))
                    .then(CommandManager.literal("pvp").executes(ctx -> {
                        CombatSystem.friendlyFire = !CombatSystem.friendlyFire;
                        ctx.getSource().sendFeedback(() -> Text.literal(CombatSystem.friendlyFire
                                ? "§cФрендли-фаер (PvP) ВКЛЮЧЁН."
                                : "§aФрендли-фаер (PvP) ВЫКЛЮЧЕН."), false);
                        return 1;
                    }))
                    .then(CommandManager.literal("reststop").executes(ctx -> {
                        TrainWorldManager.forceRestStop(ctx.getSource().getServer());
                        return 1;
                    }))
                    .then(CommandManager.literal("chapter")
                            .then(CommandManager.argument("num", IntegerArgumentType.integer(1, 8)).executes(ctx -> {
                                TrainWorldManager.jumpToChapter(ctx.getSource().getServer(), IntegerArgumentType.getInteger(ctx, "num"));
                                return 1;
                            })))
                    .then(CommandManager.literal("boss").executes(ctx -> {
                        TrainWorldManager.jumpToChapter(ctx.getSource().getServer(), 8);
                        return 1;
                    }))
                    .then(CommandManager.literal("event")
                            .then(CommandManager.argument("type", StringArgumentType.word()).executes(ctx -> {
                                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                String t = StringArgumentType.getString(ctx, "type").toLowerCase();
                                TrainWorldManager.RandomEvent ev = switch (t) {
                                    case "fire" -> TrainWorldManager.RandomEvent.CABIN_FIRE;
                                    case "tunnel" -> TrainWorldManager.RandomEvent.DARK_TUNNEL;
                                    default -> TrainWorldManager.RandomEvent.UNCOUPLING;
                                };
                                TrainWorldManager.triggerEvent(ev, (ServerWorld) p.getWorld());
                                return 1;
                            })))
                    .then(CommandManager.literal("dialogue")
                            .then(CommandManager.argument("id", StringArgumentType.word()).executes(ctx -> {
                                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                ModPackets.sendDialogue(p, StringArgumentType.getString(ctx, "id"));
                                return 1;
                            })))
                    .then(CommandManager.literal("spawn_vehicle")
                            .then(CommandManager.argument("type", StringArgumentType.word()).executes(ctx -> {
                                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                ServerWorld sw = (ServerWorld) p.getWorld();
                                WastelandVehicleEntity veh = ModEntities.WASTELAND_VEHICLE.create(sw);
                                if (veh != null) {
                                    veh.refreshPositionAndAngles(TrainWorldManager.TRAIN_ORIGIN.getX() + 9.5,
                                            TrainWorldManager.TRAIN_ORIGIN.getY(), p.getZ(), 0, 0);
                                    veh.configure(WastelandVehicleEntity.VehicleType.byId(StringArgumentType.getString(ctx, "type")));
                                    sw.spawnEntity(veh);
                                }
                                return 1;
                            })))
                    .then(CommandManager.literal("kit").executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.SPIKED_KNUCKLES));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.SPIKED_BAT));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.JAGGED_MACHETE));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_ROOSTER));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_WOLF));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_WELDER));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_RESPIRATOR));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_PIG));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_SKELETON));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_RAVEN));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.CHAIN_WRAPS));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.CANNED_STEW, 4));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.ENERGY_DRINK, 3));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MED_BANDAGE, 4));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.RAIDER_TOKEN, 5));
                        p.sendMessage(Text.literal("§eВыдан полный набор: Кастет, Бита с гвоздями, Нож/Мачете, все 7 3D-масок, цепи и еда!"), false);
                        return 1;
                    }))
            );
        });
    }
}
