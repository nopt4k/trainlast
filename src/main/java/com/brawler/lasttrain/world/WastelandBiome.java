package com.brawler.lasttrain.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;

public enum WastelandBiome {
    SCORCHED_DESERT("desert", "Выжженная пустыня", Blocks.RED_SAND.getDefaultState(), Blocks.RED_SANDSTONE.getDefaultState()),
    ROCKY_CANYON("canyon", "Красный каньон", Blocks.TERRACOTTA.getDefaultState(), Blocks.ORANGE_TERRACOTTA.getDefaultState()),
    TOXIC_INDUSTRIAL("toxic", "Ядовитая промзона", Blocks.MUD.getDefaultState(), Blocks.MOSS_BLOCK.getDefaultState()),
    NUCLEAR_WINTER("winter", "Ядерная зима", Blocks.SNOW_BLOCK.getDefaultState(), Blocks.PACKED_ICE.getDefaultState()),
    DEAD_CITY("city", "Руины мёртвого города", Blocks.CRACKED_STONE_BRICKS.getDefaultState(), Blocks.DEEPSLATE.getDefaultState());

    public final String id;
    public final String ruName;
    public final BlockState groundPrimary;
    public final BlockState groundSecondary;

    WastelandBiome(String id, String ruName, BlockState groundPrimary, BlockState groundSecondary) {
        this.id = id;
        this.ruName = ruName;
        this.groundPrimary = groundPrimary;
        this.groundSecondary = groundSecondary;
    }

    public WastelandBiome next() {
        WastelandBiome[] vals = values();
        return vals[(this.ordinal() + 1) % vals.length];
    }

    public static WastelandBiome byId(String id) {
        for (WastelandBiome b : values()) if (b.id.equalsIgnoreCase(id)) return b;
        return SCORCHED_DESERT;
    }

    public static WastelandBiome fromOrdinal(int ord) {
        WastelandBiome[] v = values();
        return (ord >= 0 && ord < v.length) ? v[ord] : SCORCHED_DESERT;
    }
}
