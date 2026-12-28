package com.brawler.lasttrain.registry;

import com.brawler.lasttrain.LastTrainMod;
import com.brawler.lasttrain.entity.*;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModEntities {
    public static final EntityType<RaiderEntity> RAIDER = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier(LastTrainMod.MOD_ID, "raider"),
            FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, RaiderEntity::new)
                    .dimensions(EntityDimensions.fixed(0.75f, 1.98f))
                    .build()
    );

    public static final EntityType<StationBossEntity> STATION_BOSS = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier(LastTrainMod.MOD_ID, "station_boss"),
            FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, StationBossEntity::new)
                    .dimensions(EntityDimensions.fixed(1.1f, 2.4f))
                    .build()
    );

    // MUCH BIGGER hitboxes for Wasteland Bikes & Cars!
    public static final EntityType<WastelandVehicleEntity> WASTELAND_VEHICLE = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier(LastTrainMod.MOD_ID, "wasteland_vehicle"),
            FabricEntityTypeBuilder.create(SpawnGroup.MISC, WastelandVehicleEntity::new)
                    .dimensions(EntityDimensions.fixed(2.9f, 2.2f))
                    .build()
    );

    public static final EntityType<StoryNpcEntity> STORY_NPC = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier(LastTrainMod.MOD_ID, "story_npc"),
            FabricEntityTypeBuilder.create(SpawnGroup.CREATURE, StoryNpcEntity::new)
                    .dimensions(EntityDimensions.fixed(0.75f, 1.98f))
                    .build()
    );

    public static void init() {
        FabricDefaultAttributeRegistry.register(RAIDER, RaiderEntity.createRaiderAttributes());
        FabricDefaultAttributeRegistry.register(STATION_BOSS, StationBossEntity.createBossAttributes());
        FabricDefaultAttributeRegistry.register(WASTELAND_VEHICLE, WastelandVehicleEntity.createVehicleAttributes());
        FabricDefaultAttributeRegistry.register(STORY_NPC, StoryNpcEntity.createNpcAttributes());
    }
}
