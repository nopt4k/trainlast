package com.brawler.lasttrain.client;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.combat.MaskType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

public class MaskHudOverlay {
    private static final Identifier LENS_BLOOD = new Identifier(LastTrainMod.MOD_ID, "textures/gui/lens_blood.png");

    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        int w = client.getWindow().getScaledWidth();
        int h = client.getWindow().getScaledHeight();

        RenderSystem.enableBlend();

        if (ClientState.activeMask != MaskType.NONE && ClientState.maskAnimTicks < 6) {
            Identifier visorTex = new Identifier(LastTrainMod.MOD_ID, "textures/gui/visor_" + ClientState.activeMask.id + ".png");
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.94f);
            ctx.drawTexture(visorTex, 0, 0, 0, 0, w, h, w, h);

            if (ClientState.maskDamageStage > 0) {
                Identifier crackTex = new Identifier(LastTrainMod.MOD_ID, "textures/gui/visor_crack_" + ClientState.maskDamageStage + ".png");
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.88f);
                ctx.drawTexture(crackTex, 0, 0, 0, 0, w, h, w, h);
            }
        }

        if (CameraEffects.lensBloodAlpha > 0.02f) {
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, CameraEffects.lensBloodAlpha * 0.78f);
            ctx.drawTexture(LENS_BLOOD, 0, 0, 0, 0, w, h, w, h);
        }

        if (ClientState.isBeastMode()) {
            int pulse = (int) (45 + 30 * Math.sin(System.currentTimeMillis() * 0.01));
            int borderColor = (pulse << 24) | 0xD90429;
            ctx.fill(0, 0, w, 9, borderColor);
            ctx.fill(0, h - 9, w, h, borderColor);
            ctx.fill(0, 0, 9, h, borderColor);
            ctx.fill(w - 9, 0, w, h, borderColor);
        }

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }
}
