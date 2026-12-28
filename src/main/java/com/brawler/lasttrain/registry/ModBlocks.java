package com.brawler.lasttrain.registry;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.block.*;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.object.builder.v1.block.FabricBlockSettings;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModBlocks {
    public static final Block TRAIN_RADIO = register("train_radio",
            new TrainRadioBlock(FabricBlockSettings.copyOf(Blocks.IRON_BLOCK).strength(2.0f)));
    public static final Block TRAIN_MIRROR = register("train_mirror",
            new TrainMirrorBlock(FabricBlockSettings.copyOf(Blocks.GLASS).strength(1.0f).nonOpaque()));
    public static final Block TRAIN_THROTTLE = register("train_throttle",
            new TrainThrottleBlock(FabricBlockSettings.copyOf(Blocks.IRON_BLOCK).strength(3.0f)));
    public static final Block SUPPLY_CRATE = register("supply_crate",
            new SupplyCrateBlock(FabricBlockSettings.copyOf(Blocks.OAK_PLANKS).strength(1.0f)));
    public static final Block BURNING_BARREL = register("burning_barrel",
            new BurningBarrelBlock(FabricBlockSettings.copyOf(Blocks.IRON_BLOCK).luminance(14).strength(2.5f)));
    public static final Block BLOOD_STAIN = register("blood_stain",
            new BloodStainBlock(FabricBlockSettings.copyOf(Blocks.RED_CARPET).noCollision().nonOpaque().strength(0.1f)));

    private static Block register(String name, Block block) {
        Identifier id = new Identifier(LastTrainMod.MOD_ID, name);
        Registry.register(Registries.ITEM, id, new BlockItem(block, new FabricItemSettings()));
        return Registry.register(Registries.BLOCK, id, block);
    }

    public static void init() {}
}
