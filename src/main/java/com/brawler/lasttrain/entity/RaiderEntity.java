package com.brawler.lasttrain.entity;

import com.brawler.lasttrain.combat.*;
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
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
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
    private static final String[] PLEADING_LINES = {
            "Пожалуйста, не убивай меня!",
            "Хватит! Я сдаюсь, прошу!",
            "Аааа! Не бей, пощади!",
            "Нет, нет, отпусти меня!",
            "Умоляю, не надо! Я больше не буду!",
            "Аргх... моя нога! Пожалуйста, хватит!"
    };

    private static final TrackedData<Integer> RAIDER_CLASS = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> INJURY_MASK = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> HIT_REACTION_TICKS = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> LAST_HIT_ZONE = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> HIT_DIR_X = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> DISMEMBER_MASK = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> STAGGERED = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> DISARMED = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> DOWNED = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> CHOKED = DataTracker.registerData(RaiderEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int staggerTicks = 0;
    private int downedTicks = 0;
    private int pleadCooldown = 25;
    private int bleedTicks = 0;
    private int gunCooldown = 35;

    public RaiderEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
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
        this.dataTracker.startTracking(CHOKED, false);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(1, new SwimGoal(this));
        this.goalSelector.add(2, new MeleeAttackGoal(this, 1.15, true) {
            @Override public boolean canStart() { return !isDowned() && !isChoked() && super.canStart(); }
            @Override public boolean shouldContinue() { return !isDowned() && !isChoked() && super.shouldContinue(); }
        });
        this.goalSelector.add(5, new WanderAroundFarGoal(this, 0.8) {
            @Override public boolean canStart() { return !isDowned() && !isChoked() && super.canStart(); }
        });
        this.goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 16.0f));
        this.goalSelector.add(7, new LookAroundGoal(this));
        this.targetSelector.add(1, new RevengeGoal(this));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    /**
     * Downed or choked raiders can NEVER deal damage or attack the player!
     */
    @Override
    public boolean tryAttack(Entity target) {
        if (isDowned() || isChoked() || isStaggered()) return false;
        return super.tryAttack(target);
    }

    /**
     * Right-clicking directly on a downed enemy IMMEDIATELY executes a brutal finisher!
     */
    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (!this.getWorld().isClient && hand == Hand.MAIN_HAND && player instanceof ServerPlayerEntity sp) {
            if (this.isDowned() && !FinisherSystem.isInFinisher(sp)) {
                FinisherSystem.startFinisher(sp, this, null);
                return ActionResult.SUCCESS;
            }
        }
        return super.interactMob(player, hand);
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

    public void enterDownedState() {
        if (isDowned()) return;
        this.dataTracker.set(DOWNED, true);
        this.dataTracker.set(STAGGERED, false);
        this.dataTracker.set(CHOKED, false);
        this.downedTicks = 20 * 20; // 20 seconds crawling away & begging before bleeding out
        this.pleadCooldown = 10;
        this.setHealth(Math.max(2.0f, Math.min(this.getHealth(), 5.0f)));
        this.getNavigation().stop();
        this.setTarget(null);
        this.setAttacking(false);
        this.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.setCustomName(Text.literal("§4§l[ДОБЕЙ: X / ПКМ] §f«Не убивай меня!»"));
        this.setCustomNameVisible(true);
        this.playSound(SoundEvents.ENTITY_PLAYER_BIG_FALL, 1.1f, 0.75f);
        if (this.getWorld() instanceof ServerWorld sw) {
            VoiceSoundEffects.playAgonyScream(sw, this);
            CombatSystem.placeBloodDecal(sw, this.getBlockPos());
        }
    }

    public void applySlashBleed(int ticks) {
        this.bleedTicks = Math.max(this.bleedTicks, ticks);
    }

    public void setChoked(boolean choked) {
        this.dataTracker.set(CHOKED, choked);
        if (choked) {
            this.getNavigation().stop();
            this.setTarget(null);
            this.setAttacking(false);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.getWorld().isClient) {
            int hr = this.dataTracker.get(HIT_REACTION_TICKS);
            if (hr > 0) this.dataTracker.set(HIT_REACTION_TICKS, hr - 1);

            // Continuous arterial bleeding from knife wounds / severe fractures!
            if (bleedTicks > 0) {
                bleedTicks--;
                if (this.age % 6 == 0 && this.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(CombatSystem.BLOOD_DUST, getX(), getY() + (isDowned() ? 0.3 : 1.1), getZ(), 5, 0.18, 0.18, 0.18, 0.03);
                    if (bleedTicks % 24 == 0 && !isDowned()) {
                        this.damage(this.getDamageSources().generic(), 1.0f);
                    }
                }
            } else if (InjuryType.countInjuries(getInjuryMask()) >= 2 && this.age % 16 == 0 && this.getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(CombatSystem.BLOOD_DUST, getX(), getY() + (isDowned() ? 0.25 : 1.0), getZ(), 2, 0.15, 0.15, 0.15, 0.01);
            }

            if (isChoked()) {
                this.getNavigation().stop();
                this.setTarget(null);
                this.setAttacking(false);
                return;
            }

            // DOWNED BEHAVIOR: Never attacks! Crawls backward away from nearest player in terror,
            // leaves a blood trail, whimpers, and pleads for mercy!
            if (isDowned()) {
                this.getNavigation().stop();
                this.setTarget(null);
                this.setAttacking(false);
                downedTicks--;

                PlayerEntity nearest = this.getWorld().getClosestPlayer(this, 18.0);
                if (nearest != null) {
                    // Face the player in terror while crawling BACKWARD away from them!
                    double dx = nearest.getX() - this.getX();
                    double dz = nearest.getZ() - this.getZ();
                    float yawToPlayer = (float) (MathHelper.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
                    this.setYaw(yawToPlayer);
                    this.bodyYaw = yawToPlayer;
                    this.headYaw = yawToPlayer;

                    double dist = Math.sqrt(dx * dx + dz * dz);
                    if (dist > 0.4 && dist < 11.0) {
                        double backX = -(dx / dist) * 0.055;
                        double backZ = -(dz / dist) * 0.055;
                        this.setVelocity(backX, this.getVelocity().y, backZ);
                        this.velocityModified = true;
                    }
                }

                // Leave crawling blood trail & beg for mercy!
                if (this.getWorld() instanceof ServerWorld sw) {
                    if (this.age % 10 == 0) {
                        sw.spawnParticles(CombatSystem.BLOOD_DUST, getX(), getY() + 0.2, getZ(), 4, 0.22, 0.06, 0.22, 0.02);
                    }
                    if (this.age % 28 == 0) {
                        CombatSystem.placeBloodDecal(sw, this.getBlockPos());
                    }
                    if (--pleadCooldown <= 0) {
                        pleadCooldown = 55 + this.random.nextInt(35);
                        String plea = PLEADING_LINES[this.random.nextInt(PLEADING_LINES.length)];
                        this.setCustomName(Text.literal("§4[X / ПКМ] §f«" + plea + "»"));
                        VoiceSoundEffects.playPleadWhimper(sw, this);
                        if (nearest instanceof ServerPlayerEntity sp && this.distanceTo(sp) < 9.0) {
                            sp.sendMessage(Text.literal("§7[Раненый] §f«" + plea + "» §4(Нажми [X] или [ПКМ] чтобы добить)"), true);
                        }
                    }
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

        if (!isDowned() && (stagger || injury.breaksBone)) {
            this.staggerTicks = Math.max(this.staggerTicks, 34);
            this.dataTracker.set(STAGGERED, true);
        }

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
        // NEVER drop enemy guns (shotguns/nagants)!
    }

    @Override
    protected void dropLoot(DamageSource source, boolean causedByPlayer) {
        super.dropLoot(source, causedByPlayer);
        if (causedByPlayer) {
            this.dropItem(ModItems.RAIDER_TOKEN);
            if (this.random.nextFloat() < 0.35f) this.dropItem(ModItems.MED_BANDAGE);
            // Small chance (18%) for melee raiders to drop usable melee weapon (knuckles/bat/knife) — NEVER guns!
            if (this.random.nextFloat() < 0.18f) {
                RaiderClass rc = getRaiderClass();
                if (rc == RaiderClass.KNUCKLER) this.dropItem(ModItems.SPIKED_KNUCKLES);
                else if (rc == RaiderClass.BRUTE) this.dropItem(ModItems.SPIKED_BAT);
                else if (rc == RaiderClass.SCOUT) this.dropItem(ModItems.JAGGED_MACHETE);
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
    public boolean isChoked() { return this.dataTracker.get(CHOKED); }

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
        if (this.isChoked()) {
            state.getController().setAnimation(RawAnimation.begin().thenLoop("choked"));
            return PlayState.CONTINUE;
        }
        if (this.isDowned()) {
            state.getController().setAnimation(RawAnimation.begin().thenLoop("downed_crawl"));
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
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
