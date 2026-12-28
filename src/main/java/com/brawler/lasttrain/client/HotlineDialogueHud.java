package com.brawler.lasttrain.client;

import com.brawler.lasttrain.LastTrainMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.resource.Resource;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Hotline Miami-style VHS/Neon Dialogue Box:
 * - Tilted dark box with crimson/neon glowing border & animated scanlines
 * - Animated 2-frame glitching NPC portrait on the left
 * - Typewriter text reveal with per-character teletype sound blips
 * - Loads story dialogues from assets/lasttrain/dialogues/<id>.json
 */
public class HotlineDialogueHud {
    public record Line(String speaker, String portrait, int accentColor, float voicePitch, String text) {}

    private static final List<Line> QUEUE = new ArrayList<>();
    private static int currentIndex = -1;
    private static int revealedChars = 0;
    private static int tickCounter = 0;
    private static int autoCloseTicks = 0;

    public static void startDialogue(String dialogueId) {
        QUEUE.clear();
        currentIndex = -1;
        revealedChars = 0;
        autoCloseTicks = 0;

        MinecraftClient client = MinecraftClient.getInstance();
        Identifier resId = new Identifier(LastTrainMod.MOD_ID, "dialogues/" + dialogueId + ".json");
        Optional<Resource> opt = client.getResourceManager().getResource(resId);
        if (opt.isPresent()) {
            try (InputStreamReader reader = new InputStreamReader(opt.get().getInputStream(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonArray arr = root.getAsJsonArray("lines");
                for (JsonElement el : arr) {
                    JsonObject obj = el.getAsJsonObject();
                    String speaker = obj.get("speaker").getAsString();
                    String portrait = obj.get("portrait").getAsString();
                    int color = (int) Long.parseLong(obj.get("color").getAsString().replace("#", ""), 16);
                    float pitch = obj.has("pitch") ? obj.get("pitch").getAsFloat() : 1.0f;
                    String text = obj.get("text").getAsString();
                    QUEUE.add(new Line(speaker, portrait, color, pitch, text));
                }
            } catch (Exception e) {
                LastTrainMod.LOGGER.error("Failed to load dialogue {}", dialogueId, e);
            }
        }
        if (QUEUE.isEmpty()) {
            QUEUE.add(new Line("СВИДЕТЕЛЬ", "witness", 0xFF0055, 0.75f, "Тебе правда нравится звук ломающихся костей?"));
        }
        currentIndex = 0;
    }

    public static void advanceOrClose() {
        if (!isActive()) return;
        Line line = QUEUE.get(currentIndex);
        if (revealedChars < line.text.length()) {
            revealedChars = line.text.length();
            return;
        }
        currentIndex++;
        revealedChars = 0;
        autoCloseTicks = 0;
        if (currentIndex >= QUEUE.size()) {
            QUEUE.clear();
            currentIndex = -1;
        }
    }

    public static boolean isActive() {
        return currentIndex >= 0 && currentIndex < QUEUE.size();
    }

    public static void tick() {
        if (!isActive()) return;
        tickCounter++;
        Line line = QUEUE.get(currentIndex);
        if (revealedChars < line.text.length()) {
            revealedChars++;
            if (revealedChars % 2 == 0) {
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player != null) {
                    float jitter = (float) ((Math.random() - 0.5) * 0.16);
                    client.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25f, line.voicePitch + jitter);
                }
            }
        } else {
            autoCloseTicks++;
            if (autoCloseTicks > 110) {
                advanceOrClose();
            }
        }
    }

    public static void render(DrawContext ctx, float tickDelta) {
        if (!isActive()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        int sw = client.getWindow().getScaledWidth();
        int sh = client.getWindow().getScaledHeight();

        Line line = QUEUE.get(currentIndex);
        int boxW = Math.min(380, sw - 30);
        int boxH = 74;
        int x = (sw - boxW) / 2;
        int y = sh - boxH - 36;

        // Slight Hotline Miami VHS jitter
        int jitterX = (tickCounter % 11 == 0) ? 1 : 0;
        int jitterY = (tickCounter % 17 == 0) ? -1 : 0;
        int accent = 0xFF000000 | line.accentColor;

        // Neon shadow border + dark VHS frame
        ctx.fill(x - 3 + jitterX, y - 3 + jitterY, x + boxW + 3 + jitterX, y + boxH + 3 + jitterY, accent);
        ctx.fill(x + jitterX, y + jitterY, x + boxW + jitterX, y + boxH + jitterY, 0xEC09070D);

        // Scanlines across dialogue box
        for (int sy = y; sy < y + boxH; sy += 4) {
            ctx.fill(x, sy, x + boxW, sy + 1, 0x22FFFFFF);
        }

        // Animated 2-frame talking NPC portrait on left
        boolean mouthOpen = revealedChars < line.text.length() && (tickCounter / 3) % 2 == 0;
        Identifier portraitTex = new Identifier(LastTrainMod.MOD_ID,
                "textures/gui/portraits/" + line.portrait + (mouthOpen ? "_talk.png" : "_idle.png"));
        RenderSystem.enableBlend();
        ctx.fill(x + 6, y + 6, x + 66, y + 66, 0xFF150919);
        ctx.drawTexture(portraitTex, x + 8, y + 8, 0, 0, 56, 56, 56, 56);

        // Speaker Name + Typewriter Text
        ctx.drawTextWithShadow(client.textRenderer, line.speaker, x + 76, y + 8, accent);

        String shown = line.text.substring(0, Math.min(revealedChars, line.text.length()));
        int textMaxW = boxW - 86;
        var wrapped = client.textRenderer.wrapLines(net.minecraft.text.Text.literal(shown), textMaxW);
        int ty = y + 23;
        for (var ordered : wrapped) {
            ctx.drawTextWithShadow(client.textRenderer, ordered, x + 76, ty, 0xFFF2F2F2);
            ty += 11;
        }

        ctx.drawTextWithShadow(client.textRenderer, "[H] Далее >>", x + boxW - 72, y + boxH - 13, 0xAAFF4477);
    }
}
