package com.brawler.lasttrain;

import com.brawler.lasttrain.combat.*;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.*;
import com.brawler.lasttrain.world.ModCommands;
import com.brawler.lasttrain.world.TrainWorldManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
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

        // Auto-spawn EVERY joining player directly ON THE TRAIN in the Wasteland Dimension!
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            server.execute(() -> TrainWorldManager.ensurePlayerOnTrain(server, player, true));
        });

        // Keep respawning players ON THE TRAIN!
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (newPlayer.getServer() != null) {
                TrainWorldManager.ensurePlayerOnTrain(newPlayer.getServer(), newPlayer, false);
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            TrainWorldManager.tickServer(server);
            GrappleHandler.tickServer(server);
            FinisherSystem.tickServer(server);
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                VehicleHijackHandler.tickPlayer(player);
            }
        });

        // 1.20.1-compatible ALLOW_DAMAGE for mask cracking & camera punch feedback
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity sp && amount > 1.5f) {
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
                ModPackets.sendCameraImpulse(sp, 0.8f, 3.8f, (sp.getRandom().nextBoolean() ? 4.2f : -4.2f), 1, 0.40f);
            }
            return true;
        });

        LOGGER.info("LastTrainBrawler v2 initialized!");
    }
}
