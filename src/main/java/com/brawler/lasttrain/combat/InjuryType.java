package com.brawler.lasttrain.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 32 unique injuries mapped directly to bits 0..31 of an entity's synced int injuryMask.
 */
public enum InjuryType {
    // HEAD & FACE (0..9)
    SPLIT_EYEBROW(0, HitZone.HEAD, false, "Рассечённая бровь"),
    BLACK_EYE(1, HitZone.HEAD, false, "Фингал под глазом"),
    BOTH_EYES_SWOLLEN(2, HitZone.HEAD, false, "Заплывшие глаза"),
    BROKEN_NOSE(3, HitZone.HEAD, true, "Сломанный нос"),
    SPLIT_LIP(4, HitZone.HEAD, false, "Разбитая губа"),
    KNOCKED_TEETH(5, HitZone.HEAD, true, "Выбитые зубы"),
    DISLOCATED_JAW(6, HitZone.HEAD, true, "Вывихнутая челюсть"),
    CRACKED_HELMET(7, HitZone.HEAD, false, "Трещина на маске/шлеме"),
    WALL_SLAM_SCAR(8, HitZone.HEAD, true, "Кровавый след на лбу"),
    TORN_EAR(9, HitZone.HEAD, false, "Рваное ухо"),

    // TORSO, BACK & NECK (10..17)
    SOLAR_PLEXUS_BRUISE(10, HitZone.TORSO, false, "Удар в солнечное сплетение"),
    BROKEN_RIBS(11, HitZone.TORSO, true, "Сломанные рёбра"),
    CHEST_SLASH(12, HitZone.TORSO, false, "Глубокий порез на груди"),
    SHATTERED_ARMOR(13, HitZone.TORSO, false, "Пробитая броня"),
    PIPE_BURN(14, HitZone.TORSO, false, "Ожог от горячей трубы"),
    CHOKE_MARKS(15, HitZone.TORSO, false, "Следы захвата на шее"),
    GLASS_BACK_CUTS(16, HitZone.TORSO, false, "Порезы спины от стекла"),
    INTERNAL_BLEEDING(17, HitZone.TORSO, true, "Внутреннее кровотечение"),

    // ARMS & SHOULDERS (18..24)
    BLOODY_KNUCKLES(18, HitZone.RIGHT_ARM, false, "Сбитые костяшки"),
    DISLOCATED_SHOULDER(19, HitZone.LEFT_ARM, true, "Вывихнутое плечо"),
    BROKEN_FOREARM(20, HitZone.RIGHT_ARM, true, "Перелом предплечья"),
    BICEP_HEMATOMA(21, HitZone.LEFT_ARM, false, "Гематома на бицепсе"),
    TORN_BLOODY_SLEEVE(22, HitZone.RIGHT_ARM, false, "Рваный рукав в крови"),
    BROKEN_WRIST(23, HitZone.RIGHT_ARM, true, "Сломанная кисть"),
    SCRAPED_ELBOW(24, HitZone.LEFT_ARM, false, "Отбитый локоть"),

    // LEGS & KNEES (25..31)
    DISLOCATED_KNEE(25, HitZone.LEGS, true, "Выбитое колено"),
    THIGH_HEMATOMA(26, HitZone.LEGS, false, "Гематома на бедре"),
    BROKEN_SHIN(27, HitZone.LEGS, true, "Перелом голени"),
    TORN_KNEE_PANTS(28, HitZone.LEGS, false, "Содранное колено"),
    ROAD_RASH(29, HitZone.LEGS, false, "Рана от колёс/асфальта"),
    WOOD_SPLINTERS(30, HitZone.LEGS, false, "Осколки в ноге"),
    SPRAINED_ANKLE(31, HitZone.LEGS, true, "Подвёрнутая лодыжка");

    public final int bit;
    public final HitZone zone;
    public final boolean breaksBone;
    public final String ruName;

    InjuryType(int bit, HitZone zone, boolean breaksBone, String ruName) {
        this.bit = bit;
        this.zone = zone;
        this.breaksBone = breaksBone;
        this.ruName = ruName;
    }

    public int mask() {
        return 1 << bit;
    }

    public boolean isPresent(int injuryMask) {
        return (injuryMask & mask()) != 0;
    }

    public static InjuryType pickForZone(HitZone zone, int currentMask, boolean preferBoneBreak, Random rng) {
        List<InjuryType> candidates = new ArrayList<>();
        for (InjuryType t : values()) {
            boolean matchesZone = t.zone == zone ||
                ((zone == HitZone.LEFT_ARM || zone == HitZone.RIGHT_ARM) &&
                 (t.zone == HitZone.LEFT_ARM || t.zone == HitZone.RIGHT_ARM));
            if (matchesZone && !t.isPresent(currentMask)) {
                if (!preferBoneBreak || t.breaksBone) {
                    candidates.add(t);
                }
            }
        }
        if (candidates.isEmpty()) {
            for (InjuryType t : values()) {
                if (!t.isPresent(currentMask)) candidates.add(t);
            }
        }
        if (candidates.isEmpty()) return BROKEN_NOSE;
        return candidates.get(rng.nextInt(candidates.size()));
    }

    public static int countInjuries(int mask) {
        return Integer.bitCount(mask);
    }

    public static boolean hasHeadInjury(int mask) { return (mask & 0x000003FF) != 0; }
    public static boolean hasTorsoInjury(int mask) { return (mask & 0x0003FC00) != 0; }
    public static boolean hasArmInjury(int mask) { return (mask & 0x01FC0000) != 0; }
    public static boolean hasLegInjury(int mask) { return (mask & 0xFE000000) != 0; }
    public static boolean hasArmBreak(int mask) {
        return BROKEN_FOREARM.isPresent(mask) || BROKEN_WRIST.isPresent(mask) || DISLOCATED_SHOULDER.isPresent(mask);
    }
    public static boolean hasLegBreak(int mask) {
        return DISLOCATED_KNEE.isPresent(mask) || BROKEN_SHIN.isPresent(mask) || SPRAINED_ANKLE.isPresent(mask);
    }
    public static boolean hasJawBreak(int mask) {
        return DISLOCATED_JAW.isPresent(mask) || BROKEN_NOSE.isPresent(mask);
    }
}
