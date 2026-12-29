package com.brawler.lasttrain.client;

import com.brawler.lasttrain.combat.FistWrapType;
import com.brawler.lasttrain.combat.MaskType;
import com.brawler.lasttrain.combat.MeleeWeaponStyle;

public class ClientState {
    public static MaskType activeMask = MaskType.NONE;
    public static int maskDamageStage = 0;
    public static FistWrapType fistWrap = FistWrapType.DIRTY_BANDAGES;
    public static float adrenaline = 0.0f;
    public static float knuckleBlood = 0.0f;

    public static int punchTicks = 0;
    public static int punchDuration = 11;
    public static int comboIndex = 0;

    public static int maskAnimTicks = 0;
    public static final int MASK_ANIM_MAX = 54;

    // Campaign & Dynamic Biome HUD sync
    public static String chapterTitle = "";
    public static String statusLine = "";
    public static float trainSpeed = 0.0f;
    public static float chapterProgress = 0.0f;
    public static String activeEvent = "";
    public static boolean atStation = false;
    public static int biomeOrdinal = 0;
    public static String biomeName = "Выжженная пустошь";

    // Neck Chokehold Grapple state
    public static boolean grappleActive = false;
    public static float chokeProgress = 0.0f;
    public static String grappleTargetName = "";

    // Finisher First-Person Animation state
    public static boolean finisherActive = false;
    public static MeleeWeaponStyle finisherStyle = MeleeWeaponStyle.FISTS;

    // 2-Phase Hijack QTE Mini-Game state
    public static boolean hijackActive = false;
    public static int hijackPhase = 0;
    public static float hijackBalancePos = 0.0f;
    public static float hijackProgress = 0.0f;
    public static int hijackSmashHits = 0;
    public static int hijackSmashNeeded = 6;
    public static boolean hijackIsBike = false;

    public static double sceneryScrollZ = 0.0;

    public static void triggerPunch() {
        comboIndex = (comboIndex + 1) % 4;
        punchDuration = (comboIndex == 3) ? 14 : 10;
        punchTicks = punchDuration;
    }

    public static void triggerMaskInspectAnim() {
        maskAnimTicks = MASK_ANIM_MAX;
    }

    public static void tick() {
        if (punchTicks > 0) punchTicks--;
        if (maskAnimTicks > 0) maskAnimTicks--;
    }

    public static boolean isBeastMode() { return adrenaline >= 80.0f; }
}
