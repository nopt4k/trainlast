package com.brawler.lasttrain.entity;

import com.brawler.lasttrain.combat.CombatSystem;
import com.brawler.lasttrain.combat.HitZone;
import com.brawler.lasttrain.combat.InjuryType;
import com.brawler.lasttrain.registry.ModItems;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class RaiderEntity extends HostileEntity implements GeoEntity {
    private static final TrackedData<Integer> RAIDER_CLASS = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> INJURY_MASK = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> HIT_REACTION_TICKS = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> LAST_HIT_ZONE = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> HIT_DIR_X = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> DISMEMBER_MASK = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> STAGGERED = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> DISARMED = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> DOWNED = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int staggerTicks = 0;
    private int downedTicks = 0;
    private int gunCooldown = 35;

    public RaiderEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        // NEVER drop enemy weapons (shotguns, machetes, bats, etc.) on death!
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setEquipmentDropChance(slot, 0.0f);
        }
    }

    public static DefaultAttributeContainer.Builder createRaiderAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 34.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.30)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5.5)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.15);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        this.dataTracker.startTracking(RAIDER_CLASS, 0);
        this.dataTracker.startTracking(INJURY_MASK, 0);
        this.dataTracker.startTracking(HIT_REACTION_TICKS, 0);
        this.dataTracker.startTracking(LAST_HIT_ZONE, 1);
        this.dataTracker.startTracking(HIT_DIR_X, 0.0f);
        this.dataTracker.startTracking(DISMEMBER_MASK, 0);
        this.dataTracker.startTracking(STAGGERED, false);
        this.dataTracker.startTracking(DISARMED, false);
        this.dataTracker.startTracking(DOWNED, false);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(1, new SwimGoal(this));
        this.goalSelector.add(2, new MeleeAttackGoal(this, 1.15, true));
        this.goalSelector.add(5, new WanderAroundFarGoal(this, 0.8));
        this.goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 16.0f));
        this.goalSelector.add(7, new LookAroundGoal(this));
        this.targetSelector.add(1, new RevengeGoal(this));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    public void configureClass(RaiderClass rc) {
        this.dataTracker.set(RAIDER_CLASS, rc.ordinal());
        this.setCustomName(Text.literal(rc.ruName));
        if (this.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH) != null) {
            this.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(rc.maxHealth);
            this.setHealth((float) rc.maxHealth);
        }
        if (this.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED) != null) {
            this.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(rc.moveSpeed);
        }
        if (this.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE) != null) {
            this.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(rc.baseDamage);
        }
        this.equipStack(EquipmentSlot.MAINHAND, weaponForClass(rc));
        this.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    private ItemStack weaponForClass(RaiderClass rc) {
        return switch (rc) {
            case SCOUT -> new ItemStack(ModItems.JAGGED_MACHETE);
            case BRUTE -> new ItemStack(ModItems.SPIKED_BAT);
            case KNUCKLER -> new ItemStack(ModItems.SPIKED_KNUCKLES);
            case GUNNER_SHOTGUN -> new ItemStack(ModItems.SAWED_OFF_SHOTGUN);
            case GUNNER_NAGANT -> new ItemStack(ModItems.NAGANT_REVOLVER);
            case HEAVY_TROOPER -> new ItemStack(ModItems.RIOT_BATON);
            case PYRO_MANIAC -> new ItemStack(ModItems.SCRAP_MAUL);
        };
    }

    @Nullable
    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason,
                                 @Nullable EntityData entityData, @Nullable NbtCompound entityNbt) {
        EntityData data = super.initialize(world, difficulty, spawnReason, entityData, entityNbt);
        RaiderClass[] all = RaiderClass.values();
        configureClass(all[this.random.nextInt(all.length)]);
        return data;
    }

    /**
     * Knocks the beaten raider flat onto the floor so the player can brutally execute them with [F]!
     */
    public void enterDownedState() {
        if (isDowned()) return;
        this.dataTracker.set(DOWNED, true);
        this.dataTracker.set(STAGGERED, false);
        this.downedTicks = 20 * 14; // 14 seconds bleeding on the floor before bleeding out
        this.setHealth(Math.max(1.5f, Math.min(this.getHealth(), 4.0f)));
        this.getNavigation().stop();
        this.setVelocity(Vec3d.ZERO);
        this.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY); // Destroy weapon on collapse (NO item drop!)
        this.setCustomName(Text.literal("§4§l[ДОБЕЙ — F] §c" + getRaiderClass().ruName));
        this.setCustomNameVisible(true);
        this.playSound(SoundEvents.ENTITY_PLAYER_BIG_FALL, 1.1f, 0.75f);
        if (this.getWorld() instanceof ServerWorld sw) {
            CombatSystem.placeBloodDecal(sw, this.getBlockPos());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.getWorld().isClient) {
            int hr = this.dataTracker.get(HIT_REACTION_TICKS);
            if (hr > 0) this.dataTracker.set(HIT_REACTION_TICKS, hr - 1);

            // Lying flat on the floor waiting for a brutal finisher [F]
            if (isDowned()) {
                this.getNavigation().stop();
                this.setTarget(null);
                this.setVelocity(0, this.getVelocity().y, 0);
                downedTicks--;
                if (this.age % 12 == 0 && this.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(CombatSystem.BLOOD_DUST, getX(), getY() + 0.25, getZ(), 4, 0.25, 0.08, 0.25, 0.02);
                }
                if (downedTicks <= 0) {
                    this.damage(this.getDamageSources().generic(), 100.0f);
                }
                return;
            }

            if (staggerTicks > 0) {
                staggerTicks--;
                this.getNavigation().stop();
                if (staggerTicks == 0) this.dataTracker.set(STAGGERED, false);
            }

            if (InjuryType.hasLegBreak(getInjuryMask()) && this.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED) != null) {
                double base = getRaiderClass().moveSpeed * 0.45;
                if (this.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).getBaseValue() > base) {
                    this.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(base);
                }
            }

            RaiderClass rc = getRaiderClass();
            if (rc.ranged && !isDisarmed() && !isStaggered() && getTarget() instanceof PlayerEntity target) {
                double dist = this.distanceTo(target);
                if (dist > 3.5 && dist < 22.0 && this.canSee(target)) {
                    if (--gunCooldown <= 0) {
                        fireGunAt(target, rc == RaiderClass.GUNNER_SHOTGUN);
                        gunCooldown = rc == RaiderClass.GUNNER_SHOTGUN ? 52 : 68;
                    }
                }
            }
        }
    }

    private void fireGunAt(PlayerEntity target, boolean shotgun) {
        if (!(this.getWorld() instanceof ServerWorld sw)) return;
        Vec3d start = this.getEyePos();
        Vec3d dir = target.getEyePos().subtract(start).normalize();
        float spread = InjuryType.hasJawBreak(getInjuryMask()) ? 0.25f : 0.08f;
        this.playSound(shotgun ? SoundEvents.ENTITY_GENERIC_EXPLODE : SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.9f, shotgun ? 1.5f : 1.9f);
        sw.spawnParticles(ParticleTypes.FLAME, start.x + dir.x * 0.8, start.y, start.z + dir.z * 0.8, shotgun ? 8 : 3, 0.1, 0.1, 0.1, 0.04);
        sw.spawnParticles(ParticleTypes.SMOKE, start.x + dir.x * 0.8, start.y, start.z + dir.z * 0.8, 6, 0.12, 0.12, 0.12, 0.02);

        double hitChance = shotgun ? 0.68 : 0.60;
        if (InjuryType.BOTH_EYES_SWOLLEN.isPresent(getInjuryMask())) hitChance *= 0.45;
        if (this.random.nextFloat() < hitChance - spread) {
            float dmg = shotgun ? (this.distanceTo(target) < 8.0 ? 7.0f : 3.5f) : 5.5f;
            target.damage(this.getDamageSources().mobAttack(this), dmg);
        }
    }

    public void applyLocalHit(HitZone zone, InjuryType injury, float hitDirX, boolean stagger) {
        int mask = getInjuryMask() | injury.mask();
        this.dataTracker.set(INJURY_MASK, mask);
        this.dataTracker.set(LAST_HIT_ZONE, zone.ordinal());
        this.dataTracker.set(HIT_REACTION_TICKS, 12);
        this.dataTracker.set(HIT_DIR_X, hitDirX);

        if (stagger || injury.breaksBone) {
            this.staggerTicks = Math.max(this.staggerTicks, 34);
            this.dataTracker.set(STAGGERED, true);
        }

        if (zone == HitZone.HEAD && (injury == InjuryType.CRACKED_HELMET || injury == InjuryType.WALL_SLAM_SCAR)) {
            setDismemberFlag(1); // Knock helmet off
        }

        // Breaking arm disarms the raider WITHOUT dropping the enemy weapon as an item!
        if (InjuryType.hasArmBreak(mask) && !isDisarmed()) {
            this.dataTracker.set(DISARMED, true);
            ItemStack main = this.getMainHandStack();
            if (!main.isEmpty()) {
                this.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                this.playSound(SoundEvents.ENTITY_ITEM_BREAK, 1.1f, 0.65f);
                if (this.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.CRIT, getX(), getY() + 1.2, getZ(), 10, 0.3, 0.3, 0.3, 0.15);
                }
            }
        }
    }

    public void setDismemberFlag(int bit) {
        this.dataTracker.set(DISMEMBER_MASK, getDismemberMask() | (1 << bit));
    }

    @Override
    protected void dropEquipment(DamageSource source, int lootingMultiplier, boolean allowDrops) {
        // STRICTLY PREVENT dropping enemy shotguns, machetes, bats, etc.
    }

    @Override
    protected void dropLoot(DamageSource source, boolean causedByPlayer) {
        super.dropLoot(source, causedByPlayer);
        if (causedByPlayer) {
            this.dropItem(ModItems.RAIDER_TOKEN);
            if (this.random.nextFloat() < 0.35f) {
                this.dropItem(ModItems.MED_BANDAGE);
            }
        }
    }

    public RaiderClass getRaiderClass() { return RaiderClass.fromOrdinal(this.dataTracker.get(RAIDER_CLASS)); }
    public int getInjuryMask() { return this.dataTracker.get(INJURY_MASK); }
    public int getHitReactionTicks() { return this.dataTracker.get(HIT_REACTION_TICKS); }
    public HitZone getLastHitZone() {
        int ord = this.dataTracker.get(LAST_HIT_ZONE);
        HitZone[] vals = HitZone.values();
        return (ord >= 0 && ord < vals.length) ? vals[ord] : HitZone.TORSO;
    }
    public float getHitDirX() { return this.dataTracker.get(HIT_DIR_X); }
    public int getDismemberMask() { return this.dataTracker.get(DISMEMBER_MASK); }
    public boolean isStaggered() { return this.dataTracker.get(STAGGERED); }
    public boolean isDisarmed() { return this.dataTracker.get(DISARMED); }
    public boolean isDowned() { return this.dataTracker.get(DOWNED); }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("RaiderClass", this.dataTracker.get(RAIDER_CLASS));
        nbt.putInt("InjuryMask", getInjuryMask());
        nbt.putInt("DismemberMask", getDismemberMask());
        nbt.putBoolean("Disarmed", isDisarmed());
        nbt.putBoolean("Downed", isDowned());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        this.dataTracker.set(RAIDER_CLASS, nbt.getInt("RaiderClass"));
        this.dataTracker.set(INJURY_MASK, nbt.getInt("InjuryMask"));
        this.dataTracker.set(DISMEMBER_MASK, nbt.getInt("DismemberMask"));
        this.dataTracker.set(DISARMED, nbt.getBoolean("Disarmed"));
        this.dataTracker.set(DOWNED, nbt.getBoolean("Downed"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 3, this::predicate));
    }

    private PlayState predicate(software.bernie.geckolib.core.animation.AnimationState<RaiderEntity> state) {
        if (this.isDowned()) {
            state.getController().setAnimation(RawAnimation.begin().thenLoop("downed"));
            return PlayState.CONTINUE;
        }
        if (this.isStaggered()) {
            state.getController().setAnimation(RawAnimation.begin().thenLoop("stagger"));
            return PlayState.CONTINUE;
        }
        if (this.handSwinging) {
            state.getController().setAnimation(RawAnimation.begin().thenPlay("attack"));
            return PlayState.CONTINUE;
        }
        if (state.isMoving()) {
            String walkAnim = InjuryType.hasLegBreak(getInjuryMask()) ? "limp" : "walk";
            state.getController().setAnimation(RawAnimation.begin().thenLoop(walkAnim));
            return PlayState.CONTINUE;
        }
        state.getController().setAnimation(RawAnimation.begin().thenLoop("idle"));
        return PlayState.CONTINUE;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
