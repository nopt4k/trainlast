package com.brawler.lasttrain.client;

import com.brawler.lasttrain.combat.FistWrapType;
import com.brawler.lasttrain.combat.MaskType;

public class ClientState {
    public static MaskType activeMask = MaskType.NONE;
    public static int maskDamageStage = 0;
    public static FistWrapType fistWrap = FistWrapType.DIRTY_BANDAGES;
    public static float adrenaline = 0.0f;
    public static float knuckleBlood = 0.0f;

    // First-person fist punch animation state
    public static int punchTicks = 0;
    public static int punchDuration = 10;
    public static int comboIndex = 0; // 0=left jab, 1=right cross, 2=left hook, 3=right uppercut

    // 3D Mask inspect & equip animation (32 ticks: 0..20 inspect/rotate, 20..32 pull onto camera)
    public static int maskAnimTicks = 0;
    public static final int MASK_ANIM_MAX = 32;

    // Campaign HUD sync
    public static String chapterTitle = "";
    public static String statusLine = "";
    public static float trainSpeed = 0.0f;
    public static float chapterProgress = 0.0f;
    public static String activeEvent = "";
    public static boolean atStation = false;

    public static void triggerPunch() {
        comboIndex = (comboIndex + 1) % 4;
        punchDuration = (comboIndex == 3) ? 13 : 9;
        punchTicks = punchDuration;
    }

    public static void triggerMaskInspectAnim() {
        maskAnimTicks = MASK_ANIM_MAX;
    }

    public static void tick() {
        if (punchTicks > 0) punchTicks--;
        if (maskAnimTicks > 0) maskAnimTicks--;
    }

    public static boolean isBeastMode() {
        return adrenaline >= 80.0f;
    }
}
