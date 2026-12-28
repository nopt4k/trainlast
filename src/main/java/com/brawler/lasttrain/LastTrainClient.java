package com.brawler.lasttrain;

import com.brawler.lasttrain.client.*;
import com.brawler.lasttrain.client.render.*;
import com.brawler.lasttrain.combat.FistWrapType;
import com.brawler.lasttrain.combat.MaskType;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class LastTrainClient implements ClientModInitializer {
    private static KeyBinding keyGrapple;
    private static KeyBinding keyFinisher;
    private static KeyBinding keyMask;
    private static KeyBinding keyHijackLeap;
    private static KeyBinding keyDialogueNext;

    @Override
    public void onInitializeClient() {
        // Entity GeckoLib Renderers
        EntityRendererRegistry.register(ModEntities.RAIDER, RaiderRenderer::new);
        EntityRendererRegistry.register(ModEntities.STATION_BOSS, StationBossRenderer::new);
        EntityRendererRegistry.register(ModEntities.WASTELAND_VEHICLE, WastelandVehicleRenderer::new);
        EntityRendererRegistry.register(ModEntities.STORY_NPC, StoryNpcRenderer::new);

        // Keybindings
        keyGrapple = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.lasttrain.grapple", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.lasttrain"));
        keyFinisher = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.lasttrain.finisher", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F, "category.lasttrain"));
        keyMask = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.lasttrain.mask", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.lasttrain"));
        keyHijackLeap = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.lasttrain.hijack", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.lasttrain"));
        keyDialogueNext = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.lasttrain.dialogue", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.lasttrain"));

        // HUD Overlays (Mask visor, blood lens, Campaign bar, Hotline Miami Dialogue)
        HudRenderCallback.EVENT.register((drawContext, tickDelta) -> {
            MaskHudOverlay.render(drawContext, tickDelta);
            CampaignHudOverlay.render(drawContext, tickDelta);
            HotlineDialogueHud.render(drawContext, tickDelta);
        });

        // Client Tick
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientState.tick();
            CameraEffects.tick();
            HotlineDialogueHud.tick();

            if (client.player == null) return;
            while (keyGrapple.wasPressed()) {
                ClientPlayNetworking.send(ModPackets.C2S_GRAPPLE, PacketByteBufs.empty());
            }
            while (keyFinisher.wasPressed()) {
                ClientPlayNetworking.send(ModPackets.C2S_FINISHER, PacketByteBufs.empty());
            }
            while (keyMask.wasPressed()) {
                ClientPlayNetworking.send(ModPackets.C2S_MASK_TOGGLE, PacketByteBufs.empty());
            }
            while (keyHijackLeap.wasPressed()) {
                ClientPlayNetworking.send(ModPackets.C2S_HIJACK_LEAP, PacketByteBufs.empty());
            }
            while (keyDialogueNext.wasPressed()) {
                HotlineDialogueHud.advanceOrClose();
            }
        });

        // S2C Packet Receivers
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
            float shake = buf.readFloat();
            float pitch = buf.readFloat();
            float roll = buf.readFloat();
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
            client.execute(() -> {
                ClientState.chapterTitle = title;
                ClientState.statusLine = status;
                ClientState.trainSpeed = speed;
                ClientState.chapterProgress = progress;
                ClientState.activeEvent = event;
                ClientState.atStation = atStation;
            });
        });
    }
}
