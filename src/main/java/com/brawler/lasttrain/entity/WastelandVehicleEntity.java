package com.brawler.lasttrain.entity;

import com.brawler.lasttrain.registry.ModEntities;
import com.brawler.lasttrain.world.TrainWorldManager;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class WastelandVehicleEntity extends PathAwareEntity implements GeoEntity {
    public enum VehicleType {
        DIRT_BIKE("dirt_bike", "Кроссовый байк «Скат»", true, 48.0),
        SIDECAR_CHOPPER("sidecar_chopper", "Чоппер с коляской", true, 65.0),
        HEAVY_TRIKE("heavy_trike", "Тяжёлый трайк", true, 85.0),
        RUSTY_BUGGY("rusty_buggy", "Ржавый багги", false, 80.0),
        INTERCEPTOR_CAR("interceptor_car", "Маслкар-перехватчик", false, 100.0),
        ARMORED_PICKUP("armored_pickup", "Бронированный пикап", false, 125.0);

        public final String id;
        public final String ruName;
        public final boolean isBike;
        public final double maxHp;

        VehicleType(String id, String ruName, boolean isBike, double maxHp) {
            this.id = id;
            this.ruName = ruName;
            this.isBike = isBike;
            this.maxHp = maxHp;
        }

        public static VehicleType fromOrdinal(int ord) {
            VehicleType[] v = values();
            return (ord >= 0 && ord < v.length) ? v[ord] : DIRT_BIKE;
        }

        public static VehicleType byId(String id) {
            for (VehicleType t : values()) if (t.id.equalsIgnoreCase(id)) return t;
            return DIRT_BIKE;
        }
    }

    private static final TrackedData<Integer> VEHICLE_TYPE = DataTracker.registerData(WastelandVehicleEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> CRASHING = DataTracker.registerData(WastelandVehicleEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Float> WHEEL_SPIN = DataTracker.registerData(WastelandVehicleEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Boolean> BEING_HIJACKED = DataTracker.registerData(WastelandVehicleEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int crashTicks = 0;
    private int boardCooldown = 105;
    private double targetZOffset = 0.0;

    public WastelandVehicleEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        this.targetZOffset = (this.random.nextDouble() - 0.5) * 20.0;
    }

    public static DefaultAttributeContainer.Builder createVehicleAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 85.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.35)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.95);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        this.dataTracker.startTracking(VEHICLE_TYPE, 0);
        this.dataTracker.startTracking(CRASHING, false);
        this.dataTracker.startTracking(WHEEL_SPIN, 0.0f);
        this.dataTracker.startTracking(BEING_HIJACKED, false);
    }

    public void configure(VehicleType vt) {
        this.dataTracker.set(VEHICLE_TYPE, vt.ordinal());
        this.setCustomName(Text.literal(vt.ruName));
        if (this.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH) != null) {
            this.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(vt.maxHp);
            this.setHealth((float) vt.maxHp);
        }
    }

    public VehicleType getVehicleType() { return VehicleType.fromOrdinal(this.dataTracker.get(VEHICLE_TYPE)); }
    public boolean isCrashing() { return this.dataTracker.get(CRASHING); }
    public float getWheelSpin() { return this.dataTracker.get(WHEEL_SPIN); }
    public boolean isBeingHijacked() { return this.dataTracker.get(BEING_HIJACKED); }
    public void setBeingHijacked(boolean val) { this.dataTracker.set(BEING_HIJACKED, val); }

    public void triggerHijackCrash(PlayerEntity hijacker) {
        if (isCrashing()) return;
        this.dataTracker.set(BEING_HIJACKED, false);
        this.dataTracker.set(CRASHING, true);
        this.crashTicks = 34;
        if (!this.getWorld().isClient && this.getWorld() instanceof ServerWorld sw) {
            this.playSound(SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, 1.3f, 0.6f);
            sw.spawnParticles(ParticleTypes.FLAME, getX(), getY() + 1.2, getZ(), 24, 0.6, 0.5, 0.6, 0.09);
            sw.spawnParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.5, getZ(), 18, 0.7, 0.5, 0.7, 0.06);
            this.setVelocity(new Vec3d((getX() >= 0 ? 0.60 : -0.60), 0.38, -1.25));
            this.velocityModified = true;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.getWorld().isClient) {
            this.dataTracker.set(WHEEL_SPIN, (getWheelSpin() + 36.0f) % 360.0f);

            if (isCrashing()) {
                crashTicks--;
                if (this.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.FLAME, getX(), getY() + 1.0, getZ(), 6, 0.35, 0.35, 0.35, 0.05);
                    sw.spawnParticles(ParticleTypes.SMOKE, getX(), getY() + 1.2, getZ(), 6, 0.35, 0.35, 0.35, 0.04);
                }
                if (crashTicks <= 0) {
                    this.playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 1.3f, 0.85f);
                    if (this.getWorld() instanceof ServerWorld sw) {
                        sw.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.0, getZ(), 1, 0, 0, 0, 0);
                    }
                    this.discard();
                }
                return;
            }

            PlayerEntity nearest = this.getWorld().getClosestPlayer(this, 68.0);
            if (nearest != null) {
                // Clamp Z strictly alongside the train (-46..+44) so vehicles NEVER drift onto the rails in front/back!
                double minZ = TrainWorldManager.TRAIN_ORIGIN.getZ() - 46.0;
                double maxZ = TrainWorldManager.TRAIN_ORIGIN.getZ() + 44.0;
                double desiredZ = MathHelper.clamp(nearest.getZ() + targetZOffset, minZ, maxZ);
                double dz = desiredZ - this.getZ();
                double vz = Math.max(-0.28, Math.min(0.28, dz * 0.09));

                double laneX = (this.getX() >= 0) ? 9.5 : -9.5;
                // Swerve slightly when being hijacked!
                if (isBeingHijacked()) {
                    laneX += Math.sin(this.age * 0.45) * 1.15;
                }
                double vx = Math.max(-0.22, Math.min(0.22, (laneX - this.getX()) * 0.14));
                this.setVelocity(vx, this.getVelocity().y, vz);
                this.setYaw(0.0f);
                this.bodyYaw = 0.0f;

                if (this.age % 3 == 0 && this.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.7, getZ() - 2.0, 1, 0.1, 0.1, 0.12, 0.01);
                }

                // Launch raiders strictly onto the train deck (not onto the empty tracks!)
                if (!isBeingHijacked() && --boardCooldown <= 0 && this.distanceTo(nearest) < 26.0) {
                    boardCooldown = 145 + this.random.nextInt(80);
                    launchRaiderOntoTrain(nearest);
                }
            }
        }
    }

    private void launchRaiderOntoTrain(PlayerEntity target) {
        if (!(this.getWorld() instanceof ServerWorld sw)) return;
        RaiderEntity raider = ModEntities.RAIDER.create(sw);
        if (raider == null) return;

        // Place right onto the train deck/roof near player's Z (strictly within train bounds!)
        double minZ = TrainWorldManager.TRAIN_ORIGIN.getZ() - 48.0;
        double maxZ = TrainWorldManager.TRAIN_ORIGIN.getZ() + 38.0;
        double landZ = MathHelper.clamp(target.getZ() + (this.random.nextDouble() - 0.5) * 8.0, minZ, maxZ);
        boolean isFlatbed = landZ <= TrainWorldManager.TRAIN_ORIGIN.getZ() - 36.0;
        double landY = TrainWorldManager.TRAIN_ORIGIN.getY() + (isFlatbed ? 2.4 : 7.3); // Open flatbed OR car roof!

        raider.refreshPositionAndAngles(this.getX(), this.getY() + 2.2, this.getZ(), 0, 0);
        RaiderClass[] pool = getVehicleType().isBike
                ? new RaiderClass[]{RaiderClass.SCOUT, RaiderClass.KNUCKLER, RaiderClass.GUNNER_SHOTGUN}
                : new RaiderClass[]{RaiderClass.BRUTE, RaiderClass.HEAVY_TROOPER, RaiderClass.GUNNER_NAGANT, RaiderClass.PYRO_MANIAC};
        raider.configureClass(pool[this.random.nextInt(pool.length)]);

        // Crisp arc straight onto the deck/roof so they never fall short onto the rails
        Vec3d aim = new Vec3d(TrainWorldManager.TRAIN_ORIGIN.getX(), landY, landZ);
        Vec3d delta = aim.subtract(this.getPos());
        raider.setVelocity(delta.x * 0.13, 0.85, delta.z * 0.08);
        sw.spawnEntity(raider);
        this.playSound(SoundEvents.ENTITY_GOAT_LONG_JUMP, 1.0f, 0.8f);
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("VehicleType", this.dataTracker.get(VEHICLE_TYPE));
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        this.dataTracker.set(VEHICLE_TYPE, nbt.getInt("VehicleType"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "veh_ctrl", 2, state -> {
            state.getController().setAnimation(RawAnimation.begin().thenLoop(isCrashing() ? "crash" : "drive"));
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
