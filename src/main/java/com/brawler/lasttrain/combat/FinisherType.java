package com.brawler.lasttrain.combat;

public enum FinisherType {
    GROUND_POUND(false, false, 44, "Добивание на земле: серия в лицо", InjuryType.KNOCKED_TEETH),
    UPPERCUT_LAUNCH(false, false, 32, "Двойной апперкот со сломом челюсти", InjuryType.DISLOCATED_JAW),
    CLINCH_KNEE_BARRAGE(false, false, 38, "Захват и серия коленей в лицо", InjuryType.BROKEN_NOSE),
    NECK_SNAP_SLAM(false, false, 36, "Бросок через плечо с хрустом шеи", InjuryType.CHOKE_MARKS),
    BRUTAL_HOOK_COMBO(false, false, 38, "Тройной хук с выбиванием зубов", InjuryType.SPLIT_EYEBROW),
    CURB_STOMP(false, false, 42, "Добивание пяткой в голову", InjuryType.WALL_SLAM_SCAR),

    ENV_WALL_SLAM(true, false, 40, "Проламывание головы о стену вагона", InjuryType.WALL_SLAM_SCAR),
    ENV_WINDOW_THROW(true, false, 34, "Выброс через окно под колёса", InjuryType.GLASS_BACK_CUTS),
    ENV_BARREL_BURN(true, false, 42, "Удар лицом об горящую бочку", InjuryType.PIPE_BURN),
    ENV_CRATE_SMASH(true, false, 38, "Разбивание ящика головой врага", InjuryType.WOOD_SPLINTERS),

    VEH_BIKE_KICKOFF(false, true, 28, "Снос байкера ногой в прыжке", InjuryType.ROAD_RASH),
    VEH_CAR_EXTRACTION(false, true, 34, "Пробитие стекла и срыв водителя", InjuryType.GLASS_BACK_CUTS);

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
