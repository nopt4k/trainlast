package com.brawler.lasttrain;

import com.brawler.lasttrain.client.*;
import com.brawler.lasttrain.client.render.*;
import com.brawler.lasttrain.combat.FistWrapType;
import com.brawler.lasttrain.combat.MaskType;
import com.brawler.lasttrain.combat.MeleeWeaponStyle;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import org.lwjgl.glfw.GLFW;

public class LastTrainClient implements ClientModInitializer {
    private static KeyBinding keyGrapple;
    private static KeyBinding keyFinisher;
    private static KeyBinding keyMask;
    private static KeyBinding keyHijackLeap;
    private static KeyBinding keyDialogueNext;

    private static boolean prevA = false;
    private static boolean prevD = false;
    private static boolean prevF = false;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.RAIDER, RaiderRenderer::new);
        EntityRendererRegistry.register(ModEntities.STATION_BOSS, StationBossRenderer::new);
        EntityRendererRegistry.register(ModEntities.WASTELAND_VEHICLE, WastelandVehicleRenderer::new);
        EntityRendererRegistry.register(ModEntities.STORY_NPC, StoryNpcRenderer::new);

        // Finisher moved to [X] (zero conflict with vanilla Swap Offhand [F]!), AND [F] + [RMB] on downed ALSO work!
        keyGrapple = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.lasttrain.grapple", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.lasttrain"));
        keyFinisher = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.lasttrain.finisher", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, "category.lasttrain"));
        keyMask = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.lasttrain.mask", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.lasttrain"));
        keyHijackLeap = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.lasttrain.hijack", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.lasttrain"));
        keyDialogueNext = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.lasttrain.dialogue", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.lasttrain"));

        WorldRenderEvents.AFTER_ENTITIES.register(TrainSpeedSceneryRenderer::render);

        HudRenderCallback.EVENT.register((drawContext, tickDelta) -> {
            MaskHudOverlay.render(drawContext, tickDelta);
            CampaignHudOverlay.render(drawContext, tickDelta);
            GrappleHudOverlay.render(drawContext, tickDelta);
            HijackMiniGameHud.render(drawContext, tickDelta);
            HotlineDialogueHud.render(drawContext, tickDelta);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientState.tick();
            CameraEffects.tick();
            HotlineDialogueHud.tick();

            if (client.player == null) return;
            long win = client.getWindow().getHandle();

            // Also detect raw [F] press when no screen is open so players used to pressing F still trigger Finishers!
            if (client.currentScreen == null) {
                boolean curF = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_F) == GLFW.GLFW_PRESS;
                if (curF && !prevF) {
                    ClientPlayNetworking.send(ModPackets.C2S_FINISHER, PacketByteBufs.empty());
                }
                prevF = curF;
            } else {
                prevF = false;
            }

            if (ClientState.hijackActive && ClientState.hijackPhase == 1 && client.currentScreen == null) {
                boolean curA = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_A) == GLFW.GLFW_PRESS;
                boolean curD = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_D) == GLFW.GLFW_PRESS;
                if (curA && !prevA) {
                    PacketByteBuf b = PacketByteBufs.create();
                    b.writeInt(0);
                    ClientPlayNetworking.send(ModPackets.C2S_HIJACK_INPUT, b);
                }
                if (curD && !prevD) {
                    PacketByteBuf b = PacketByteBufs.create();
                    b.writeInt(1);
                    ClientPlayNetworking.send(ModPackets.C2S_HIJACK_INPUT, b);
                }
                prevA = curA; prevD = curD;
            } else {
                prevA = false; prevD = false;
            }

            while (keyGrapple.wasPressed()) ClientPlayNetworking.send(ModPackets.C2S_GRAPPLE, PacketByteBufs.empty());
            while (keyFinisher.wasPressed()) ClientPlayNetworking.send(ModPackets.C2S_FINISHER, PacketByteBufs.empty());
            while (keyMask.wasPressed()) ClientPlayNetworking.send(ModPackets.C2S_MASK_TOGGLE, PacketByteBufs.empty());
            while (keyHijackLeap.wasPressed()) ClientPlayNetworking.send(ModPackets.C2S_HIJACK_LEAP, PacketByteBufs.empty());
            while (keyDialogueNext.wasPressed()) HotlineDialogueHud.advanceOrClose();
        });

        ClientPlayNetworking.registerGlobalReceiver(ModPackets.S2C_PLAYER_STATE, (client, handler, buf, sender) -> {
            String maskId = buf.readString();
            int crackStage = buf.readInt();
            String wrapId = buf.readString();
            float adr = buf.readFloat();
            float blood = buf.readFloat();
            boolean triggerMaskAnim = buf.readBoolean();
            client.execute(() -> {
                ClientState.activeMask = MaskType.byId(maskId);
                ClientState.maskDamageStage = crackStage;
                ClientState.fistWrap = FistWrapType.byId(wrapId);
                ClientState.adrenaline = adr;
                ClientState.knuckleBlood = blood;
                if (triggerMaskAnim) ClientState.triggerMaskInspectAnim();
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(ModPackets.S2C_CAMERA_IMPULSE, (client, handler, buf, sender) -> {
            float shake = buf.readFloat(), pitch = buf.readFloat(), roll = buf.readFloat();
            int hitStop = buf.readInt();
            float bloodLens = buf.readFloat();
            client.execute(() -> CameraEffects.addImpulse(shake, pitch, roll, hitStop, bloodLens));
        });

        ClientPlayNetworking.registerGlobalReceiver(ModPackets.S2C_DIALOGUE, (client, handler, buf, sender) -> {
            String id = buf.readString();
            client.execute(() -> HotlineDialogueHud.startDialogue(id));
        });

        ClientPlayNetworking.registerGlobalReceiver(ModPackets.S2C_CAMPAIGN_HUD, (client, handler, buf, sender) -> {
            String title = buf.readString();
            String status = buf.readString();
            float speed = buf.readFloat();
            float progress = buf.readFloat();
            String event = buf.readString();
            boolean atStation = buf.readBoolean();
            int biomeOrd = buf.readInt();
            String biomeName = buf.readString();
            client.execute(() -> {
                ClientState.chapterTitle = title;
                ClientState.statusLine = status;
                ClientState.trainSpeed = speed;
                ClientState.chapterProgress = progress;
                ClientState.activeEvent = event;
                ClientState.atStation = atStation;
                ClientState.biomeOrdinal = biomeOrd;
                ClientState.biomeName = biomeName;
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(ModPackets.S2C_HIJACK_QTE, (client, handler, buf, sender) -> {
            boolean active = buf.readBoolean();
            int phase = buf.readInt();
            float balPos = buf.readFloat(), prog = buf.readFloat();
            int hits = buf.readInt(), needed = buf.readInt();
            boolean isBike = buf.readBoolean();
            client.execute(() -> {
                ClientState.hijackActive = active;
                ClientState.hijackPhase = phase;
                ClientState.hijackBalancePos = balPos;
                ClientState.hijackProgress = prog;
                ClientState.hijackSmashHits = hits;
                ClientState.hijackSmashNeeded = needed;
                ClientState.hijackIsBike = isBike;
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(ModPackets.S2C_GRAPPLE_HUD, (client, handler, buf, sender) -> {
            boolean active = buf.readBoolean();
            float prog = buf.readFloat();
            String name = buf.readString();
            client.execute(() -> {
                ClientState.grappleActive = active;
                ClientState.chokeProgress = prog;
                ClientState.grappleTargetName = name;
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(ModPackets.S2C_FINISHER_ANIM, (client, handler, buf, sender) -> {
            boolean active = buf.readBoolean();
            int styleId = buf.readInt();
            boolean triggerBeat = buf.readBoolean();
            client.execute(() -> {
                ClientState.finisherActive = active;
                ClientState.finisherStyle = MeleeWeaponStyle.byId(styleId);
                if (triggerBeat) ClientState.triggerPunch();
            });
        });
    }
}
