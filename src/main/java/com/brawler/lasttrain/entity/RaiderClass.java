package com.brawler.lasttrain.entity;

public enum RaiderClass {
    SCOUT("scout", "Шнырь-разведчик", 26.0, 0.34, 4.5, false, false),
    BRUTE("brute", "Громила с битой", 44.0, 0.25, 7.5, false, false),
    KNUCKLER("knuckler", "Боец с кастетами", 34.0, 0.31, 6.0, false, false),
    GUNNER_SHOTGUN("gunner_shotgun", "Стрелок с обрезом", 30.0, 0.27, 8.0, true, false),
    GUNNER_NAGANT("gunner_nagant", "Стрелок с Наганом", 28.0, 0.28, 7.0, true, false),
    HEAVY_TROOPER("heavy_trooper", "Тяжёлый штурмовик", 56.0, 0.23, 8.5, false, true),
    PYRO_MANIAC("pyro_maniac", "Поджигатель", 36.0, 0.30, 6.5, false, false);

    public final String id;
    public final String ruName;
    public final double maxHealth;
    public final double moveSpeed;
    public final double baseDamage;
    public final boolean ranged;
    public final boolean armored;

    RaiderClass(String id, String ruName, double maxHealth, double moveSpeed,
                double baseDamage, boolean ranged, boolean armored) {
        this.id = id;
        this.ruName = ruName;
        this.maxHealth = maxHealth;
        this.moveSpeed = moveSpeed;
        this.baseDamage = baseDamage;
        this.ranged = ranged;
        this.armored = armored;
    }

    public static RaiderClass fromOrdinal(int ord) {
        RaiderClass[] vals = values();
        if (ord < 0 || ord >= vals.length) return SCOUT;
        return vals[ord];
    }
}
