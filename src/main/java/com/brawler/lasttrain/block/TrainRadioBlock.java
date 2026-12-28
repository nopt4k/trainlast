package com.brawler.lasttrain.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class TrainRadioBlock extends Block {
    private static int channel = 0;
    private static final String[] CHANNELS = {
            "Дарк-синтвейв «Мёртвый эфир»",
            "Эмбиент пустоши и ветер",
            "Треск помех и обрывки рации",
            "Радио выключено"
    };

    public TrainRadioBlock(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (!world.isClient && hand == Hand.MAIN_HAND) {
            channel = (channel + 1) % CHANNELS.length;
            world.playSound(null, pos, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 1.0f, 1.3f);
            if (channel == 0) {
                world.playSound(null, pos, SoundEvents.MUSIC_DISC_PIGSTEP, SoundCategory.RECORDS, 0.7f, 0.85f);
            } else if (channel == 1) {
                world.playSound(null, pos, SoundEvents.AMBIENT_BASALT_DELTAS_MOOD.value(), SoundCategory.AMBIENT, 0.9f, 0.9f);
            }
            player.sendMessage(Text.literal("§d[РАДИО ВАГОНА] §f" + CHANNELS[channel]), true);
        }
        return ActionResult.SUCCESS;
    }
}
