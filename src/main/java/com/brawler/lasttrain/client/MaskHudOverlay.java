package com.brawler.lasttrain.client;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.combat.MaskType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * Renders:
 * 1. Unique first-person Mask Visor / Eyehole overlay when wearing one of the 7 masks
 * 2. Dynamic crack stages (1..3) as mask takes damage
 * 3. Blood splatter droplets on the camera lens during brutal hits/finishers
 * 4. Hotline Miami crimson/neon Beast Mode vignette at high adrenaline
 */
public class MaskHudOverlay {
    private static final Identifier LENS_BLOOD = new Identifier(LastTrainMod.MOD_ID, "textures/gui/lens_blood.png");

    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        int w = client.getWindow().getScaledWidth();
        int h = client.getWindow().getScaledHeight();

        RenderSystem.enableBlend();

        // 1. Mask Visor Overlay (only after equip animation finishes pulling over face)
        if (ClientState.activeMask != MaskType.NONE && ClientState.maskAnimTicks < 6) {
            Identifier visorTex = new Identifier(LastTrainMod.MOD_ID, "textures/gui/visor_" + ClientState.activeMask.id + ".png");
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.92f);
            ctx.drawTexture(visorTex, 0, 0, 0, 0, w, h, w, h);

            if (ClientState.maskDamageStage > 0) {
                Identifier crackTex = new Identifier(LastTrainMod.MOD_ID, "textures/gui/visor_crack_" + ClientState.maskDamageStage + ".png");
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.85f);
                ctx.drawTexture(crackTex, 0, 0, 0, 0, w, h, w, h);
            }
        }

        // 2. Blood splatter on camera lens
        if (CameraEffects.lensBloodAlpha > 0.02f) {
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, CameraEffects.lensBloodAlpha * 0.8f);
            ctx.drawTexture(LENS_BLOOD, 0, 0, 0, 0, w, h, w, h);
        }

        // 3. Adrenaline "Beast Mode" red/neon screen border pulse
        if (ClientState.isBeastMode()) {
            int pulse = (int) (45 + 30 * Math.sin(System.currentTimeMillis() * 0.01));
            int borderColor = (pulse << 24) | 0xD90429;
            ctx.fill(0, 0, w, 10, borderColor);
            ctx.fill(0, h - 10, w, h, borderColor);
            ctx.fill(0, 0, 10, h, borderColor);
            ctx.fill(w - 10, 0, w, h, borderColor);
        }

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }
}
