package com.brawler.lasttrain.combat;

/**
 * 21 Brutal Finishers across Bare Hands, Environment, Brass Knuckles, Spiked Bat, Knife & Chokehold!
 */
public enum FinisherType {
    // 6 Bare-Hand Finishers
    GROUND_POUND(MeleeWeaponStyle.FISTS, false, true, 42, "Сел сверху: забил кулаками до смерти", InjuryType.KNOCKED_TEETH),
    UPPERCUT_LAUNCH(MeleeWeaponStyle.FISTS, false, false, 32, "Двойной апперкот с открытым переломом челюсти", InjuryType.DISLOCATED_JAW),
    CLINCH_KNEE_BARRAGE(MeleeWeaponStyle.FISTS, false, false, 38, "Захват головы и серия коленей в лицо", InjuryType.BROKEN_NOSE),
    SPINE_SLAM(MeleeWeaponStyle.FISTS, false, false, 36, "Бросок через плечо с хрустом позвоночника", InjuryType.BROKEN_RIBS),
    BRUTAL_HOOK_COMBO(MeleeWeaponStyle.FISTS, false, true, 38, "Тройной хук по лежачему врагу", InjuryType.SPLIT_EYEBROW),
    CURB_STOMP(MeleeWeaponStyle.FISTS, false, true, 40, "Добивание пяткой в череп лежачего", InjuryType.WALL_SLAM_SCAR),

    // 4 Environment Finishers
    ENV_WALL_SLAM(MeleeWeaponStyle.FISTS, true, false, 40, "Проламывание головы о стену вагона", InjuryType.WALL_SLAM_SCAR),
    ENV_WINDOW_THROW(MeleeWeaponStyle.FISTS, true, false, 34, "Выброс через разбитое окно под колёса", InjuryType.GLASS_BACK_CUTS),
    ENV_BARREL_BURN(MeleeWeaponStyle.FISTS, true, false, 40, "Впечатал лицом в горящую бочку", InjuryType.PIPE_BURN),
    ENV_CRATE_SMASH(MeleeWeaponStyle.FISTS, true, false, 36, "Разбил ящик головой врага", InjuryType.WOOD_SPLINTERS),

    // 3 Brass/Spiked Knuckles Finishers
    KNUCKLE_SKULL_CRUSH(MeleeWeaponStyle.KNUCKLES, false, true, 42, "[КАСТЕТ] Пробил череп серией кастетом", InjuryType.WALL_SLAM_SCAR),
    KNUCKLE_RIB_SHATTER(MeleeWeaponStyle.KNUCKLES, false, false, 38, "[КАСТЕТ] Переломал грудную клетку кастетом", InjuryType.BROKEN_RIBS),
    KNUCKLE_JAW_RIP(MeleeWeaponStyle.KNUCKLES, false, false, 34, "[КАСТЕТ] Снёс челюсть шипованным апперкотом", InjuryType.DISLOCATED_JAW),

    // 3 Spiked Bat Finishers
    BAT_HOME_RUN(MeleeWeaponStyle.BAT, false, false, 34, "[БИТА] Хоумран битой с гвоздями прямо в челюсть!", InjuryType.DISLOCATED_JAW),
    BAT_SKULL_CAVE(MeleeWeaponStyle.BAT, false, true, 42, "[БИТА] Добил лежачего тремя ударами битой по голове", InjuryType.WALL_SLAM_SCAR),
    BAT_KNEECAP_EXECUTION(MeleeWeaponStyle.BAT, false, false, 40, "[БИТА] Перебил колени и впечатал биту в затылок", InjuryType.BROKEN_SHIN),

    // 3 Knife / Machete Finishers
    KNIFE_THROAT_SLIT(MeleeWeaponStyle.KNIFE, false, false, 34, "[НОЖ] Захват сзади и перерезание горла", InjuryType.CHOKE_MARKS),
    KNIFE_FRENZY_STABS(MeleeWeaponStyle.KNIFE, false, true, 44, "[НОЖ] Серия жестоких ударов ножом в грудь лежачему", InjuryType.CHEST_SLASH),
    KNIFE_SKULL_IMPALE(MeleeWeaponStyle.KNIFE, false, true, 38, "[НОЖ] Воткнул клинок прямо в череп", InjuryType.WALL_SLAM_SCAR),

    // 2 Chokehold Grapple Finishers
    GRAPPLE_STRANGLE(MeleeWeaponStyle.FISTS, false, false, 40, "[ЗАХВАТ] Задушил голыми руками", InjuryType.CHOKE_MARKS),
    GRAPPLE_NECK_SNAP(MeleeWeaponStyle.FISTS, false, false, 24, "[ЗАХВАТ] Резко свернул шею на 180°!", InjuryType.CHOKE_MARKS);

    public final MeleeWeaponStyle weaponStyle;
    public final boolean environment;
    public final boolean groundFinisher;
    public final int durationTicks;
    public final String ruLabel;
    public final InjuryType signatureInjury;

    FinisherType(MeleeWeaponStyle weaponStyle, boolean environment, boolean groundFinisher,
                 int durationTicks, String ruLabel, InjuryType signatureInjury) {
        this.weaponStyle = weaponStyle;
        this.environment = environment;
        this.groundFinisher = groundFinisher;
        this.durationTicks = durationTicks;
        this.ruLabel = ruLabel;
        this.signatureInjury = signatureInjury;
    }
}
