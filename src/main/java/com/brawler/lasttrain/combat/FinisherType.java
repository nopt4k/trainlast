package com.brawler.lasttrain.combat;

public enum FinisherType {
    GROUND_POUND(false, false, 46, "Сел сверху: серия добивающих в лицо", InjuryType.KNOCKED_TEETH),
    UPPERCUT_LAUNCH(false, false, 34, "Двойной апперкот с открытым переломом челюсти", InjuryType.DISLOCATED_JAW),
    CLINCH_KNEE_BARRAGE(false, false, 40, "Захват и серия коленей в лицо", InjuryType.BROKEN_NOSE),
    NECK_SNAP_SLAM(false, false, 38, "Добивание с выворачиванием шеи", InjuryType.CHOKE_MARKS),
    BRUTAL_HOOK_COMBO(false, false, 40, "Тройной хук по лежачему врагу", InjuryType.SPLIT_EYEBROW),
    CURB_STOMP(false, false, 44, "Добивание пяткой в череп лежачего", InjuryType.WALL_SLAM_SCAR),

    ENV_WALL_SLAM(true, false, 42, "Проламывание головы о стену вагона", InjuryType.WALL_SLAM_SCAR),
    ENV_WINDOW_THROW(true, false, 36, "Выброс через окно под колёса", InjuryType.GLASS_BACK_CUTS),
    ENV_BARREL_BURN(true, false, 42, "Впечатал лицом в горящую бочку", InjuryType.PIPE_BURN),
    ENV_CRATE_SMASH(true, false, 38, "Разбил ящик головой врага", InjuryType.WOOD_SPLINTERS),

    VEH_BIKE_KICKOFF(false, true, 28, "Снос байкера на полном ходу", InjuryType.ROAD_RASH),
    VEH_CAR_EXTRACTION(false, true, 34, "Пробитие лобового и расправа над водителем", InjuryType.GLASS_BACK_CUTS);

    public final boolean environment;
    public final boolean vehicle;
    public final int durationTicks;
    public final String ruLabel;
    public final InjuryType signatureInjury;

    FinisherType(boolean environment, boolean vehicle, int durationTicks, String ruLabel, InjuryType signatureInjury) {
        this.environment = environment;
        this.vehicle = vehicle;
        this.durationTicks = durationTicks;
        this.ruLabel = ruLabel;
        this.signatureInjury = signatureInjury;
    }
}
