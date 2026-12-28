package com.brawler.lasttrain.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class CampaignHudOverlay {
    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        int sw = client.getWindow().getScaledWidth();
        int sh = client.getWindow().getScaledHeight();

        if (!ClientState.chapterTitle.isEmpty()) {
            ctx.fill(8, 8, 265, 52, 0xBE0A0A0E);
            ctx.fill(8, 8, 11, 52, ClientState.atStation ? 0xFF22DD66 : 0xFFE63946);
            ctx.drawTextWithShadow(client.textRenderer, ClientState.chapterTitle, 16, 12, 0xFFF8F8F8);
            ctx.drawTextWithShadow(client.textRenderer, ClientState.statusLine, 16, 24, 0xFFBBBBBB);

            ctx.fill(16, 38, 256, 44, 0xFF222228);
            int fillW = (int) (240 * ClientState.chapterProgress);
            ctx.fill(16, 38, 16 + fillW, 44, ClientState.atStation ? 0xFF22DD66 : 0xFFE63946);
        }

        if (!ClientState.activeEvent.isEmpty()) {
            int tw = client.textRenderer.getWidth(ClientState.activeEvent);
            int cx = sw / 2;
            ctx.fill(cx - tw / 2 - 10, 10, cx + tw / 2 + 10, 26, 0xCC880011);
            ctx.drawTextWithShadow(client.textRenderer, ClientState.activeEvent, cx - tw / 2, 14, 0xFFFFEE55);
        }

        int bx = 10;
        int by = sh - 30;
        ctx.fill(bx, by, bx + 132, by + 20, 0xBE0A0A0E);
        ctx.drawTextWithShadow(client.textRenderer,
                ClientState.isBeastMode() ? "ОКНО ЗВЕРЯ!" : "АДРЕНАЛИН",
                bx + 5, by + 3, ClientState.isBeastMode() ? 0xFFFF2255 : 0xFFCCCCCC);
        ctx.fill(bx + 5, by + 13, bx + 127, by + 17, 0xFF24242A);
        int adrW = (int) (122 * (ClientState.adrenaline / 100.0f));
        ctx.fill(bx + 5, by + 13, bx + 5 + adrW, by + 17, ClientState.isBeastMode() ? 0xFFFF0055 : 0xFFFF8800);

        String hint = "[ЛКМ] Кулаки  [G] Захват  [F] Добить лежачего  [R] 3D Маска  [V] Захват байка";
        int hw = client.textRenderer.getWidth(hint);
        ctx.fill(sw - hw - 14, sh - 20, sw - 6, sh - 6, 0xA00A0A0E);
        ctx.drawTextWithShadow(client.textRenderer, hint, sw - hw - 10, sh - 16, 0xFFDDDDDD);
    }
}
