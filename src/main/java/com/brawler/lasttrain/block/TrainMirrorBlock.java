package com.brawler.lasttrain.block;

import com.brawler.lasttrain.combat.PlayerCombatState;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class TrainMirrorBlock extends Block {
    public TrainMirrorBlock(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (!world.isClient && hand == Hand.MAIN_HAND && player instanceof ServerPlayerEntity sp) {
            PlayerCombatState st = PlayerCombatState.get(sp);
            int bloodPct = Math.round(st.knuckleBlood * 100.0f);
            sp.sendMessage(Text.literal("§8[ЗЕРКАЛО В ТАМБУРЕ] §fМаска: §e" + st.activeMask.ruName
                    + " §7| §fОбмотка: §6" + st.fistWrap.ruName
                    + " §7| §fКровь на руках: §c" + bloodPct + "%"
                    + " §7| §fСломано костей врагам: §4" + st.totalBonesBroken), false);
        }
        return ActionResult.SUCCESS;
    }
}
