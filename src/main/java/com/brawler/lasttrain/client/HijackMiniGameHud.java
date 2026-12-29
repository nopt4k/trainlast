package com.brawler.lasttrain.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class HijackMiniGameHud {
    public static void render(DrawContext ctx, float tickDelta) {
        if (!ClientState.hijackActive) return;
        MinecraftClient client = MinecraftClient.getInstance();
        int sw = client.getWindow().getScaledWidth();
        int sh = client.getWindow().getScaledHeight();

        int cx = sw / 2;
        int y = sh / 2 + 28;
        int panelW = 246;
        int panelH = 62;
        int x = cx - panelW / 2;

        ctx.fill(x - 2, y - 2, x + panelW + 2, y + panelH + 2, ClientState.hijackPhase == 1 ? 0xFFFFAA00 : 0xFFFF1144);
        ctx.fill(x, y, x + panelW, y + panelH, 0xDF0B0910);

        if (ClientState.hijackPhase == 1) {
            String title = "УДЕРЖИ РАВНОВЕСИЕ! ТАПАЙ [A] / [D]";
            ctx.drawTextWithShadow(client.textRenderer, title, cx - client.textRenderer.getWidth(title) / 2, y + 6, 0xFFFFDD44);

            int barX = x + 20, barW = panelW - 40, barY = y + 22;
            ctx.fill(barX, barY, barX + barW, barY + 14, 0xFF3A1216);
            ctx.fill(barX + (int) (barW * 0.26f), barY, barX + (int) (barW * 0.74f), barY + 14, 0xFF1D6E34);

            int needleX = barX + (int) (((ClientState.hijackBalancePos + 1.0f) * 0.5f) * barW);
            boolean safe = Math.abs(ClientState.hijackBalancePos) <= 0.48f;
            ctx.fill(needleX - 3, barY - 2, needleX + 3, barY + 16, safe ? 0xFFFFFFFF : 0xFFFF2233);

            ctx.drawTextWithShadow(client.textRenderer, "[A]", x + 4, barY + 3, ClientState.hijackBalancePos > 0.15f ? 0xFF44FF66 : 0xFFAAAAAA);
            ctx.drawTextWithShadow(client.textRenderer, "[D]", x + panelW - 18, barY + 3, ClientState.hijackBalancePos < -0.15f ? 0xFF44FF66 : 0xFFAAAAAA);

            ctx.fill(barX, y + 44, barX + barW, y + 52, 0xFF22222A);
            ctx.fill(barX, y + 44, barX + (int) (barW * ClientState.hijackProgress), y + 52, 0xFF22DD66);
        } else if (ClientState.hijackPhase == 2) {
            boolean pulse = (System.currentTimeMillis() / 130) % 2 == 0;
            String title = ClientState.hijackIsBike
                    ? "СНЕСИ БАЙКЕРА! ТАПАЙ [ЛКМ]!"
                    : "ПРОБЕЙ СТЕКЛО И УБЕЙ ВОДИТЕЛЯ! ТАПАЙ [ЛКМ]!";
            ctx.drawTextWithShadow(client.textRenderer, title, cx - client.textRenderer.getWidth(title) / 2, y + 8, pulse ? 0xFFFF3355 : 0xFFFFFF55);
            String sub = "Удары: " + ClientState.hijackSmashHits + " / " + ClientState.hijackSmashNeeded;
            ctx.drawTextWithShadow(client.textRenderer, sub, cx - client.textRenderer.getWidth(sub) / 2, y + 23, 0xFFF2F2F2);
            int barX = x + 20, barW = panelW - 40;
            float pct = (float) ClientState.hijackSmashHits / Math.max(1, ClientState.hijackSmashNeeded);
            ctx.fill(barX, y + 38, barX + barW, y + 50, 0xFF2A1418);
            ctx.fill(barX, y + 38, barX + (int) (barW * pct), y + 50, 0xFFE61938);
        }
    }
}
