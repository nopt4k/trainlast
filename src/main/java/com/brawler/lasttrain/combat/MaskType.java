package com.brawler.lasttrain.combat;

public enum MaskType {
    NONE("none", "Без маски", 0, 1.0f, 1.0f, 1.0f, 0.0f),
    ROOSTER("rooster", "Маска Петуха", 12, 1.25f, 1.05f, 1.0f, 0.0f),
    WOLF("wolf", "Маска Волка", 14, 1.05f, 1.45f, 1.05f, 0.0f),
    WELDER("welder", "Маска Сварщика", 22, 0.95f, 1.10f, 1.0f, 0.35f),
    RESPIRATOR("respirator", "Респиратор", 16, 1.0f, 1.0f, 1.0f, 0.15f),
    PIG("pig", "Маска Свиньи", 14, 1.10f, 1.15f, 1.55f, 0.05f),
    SKELETON("skeleton", "Маска Скелета", 14, 1.15f, 1.20f, 1.15f, 0.05f),
    RAVEN("raven", "Маска Ворона", 12, 1.10f, 1.10f, 1.20f, 0.10f);

    public final String id;
    public final String ruName;
    public final int maxDurability;
    public final float attackSpeedMult;
    public final float throwDamageMult;
    public final float boneBreakChanceMult;
    public final float headDamageReduction;

    MaskType(String id, String ruName, int maxDurability, float attackSpeedMult,
             float throwDamageMult, float boneBreakChanceMult, float headDamageReduction) {
        this.id = id;
        this.ruName = ruName;
        this.maxDurability = maxDurability;
        this.attackSpeedMult = attackSpeedMult;
        this.throwDamageMult = throwDamageMult;
        this.boneBreakChanceMult = boneBreakChanceMult;
        this.headDamageReduction = headDamageReduction;
    }

    public static MaskType byId(String id) {
        for (MaskType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return NONE;
    }
}
