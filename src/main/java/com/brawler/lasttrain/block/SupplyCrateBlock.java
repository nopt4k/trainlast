package com.brawler.lasttrain.block;

import com.brawler.lasttrain.registry.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class SupplyCrateBlock extends Block {
    public SupplyCrateBlock(Settings settings) { super(settings); }

    @Override
    public void onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        super.onBreak(world, pos, state, player);
        if (!world.isClient) spawnCrateLoot(world, pos);
    }

    public static void spawnCrateLoot(World world, BlockPos pos) {
        world.playSound(null, pos, SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, SoundCategory.BLOCKS, 0.9f, 1.1f);
        int roll = world.random.nextInt(6);
        ItemStack loot = switch (roll) {
            case 0 -> new ItemStack(ModItems.CANNED_STEW, 2);
            case 1 -> new ItemStack(ModItems.MED_BANDAGE, 1);
            case 2 -> new ItemStack(ModItems.ENERGY_DRINK, 1);
            case 3 -> new ItemStack(ModItems.SPIKED_KNUCKLES, 1);
            case 4 -> new ItemStack(ModItems.SPIKED_BAT, 1);
            default -> new ItemStack(ModItems.JAGGED_MACHETE, 1);
        };
        world.spawnEntity(new ItemEntity(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, loot));
    }
}
