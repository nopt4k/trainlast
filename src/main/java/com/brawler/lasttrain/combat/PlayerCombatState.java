package com.brawler.lasttrain.combat;

import net.minecraft.entity.player.PlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PlayerCombatState {
    private static final Map<UUID, PlayerCombatState> STATES = new HashMap<>();

    public MaskType activeMask = MaskType.NONE;
    public int maskDurability = 0;
    public int maskDamageStage = 0; // 0..3 HUD cracks
    public FistWrapType fistWrap = FistWrapType.DIRTY_BANDAGES;
    public float adrenaline = 0.0f; // 0..100
    public float knuckleBlood = 0.0f; // 0..1
    public int comboStep = 0;
    public long lastPunchTick = 0;
    public int totalBonesBroken = 0;
    public int totalKills = 0;
    public int bounceBackTicks = 0;

    public static PlayerCombatState get(PlayerEntity player) {
        return STATES.computeIfAbsent(player.getUuid(), u -> new PlayerCombatState());
    }

    public boolean isBeastMode() {
        return adrenaline >= 80.0f;
    }

    public void damageMask(int amount) {
        if (activeMask == MaskType.NONE) return;
        maskDurability = Math.max(0, maskDurability - amount);
        float pct = (float) maskDurability / Math.max(1, activeMask.maxDurability);
        if (maskDurability <= 0) {
            activeMask = MaskType.NONE;
            maskDamageStage = 0;
        } else if (pct < 0.3f) {
            maskDamageStage = 3;
        } else if (pct < 0.6f) {
            maskDamageStage = 2;
        } else if (pct < 0.85f) {
            maskDamageStage = 1;
        }
    }
}
