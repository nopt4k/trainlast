package com.brawler.lasttrain.network;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.combat.*;
import com.brawler.lasttrain.item.MaskItem;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class ModPackets {
    // C2S
    public static final Identifier C2S_PUNCH = new Identifier(LastTrainMod.MOD_ID, "c2s_punch");
    public static final Identifier C2S_GRAPPLE = new Identifier(LastTrainMod.MOD_ID, "c2s_grapple");
    public static final Identifier C2S_FINISHER = new Identifier(LastTrainMod.MOD_ID, "c2s_finisher");
    public static final Identifier C2S_MASK_TOGGLE = new Identifier(LastTrainMod.MOD_ID, "c2s_mask_toggle");
    public static final Identifier C2S_HIJACK_LEAP = new Identifier(LastTrainMod.MOD_ID, "c2s_hijack_leap");
    public static final Identifier C2S_HIJACK_INPUT = new Identifier(LastTrainMod.MOD_ID, "c2s_hijack_input");

    // S2C
    public static final Identifier S2C_PLAYER_STATE = new Identifier(LastTrainMod.MOD_ID, "s2c_player_state");
    public static final Identifier S2C_CAMERA_IMPULSE = new Identifier(LastTrainMod.MOD_ID, "s2c_camera_impulse");
    public static final Identifier S2C_DIALOGUE = new Identifier(LastTrainMod.MOD_ID, "s2c_dialogue");
    public static final Identifier S2C_CAMPAIGN_HUD = new Identifier(LastTrainMod.MOD_ID, "s2c_campaign_hud");
    public static final Identifier S2C_HIJACK_QTE = new Identifier(LastTrainMod.MOD_ID, "s2c_hijack_qte");
    public static final Identifier S2C_GRAPPLE_HUD = new Identifier(LastTrainMod.MOD_ID, "s2c_grapple_hud");
    public static final Identifier S2C_FINISHER_ANIM = new Identifier(LastTrainMod.MOD_ID, "s2c_finisher_anim");

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(C2S_PUNCH, (server, player, handler, buf, sender) -> {
            int comboIdx = buf.readInt();
            int targetEntityId = buf.readInt();
            server.execute(() -> {
                if (VehicleHijackHandler.isInMiniGame(player)) {
                    VehicleHijackHandler.handleInput(player, 2);
                } else {
                    CombatSystem.handleMeleeAttack(player, comboIdx, targetEntityId);
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(C2S_GRAPPLE, (server, player, handler, buf, sender) -> {
            server.execute(() -> GrappleHandler.onGrapplePress(player));
        });

        ServerPlayNetworking.registerGlobalReceiver(C2S_FINISHER, (server, player, handler, buf, sender) -> {
            server.execute(() -> {
                // If holding an enemy in a Neck Chokehold, pressing [X] SNAPS THEIR NECK!
                if (GrappleHandler.isGrappling(player)) {
                    GrappleHandler.snapNeck(player);
                } else {
                    FinisherSystem.tryExecuteNearby(player);
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(C2S_MASK_TOGGLE, (server, player, handler, buf, sender) -> {
            server.execute(() -> {
                PlayerCombatState st = PlayerCombatState.get(player);
                ItemStack held = player.getMainHandStack();
                if (held.getItem() instanceof MaskItem mi) {
                    if (st.activeMask == mi.maskType) { st.activeMask = MaskType.NONE; st.maskDamageStage = 0; }
                    else { st.activeMask = mi.maskType; st.maskDurability = mi.maskType.maxDurability; st.maskDamageStage = 0; }
                    player.playSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 1.0f, 0.72f);
                    syncPlayerState(player, true);
                    return;
                }
                if (st.activeMask != MaskType.NONE) {
                    st.activeMask = MaskType.NONE;
                    st.maskDamageStage = 0;
                    player.sendMessage(Text.literal("§7Маска снята."), true);
                    syncPlayerState(player, true);
                } else {
                    for (int i = 0; i < player.getInventory().size(); i++) {
                        ItemStack inv = player.getInventory().getStack(i);
                        if (inv.getItem() instanceof MaskItem mi) {
                            st.activeMask = mi.maskType;
                            st.maskDurability = mi.maskType.maxDurability;
                            st.maskDamageStage = 0;
                            player.sendMessage(Text.literal("§c[3D МАСКА] §fНадета: §e" + mi.maskType.ruName), true);
                            player.playSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 1.0f, 0.72f);
                            syncPlayerState(player, true);
                            return;
                        }
                    }
                    player.sendMessage(Text.literal("§7У тебя нет маски в инвентаре (введи /lasttrain kit)."), true);
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(C2S_HIJACK_LEAP, (server, player, handler, buf, sender) -> {
            server.execute(() -> VehicleHijackHandler.tryLeapOrBounce(player));
        });

        ServerPlayNetworking.registerGlobalReceiver(C2S_HIJACK_INPUT, (server, player, handler, buf, sender) -> {
            int action = buf.readInt();
            server.execute(() -> VehicleHijackHandler.handleInput(player, action));
        });
    }

    public static void syncPlayerState(ServerPlayerEntity player, boolean triggerMaskAnim) {
        PlayerCombatState st = PlayerCombatState.get(player);
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(st.activeMask.id);
        buf.writeInt(st.maskDamageStage);
        buf.writeString(st.fistWrap.id);
        buf.writeFloat(st.adrenaline);
        buf.writeFloat(st.knuckleBlood);
        buf.writeBoolean(triggerMaskAnim);
        ServerPlayNetworking.send(player, S2C_PLAYER_STATE, buf);
    }

    public static void sendCameraImpulse(ServerPlayerEntity player, float shake, float pitchKick, float rollKick, int hitStopTicks, float bloodLens) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeFloat(shake);
        buf.writeFloat(pitchKick);
        buf.writeFloat(rollKick);
        buf.writeInt(hitStopTicks);
        buf.writeFloat(bloodLens);
        ServerPlayNetworking.send(player, S2C_CAMERA_IMPULSE, buf);
    }

    public static void sendDialogue(ServerPlayerEntity player, String dialogueId) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(dialogueId);
        ServerPlayNetworking.send(player, S2C_DIALOGUE, buf);
    }

    public static void sendCampaignHud(ServerPlayerEntity player, String chapterTitle, String statusLine,
                                       float trainSpeed, float chapterProgress, String activeEvent,
                                       boolean atStation, int biomeOrdinal, String biomeName) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(chapterTitle);
        buf.writeString(statusLine);
        buf.writeFloat(trainSpeed);
        buf.writeFloat(chapterProgress);
        buf.writeString(activeEvent);
        buf.writeBoolean(atStation);
        buf.writeInt(biomeOrdinal);
        buf.writeString(biomeName);
        ServerPlayNetworking.send(player, S2C_CAMPAIGN_HUD, buf);
    }

    public static void sendHijackQte(ServerPlayerEntity player, boolean active, int phase,
                                     float balancePos, float progress, int smashHits, int smashNeeded, boolean isBike) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBoolean(active);
        buf.writeInt(phase);
        buf.writeFloat(balancePos);
        buf.writeFloat(progress);
        buf.writeInt(smashHits);
        buf.writeInt(smashNeeded);
        buf.writeBoolean(isBike);
        ServerPlayNetworking.send(player, S2C_HIJACK_QTE, buf);
    }

    public static void sendGrappleHud(ServerPlayerEntity player, boolean active, float chokeProgress, String targetName) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBoolean(active);
        buf.writeFloat(chokeProgress);
        buf.writeString(targetName);
        ServerPlayNetworking.send(player, S2C_GRAPPLE_HUD, buf);
    }

    public static void sendFinisherAnim(ServerPlayerEntity player, boolean active, int weaponStyleId, boolean triggerBeat) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBoolean(active);
        buf.writeInt(weaponStyleId);
        buf.writeBoolean(triggerBeat);
        ServerPlayNetworking.send(player, S2C_FINISHER_ANIM, buf);
    }
}
