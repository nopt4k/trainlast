package com.brawler.lasttrain.item;

import com.brawler.lasttrain.combat.PlayerCombatState;
import com.brawler.lasttrain.network.ModPackets;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public class EnergyDrinkItem extends Item {
    public EnergyDrinkItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient && user instanceof ServerPlayerEntity sp) {
            sp.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 400, 1));
            sp.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 400, 0));
            PlayerCombatState state = PlayerCombatState.get(sp);
            state.adrenaline = Math.min(100.0f, state.adrenaline + 35.0f);
            sp.playSound(SoundEvents.ENTITY_GENERIC_DRINK, 1.0f, 1.25f);
            sp.sendMessage(Text.literal("§b[ЭНЕРГЕТИК] §fАдреналин и скорость ударов повышены!"), true);
            ModPackets.syncPlayerState(sp, false);
            if (!sp.getAbilities().creativeMode) stack.decrement(1);
        }
        return TypedActionResult.success(stack, world.isClient);
    }
}
