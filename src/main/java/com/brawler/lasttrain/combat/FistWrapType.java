package com.brawler.lasttrain.combat;

public enum FistWrapType {
    DIRTY_BANDAGES("dirty_bandages", "Грязные бинты", 0.0f, 1.0f, 1.0f),
    LEATHER_PADS("leather_pads", "Кожаные накладки", 1.8f, 1.10f, 0.78f),
    CHAIN_WRAPS("chain_wraps", "Обмотка с цепью", 3.5f, 1.70f, 1.10f),
    TACTICAL_WRAPS("tactical_wraps", "Тактические бинты", 2.6f, 1.35f, 0.85f);

    public final String id;
    public final String ruName;
    public final float bonusDamage;
    public final float boneBreakMult;
    public final float cameraRecoilMult;

    FistWrapType(String id, String ruName, float bonusDamage, float boneBreakMult, float cameraRecoilMult) {
        this.id = id;
        this.ruName = ruName;
        this.bonusDamage = bonusDamage;
        this.boneBreakMult = boneBreakMult;
        this.cameraRecoilMult = cameraRecoilMult;
    }

    public static FistWrapType byId(String id) {
        for (FistWrapType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return DIRTY_BANDAGES;
    }
}
