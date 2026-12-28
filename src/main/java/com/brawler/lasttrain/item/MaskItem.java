package com.brawler.lasttrain.item;

import com.brawler.lasttrain.combat.MaskType;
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

public class MaskItem extends Item {
    public final MaskType maskType;

    public MaskItem(MaskType maskType, Settings settings) {
        super(settings);
        this.maskType = maskType;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient && user instanceof ServerPlayerEntity sp) {
            PlayerCombatState state = PlayerCombatState.get(sp);
            if (state.activeMask == maskType) {
                state.activeMask = MaskType.NONE;
                state.maskDamageStage = 0;
                sp.sendMessage(Text.literal("§7Снял маску: §f" + maskType.ruName), true);
            } else {
                state.activeMask = maskType;
                state.maskDurability = maskType.maxDurability;
                state.maskDamageStage = 0;
                sp.sendMessage(Text.literal("§c[3D МАСКА] §fОсматриваешь и надеваешь: §e" + maskType.ruName), true);
            }
            sp.playSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 1.0f, 0.72f);
            ModPackets.syncPlayerState(sp, true);
        }
        return TypedActionResult.success(stack, world.isClient);
    }
}
