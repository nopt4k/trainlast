package com.brawler.lasttrain.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class CampaignHudOverlay {
    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        int sw = client.getWindow().getScaledWidth();
        int sh = client.getWindow().getScaledHeight();

        // Top-left dark sleek Campaign / Train panel
        if (!ClientState.chapterTitle.isEmpty()) {
            ctx.fill(8, 8, 245, 52, 0xB80A0A0E);
            ctx.fill(8, 8, 11, 52, ClientState.atStation ? 0xFF22DD66 : 0xFFE63946);
            ctx.drawTextWithShadow(client.textRenderer, ClientState.chapterTitle, 16, 12, 0xFFF8F8F8);
            ctx.drawTextWithShadow(client.textRenderer, ClientState.statusLine, 16, 24, 0xFFAAAAAA);

            // Progress bar to next Rest Stop
            ctx.fill(16, 38, 236, 44, 0xFF222228);
            int fillW = (int) (220 * ClientState.chapterProgress);
            ctx.fill(16, 38, 16 + fillW, 44, ClientState.atStation ? 0xFF22DD66 : 0xFFE63946);
        }

        // Active Random Transit Event Alert (Top-Center)
        if (!ClientState.activeEvent.isEmpty()) {
            int tw = client.textRenderer.getWidth(ClientState.activeEvent);
            int cx = sw / 2;
            ctx.fill(cx - tw / 2 - 10, 10, cx + tw / 2 + 10, 26, 0xCC880011);
            ctx.drawTextWithShadow(client.textRenderer, ClientState.activeEvent, cx - tw / 2, 14, 0xFFFFEE55);
        }

        // Bottom-left Adrenaline / Beast Mode bar & Controls hint
        int bx = 10;
        int by = sh - 30;
        ctx.fill(bx, by, bx + 130, by + 20, 0xB80A0A0E);
        ctx.drawTextWithShadow(client.textRenderer,
                ClientState.isBeastMode() ? "ОКНО ЗВЕРЯ!" : "АДРЕНАЛИН",
                bx + 5, by + 3, ClientState.isBeastMode() ? 0xFFFF2255 : 0xFFCCCCCC);
        ctx.fill(bx + 5, by + 13, bx + 125, by + 17, 0xFF24242A);
        int adrW = (int) (120 * (ClientState.adrenaline / 100.0f));
        ctx.fill(bx + 5, by + 13, bx + 5 + adrW, by + 17, ClientState.isBeastMode() ? 0xFFFF0055 : 0xFFFF8800);

        // Compact Controls Reminder (Bottom-Right)
        String hint = "[ЛКМ] Кулаки  [G] Захват  [F] Добивание  [R] Маска  [V] Прыжок на байк";
        int hw = client.textRenderer.getWidth(hint);
        ctx.fill(sw - hw - 14, sh - 20, sw - 6, sh - 6, 0x990A0A0E);
        ctx.drawTextWithShadow(client.textRenderer, hint, sw - hw - 10, sh - 16, 0xFFDDDDDD);
    }
}
