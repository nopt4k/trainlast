package com.brawler.lasttrain.item;

import com.brawler.lasttrain.combat.FistWrapType;
import com.brawler.lasttrain.combat.PlayerCombatState;
import com.brawler.lasttrain.network.ModPackets;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public class FistWrapItem extends Item {
    public final FistWrapType wrapType;

    public FistWrapItem(FistWrapType wrapType, Settings settings) {
        super(settings);
        this.wrapType = wrapType;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient && user instanceof ServerPlayerEntity sp) {
            PlayerCombatState state = PlayerCombatState.get(sp);
            state.fistWrap = wrapType;
            state.knuckleBlood = Math.max(0, state.knuckleBlood - 0.5f);
            sp.playSound(SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 1.0f, 1.1f);
            sp.sendMessage(Text.literal("§6[ОБМОТКА КУЛАКОВ] §fНамотано: §e" + wrapType.ruName), true);
            ModPackets.syncPlayerState(sp, false);
        }
        return TypedActionResult.success(stack, world.isClient);
    }
}
