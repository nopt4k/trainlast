package com.brawler.lasttrain.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Displays Neck Chokehold options & strangulation bar right on screen!
 */
public class GrappleHudOverlay {
    public static void render(DrawContext ctx, float tickDelta) {
        if (!ClientState.grappleActive) return;
        MinecraftClient client = MinecraftClient.getInstance();
        int sw = client.getWindow().getScaledWidth();
        int sh = client.getWindow().getScaledHeight();

        int cx = sw / 2;
        int y = sh / 2 + 24;
        int w = 250;
        int h = 58;
        int x = cx - w / 2;

        ctx.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFFE61938);
        ctx.fill(x, y, x + w, y + h, 0xE20B0810);

        String title = "ЗАХВАТ ЗА ШЕЮ: " + ClientState.grappleTargetName;
        ctx.drawTextWithShadow(client.textRenderer, title, cx - client.textRenderer.getWidth(title) / 2, y + 6, 0xFFFF5566);

        // Choke progress bar
        int barX = x + 16;
        int barW = w - 32;
        ctx.fill(barX, y + 20, barX + barW, y + 32, 0xFF28121A);
        ctx.fill(barX, y + 20, barX + (int) (barW * ClientState.chokeProgress), y + 32, 0xFFBB11FF);
        String pct = "Удушение: " + Math.round(ClientState.chokeProgress * 100) + "%";
        ctx.drawTextWithShadow(client.textRenderer, pct, cx - client.textRenderer.getWidth(pct) / 2, y + 22, 0xFFFFFFFF);

        String controls = "[G] Придушить   [X] Свернуть шею   [ЛКМ] Об стену";
        ctx.drawTextWithShadow(client.textRenderer, controls, cx - client.textRenderer.getWidth(controls) / 2, y + 40, 0xFFFFEE55);
    }
}
