package com.brawler.lasttrain.client;

import com.brawler.lasttrain.combat.FistWrapType;
import com.brawler.lasttrain.combat.MaskType;

public class ClientState {
    public static MaskType activeMask = MaskType.NONE;
    public static int maskDamageStage = 0;
    public static FistWrapType fistWrap = FistWrapType.DIRTY_BANDAGES;
    public static float adrenaline = 0.0f;
    public static float knuckleBlood = 0.0f;

    // Smooth punch animation state
    public static int punchTicks = 0;
    public static int punchDuration = 11;
    public static int comboIndex = 0; // 0=left jab, 1=right cross, 2=left hook, 3=right uppercut

    // Smooth 3D Mask Inspect & Pull-Over-Face animation (46 ticks)
    public static int maskAnimTicks = 0;
    public static final int MASK_ANIM_MAX = 46;

    // Campaign & moving train sync
    public static String chapterTitle = "";
    public static String statusLine = "";
    public static float trainSpeed = 0.0f;
    public static float chapterProgress = 0.0f;
    public static String activeEvent = "";
    public static boolean atStation = false;
    public static int actNumber = 1;

    // Smooth continuous scroll distance for 60-144 FPS passing world renderer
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

    public static boolean isBeastMode() {
        return adrenaline >= 80.0f;
    }
}
