package com.brawler.lasttrain.combat;

import com.brawler.lasttrain.registry.ModItems;
import net.minecraft.item.ItemStack;

public enum MeleeWeaponStyle {
    FISTS(0, "Кулаки", 6.0f, 9.5f, 4, 1.0f, false),
    KNUCKLES(1, "Кастет", 8.2f, 12.5f, 4, 1.85f, false),
    BAT(2, "Бита с гвоздями", 10.5f, 15.0f, 6, 1.65f, false),
    KNIFE(3, "Нож / Мачете", 8.8f, 13.0f, 4, 1.15f, true);

    public final int id;
    public final String ruName;
    public final float lightDmg;
    public final float heavyDmg;
    public final int cooldownTicks;
    public final float boneBreakMult;
    public final boolean causesSlashBleed;

    MeleeWeaponStyle(int id, String ruName, float lightDmg, float heavyDmg,
                     int cooldownTicks, float boneBreakMult, boolean causesSlashBleed) {
        this.id = id;
        this.ruName = ruName;
        this.lightDmg = lightDmg;
        this.heavyDmg = heavyDmg;
        this.cooldownTicks = cooldownTicks;
        this.boneBreakMult = boneBreakMult;
        this.causesSlashBleed = causesSlashBleed;
    }

    public static MeleeWeaponStyle fromStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return FISTS;
        if (stack.isOf(ModItems.SPIKED_KNUCKLES)) return KNUCKLES;
        if (stack.isOf(ModItems.SPIKED_BAT) || stack.isOf(ModItems.RIOT_BATON) || stack.isOf(ModItems.SCRAP_MAUL)) return BAT;
        if (stack.isOf(ModItems.JAGGED_MACHETE)) return KNIFE;
        return FISTS;
    }

    public static MeleeWeaponStyle byId(int id) {
        for (MeleeWeaponStyle s : values()) if (s.id == id) return s;
        return FISTS;
    }
}
