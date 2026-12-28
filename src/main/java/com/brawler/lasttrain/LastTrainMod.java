package com.brawler.lasttrain;

import com.brawler.lasttrain.combat.*;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.*;
import com.brawler.lasttrain.world.ModCommands;
import com.brawler.lasttrain.world.TrainWorldManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.bernie.geckolib.GeckoLib;

public class LastTrainMod implements ModInitializer {
    public static final String MOD_ID = "lasttrain";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        GeckoLib.initialize();
        ModBlocks.init();
        ModItems.init();
        ModEntities.init();
        ModPackets.registerServerReceivers();
        ModCommands.init();

        // Main server tick: campaign, living world, grapples, finishers, vehicle hijacks
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            TrainWorldManager.tickServer(server);
            GrappleHandler.tickServer(server);
            FinisherSystem.tickServer(server);
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                VehicleHijackHandler.tickPlayer(player);
            }
        });

        // Mask cracking & damage reduction when player gets hit
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamageTaken, damageTaken, blocked) -> {
            if (entity instanceof ServerPlayerEntity sp && damageTaken > 1.5f) {
                PlayerCombatState st = PlayerCombatState.get(sp);
                if (st.activeMask != MaskType.NONE) {
                    MaskType before = st.activeMask;
                    st.damageMask(1);
                    if (st.activeMask == MaskType.NONE) {
                        sp.playSound(SoundEvents.BLOCK_GLASS_BREAK, 1.2f, 0.8f);
                        sp.sendMessage(Text.literal("§4[МАСКА РАЗБИТА!] §c" + before.ruName + " слетела от удара!"), true);
                    }
                    ModPackets.syncPlayerState(sp, false);
                }
                ModPackets.sendCameraImpulse(sp, 0.9f, 4.5f, (sp.getRandom().nextBoolean() ? 5.0f : -5.0f), 1, 0.45f);
            }
        });

        LOGGER.info("LastTrainBrawler initialized! Use /lasttrain start to board the Last Train.");
    }
}
