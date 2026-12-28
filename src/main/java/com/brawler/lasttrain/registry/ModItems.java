package com.brawler.lasttrain.registry;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.combat.FistWrapType;
import com.brawler.lasttrain.combat.MaskType;
import com.brawler.lasttrain.item.*;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.FoodComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class ModItems {
    // 7 Collectible Masks (Real 3D Inspect & Equip)
    public static final Item MASK_ROOSTER = reg("mask_rooster", new MaskItem(MaskType.ROOSTER, new FabricItemSettings().maxCount(1)));
    public static final Item MASK_WOLF = reg("mask_wolf", new MaskItem(MaskType.WOLF, new FabricItemSettings().maxCount(1)));
    public static final Item MASK_WELDER = reg("mask_welder", new MaskItem(MaskType.WELDER, new FabricItemSettings().maxCount(1)));
    public static final Item MASK_RESPIRATOR = reg("mask_respirator", new MaskItem(MaskType.RESPIRATOR, new FabricItemSettings().maxCount(1)));
    public static final Item MASK_PIG = reg("mask_pig", new MaskItem(MaskType.PIG, new FabricItemSettings().maxCount(1)));
    public static final Item MASK_SKELETON = reg("mask_skeleton", new MaskItem(MaskType.SKELETON, new FabricItemSettings().maxCount(1)));
    public static final Item MASK_RAVEN = reg("mask_raven", new MaskItem(MaskType.RAVEN, new FabricItemSettings().maxCount(1)));

    // 4 Fist Wrap Upgrades
    public static final Item DIRTY_BANDAGES = reg("dirty_bandages", new FistWrapItem(FistWrapType.DIRTY_BANDAGES, new FabricItemSettings().maxCount(1)));
    public static final Item LEATHER_PADS = reg("leather_pads", new FistWrapItem(FistWrapType.LEATHER_PADS, new FabricItemSettings().maxCount(1)));
    public static final Item CHAIN_WRAPS = reg("chain_wraps", new FistWrapItem(FistWrapType.CHAIN_WRAPS, new FabricItemSettings().maxCount(1)));
    public static final Item TACTICAL_WRAPS = reg("tactical_wraps", new FistWrapItem(FistWrapType.TACTICAL_WRAPS, new FabricItemSettings().maxCount(1)));

    // Rest Stop Food & Meds (3D Item Models)
    public static final Item CANNED_STEW = reg("canned_stew", new Item(new FabricItemSettings().food(
            new FoodComponent.Builder().hunger(8).saturationModifier(0.9f).alwaysEdible().build())));
    public static final Item CHARRED_SKEWER = reg("charred_skewer", new Item(new FabricItemSettings().food(
            new FoodComponent.Builder().hunger(6).saturationModifier(0.7f).alwaysEdible().build())));
    public static final Item RUSTY_CANTEEN = reg("rusty_canteen", new Item(new FabricItemSettings().food(
            new FoodComponent.Builder().hunger(4).saturationModifier(0.5f).alwaysEdible().build())));
    public static final Item ENERGY_DRINK = reg("energy_drink", new EnergyDrinkItem(new FabricItemSettings().maxCount(16)));
    public static final Item MED_BANDAGE = reg("med_bandage", new MedBandageItem(new FabricItemSettings().maxCount(16)));
    public static final Item RAIDER_TOKEN = reg("raider_token", new Item(new FabricItemSettings()));

    // Enemy 3D Weapons (Raiders hold & drop them; Player remains Fists-Only!)
    public static final Item JAGGED_MACHETE = reg("jagged_machete", new Item(new FabricItemSettings().maxCount(1)));
    public static final Item SPIKED_BAT = reg("spiked_bat", new Item(new FabricItemSettings().maxCount(1)));
    public static final Item SPIKED_KNUCKLES = reg("spiked_knuckles", new Item(new FabricItemSettings().maxCount(1)));
    public static final Item SAWED_OFF_SHOTGUN = reg("sawed_off_shotgun", new Item(new FabricItemSettings().maxCount(1)));
    public static final Item NAGANT_REVOLVER = reg("nagant_revolver", new Item(new FabricItemSettings().maxCount(1)));
    public static final Item SCRAP_MAUL = reg("scrap_maul", new Item(new FabricItemSettings().maxCount(1)));
    public static final Item RIOT_BATON = reg("riot_baton", new Item(new FabricItemSettings().maxCount(1)));

    public static final ItemGroup LAST_TRAIN_GROUP = Registry.register(
            Registries.ITEM_GROUP,
            new Identifier(LastTrainMod.MOD_ID, "main_group"),
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(MASK_ROOSTER))
                    .displayName(Text.translatable("itemGroup.lasttrain.main"))
                    .entries((ctx, entries) -> {
                        entries.add(MASK_ROOSTER);
                        entries.add(MASK_WOLF);
                        entries.add(MASK_WELDER);
                        entries.add(MASK_RESPIRATOR);
                        entries.add(MASK_PIG);
                        entries.add(MASK_SKELETON);
                        entries.add(MASK_RAVEN);
                        entries.add(DIRTY_BANDAGES);
                        entries.add(LEATHER_PADS);
                        entries.add(CHAIN_WRAPS);
                        entries.add(TACTICAL_WRAPS);
                        entries.add(CANNED_STEW);
                        entries.add(CHARRED_SKEWER);
                        entries.add(RUSTY_CANTEEN);
                        entries.add(ENERGY_DRINK);
                        entries.add(MED_BANDAGE);
                        entries.add(RAIDER_TOKEN);
                        entries.add(JAGGED_MACHETE);
                        entries.add(SPIKED_BAT);
                        entries.add(SPIKED_KNUCKLES);
                        entries.add(SAWED_OFF_SHOTGUN);
                        entries.add(NAGANT_REVOLVER);
                        entries.add(SCRAP_MAUL);
                        entries.add(RIOT_BATON);
                        entries.add(ModBlocks.TRAIN_RADIO);
                        entries.add(ModBlocks.TRAIN_MIRROR);
                        entries.add(ModBlocks.TRAIN_THROTTLE);
                        entries.add(ModBlocks.SUPPLY_CRATE);
                        entries.add(ModBlocks.BURNING_BARREL);
                    })
                    .build()
    );

    private static Item reg(String name, Item item) {
        return Registry.register(Registries.ITEM, new Identifier(LastTrainMod.MOD_ID, name), item);
    }

    public static void init() {}
}
