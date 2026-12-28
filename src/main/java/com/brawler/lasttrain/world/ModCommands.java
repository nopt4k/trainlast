package com.brawler.lasttrain.world;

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
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        TrainWorldManager.startCampaign((ServerWorld) p.getWorld(), p);
                        return 1;
                    }))
                    .then(CommandManager.literal("stop").executes(ctx -> {
                        TrainWorldManager.stopCampaign();
                        ctx.getSource().sendFeedback(() -> Text.literal("§7Кампания остановлена."), false);
                        return 1;
                    }))
                    .then(CommandManager.literal("reststop").executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        TrainWorldManager.forceRestStop((ServerWorld) p.getWorld(), p);
                        return 1;
                    }))
                    .then(CommandManager.literal("chapter")
                            .then(CommandManager.argument("num", IntegerArgumentType.integer(1, 8)).executes(ctx -> {
                                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                int num = IntegerArgumentType.getInteger(ctx, "num");
                                TrainWorldManager.jumpToChapter((ServerWorld) p.getWorld(), p, num);
                                return 1;
                            })))
                    .then(CommandManager.literal("boss").executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        TrainWorldManager.jumpToChapter((ServerWorld) p.getWorld(), p, 8);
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
                                    veh.refreshPositionAndAngles(p.getX() + 6.0, p.getY(), p.getZ(), 0, 0);
                                    veh.configure(WastelandVehicleEntity.VehicleType.byId(StringArgumentType.getString(ctx, "type")));
                                    sw.spawnEntity(veh);
                                }
                                return 1;
                            })))
                    .then(CommandManager.literal("kit").executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_ROOSTER));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_WOLF));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_WELDER));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_RESPIRATOR));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MASK_PIG));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.CHAIN_WRAPS));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.CANNED_STEW, 4));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.ENERGY_DRINK, 3));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.MED_BANDAGE, 4));
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.RAIDER_TOKEN, 5));
                        p.sendMessage(Text.literal("§eВыдан набор выжившего (маски, обмотка, еда, бинты)!"), false);
                        return 1;
                    }))
            );
        });
    }
}
