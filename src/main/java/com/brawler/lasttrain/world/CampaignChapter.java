package com.brawler.lasttrain.world;

public enum CampaignChapter {
    ACT1_DEPOT_ESCAPE(1, 1, "Акт I — Перегон 1: Ржавая пустошь", "Остановка: Заброшенная заправка", 22 * 60 * 20, "intro_driver", "stop_gas_station", false),
    ACT1_BIKER_RUN(2, 1, "Акт I — Перегон 2: Погоня байкеров", "Остановка: Развалины элеватора", 24 * 60 * 20, "act1_bikers", "stop_elevator", false),
    ACT2_MARAUDER_CANYON(3, 2, "Акт II — Перегон 3: Каньон мародёров", "Остановка: Туннельный лагерь", 24 * 60 * 20, "act2_canyon", "stop_tunnel_camp", false),
    ACT2_UNDERGROUND_LINE(4, 2, "Акт II — Перегон 4: Тёмные туннели", "Остановка: Подземное депо", 24 * 60 * 20, "act2_tunnels", "stop_depot", false),
    ACT2_RIFT_BRIDGE(5, 2, "Акт II — Перегон 5: Мост через разлом", "Остановка: Предмостовой лагерь", 24 * 60 * 20, "act2_butcher", "stop_bridge", false),
    ACT3_DEAD_HIGHWAY(6, 3, "Акт III — Перегон 6: Мёртвое шоссе", "Остановка: Аванпост у вокзала", 25 * 60 * 20, "act3_highway", "stop_outpost", false),
    ACT3_RUINED_CITY(7, 3, "Акт III — Перегон 7: Руины мёртвого города", "Приближение к Последней Станции", 25 * 60 * 20, "act3_city", "stop_final_approach", false),
    ACT3_FINAL_STATION(8, 3, "ФИНАЛ — ПОСЛЕДНЯЯ СТАНЦИЯ", "Главный босс: Надзиратель", 15 * 60 * 20, "boss_intro", "finale_epilogue", true);

    public final int index;
    public final int act;
    public final String title;
    public final String nextStopName;
    public final int durationTicks;
    public final String startDialogue;
    public final String stopDialogue;
    public final boolean isFinalStation;

    CampaignChapter(int index, int act, String title, String nextStopName, int durationTicks,
                    String startDialogue, String stopDialogue, boolean isFinalStation) {
        this.index = index;
        this.act = act;
        this.title = title;
        this.nextStopName = nextStopName;
        this.durationTicks = durationTicks;
        this.startDialogue = startDialogue;
        this.stopDialogue = stopDialogue;
        this.isFinalStation = isFinalStation;
    }

    public CampaignChapter next() {
        CampaignChapter[] vals = values();
        return (this.ordinal() + 1 < vals.length) ? vals[this.ordinal() + 1] : this;
    }

    public static CampaignChapter byNumber(int num) {
        for (CampaignChapter c : values()) if (c.index == num) return c;
        return ACT1_DEPOT_ESCAPE;
    }
}
