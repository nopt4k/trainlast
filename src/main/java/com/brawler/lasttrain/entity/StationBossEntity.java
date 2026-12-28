package com.brawler.lasttrain.entity;

import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModItems;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.world.World;

public class StationBossEntity extends RaiderEntity {
    public enum BossKind {
        BIKER_CHIEF("Главарь байкеров", 140.0, BossBar.Color.YELLOW),
        THE_BUTCHER("Мясник", 200.0, BossBar.Color.RED),
        IRON_WARDEN("Надзиратель Последней Станции", 320.0, BossBar.Color.PURPLE);

        public final String ruName;
        public final double maxHp;
        public final BossBar.Color color;

        BossKind(String ruName, double maxHp, BossBar.Color color) {
            this.ruName = ruName;
            this.maxHp = maxHp;
            this.color = color;
        }
    }

    private static final TrackedData<Integer> BOSS_KIND = DataTracker.registerData(StationBossEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> PHASE = DataTracker.registerData(StationBossEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private final ServerBossBar bossBar = new ServerBossBar(Text.literal("Босс"), BossBar.Color.RED, BossBar.Style.NOTCHED_10);

    public StationBossEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createBossAttributes() {
        return RaiderEntity.createRaiderAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 280.0)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 9.5)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.55)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.31);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        this.dataTracker.startTracking(BOSS_KIND, BossKind.IRON_WARDEN.ordinal());
        this.dataTracker.startTracking(PHASE, 1);
    }

    public void setupBoss(BossKind kind) {
        this.dataTracker.set(BOSS_KIND, kind.ordinal());
        this.setCustomName(Text.literal(kind.ruName));
        this.bossBar.setName(Text.literal(kind.ruName));
        this.bossBar.setColor(kind.color);
        if (this.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH) != null) {
            this.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(kind.maxHp);
            this.setHealth((float) kind.maxHp);
        }
        if (kind == BossKind.BIKER_CHIEF) {
            this.equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SPIKED_BAT));
        } else {
            this.equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SCRAP_MAUL));
        }
    }

    public BossKind getBossKind() {
        int i = this.dataTracker.get(BOSS_KIND);
        BossKind[] vals = BossKind.values();
        return (i >= 0 && i < vals.length) ? vals[i] : BossKind.IRON_WARDEN;
    }

    public int getPhase() {
        return this.dataTracker.get(PHASE);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.getWorld().isClient) {
            this.bossBar.setPercent(this.getHealth() / this.getMaxHealth());
            // Phase 2 transition at 50% HP: drops weapon and fights pure bare-knuckle!
            if (getPhase() == 1 && this.getHealth() <= this.getMaxHealth() * 0.5f) {
                this.dataTracker.set(PHASE, 2);
                this.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                this.playSound(SoundEvents.ENTITY_WITHER_SPAWN, 1.0f, 0.8f);
                if (this.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED) != null) {
                    this.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(0.36);
                }
                for (ServerPlayerEntity p : this.bossBar.getPlayers()) {
                    ModPackets.sendDialogue(p, getBossKind() == BossKind.IRON_WARDEN ? "boss_phase2" : "miniboss_phase2");
                }
            }
        }
    }

    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        this.bossBar.addPlayer(player);
    }

    @Override
    public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    public void onDeath(DamageSource damageSource) {
        super.onDeath(damageSource);
        if (!this.getWorld().isClient) {
            this.bossBar.clearPlayers();
            if (getBossKind() == BossKind.IRON_WARDEN) {
                for (var p : this.getWorld().getPlayers()) {
                    if (p instanceof ServerPlayerEntity sp) {
                        ModPackets.sendDialogue(sp, "finale_epilogue");
                    }
                }
            }
        }
    }
}
