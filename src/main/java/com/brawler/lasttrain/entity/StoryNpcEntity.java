package com.brawler.lasttrain.entity;

import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModItems;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class StoryNpcEntity extends PathAwareEntity implements GeoEntity {
    public enum NpcRole {
        TRADER("npc_trader", "Торговец в маске", "trader_greeting"),
        WITNESS("npc_witness", "Свидетель", "witness_vision_1"),
        OLD_MAN("npc_oldman", "Машинист «Старик»", "intro_driver");

        public final String texId;
        public final String ruName;
        public final String dialogueId;

        NpcRole(String texId, String ruName, String dialogueId) {
            this.texId = texId; this.ruName = ruName; this.dialogueId = dialogueId;
        }
    }

    private static final TrackedData<Integer> ROLE = DataTracker.registerData(StoryNpcEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public StoryNpcEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        this.setInvulnerable(true);
    }

    public static DefaultAttributeContainer.Builder createNpcAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 40.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.0);
    }

    @Override protected void initDataTracker() { super.initDataTracker(); this.dataTracker.startTracking(ROLE, 0); }

    public void configure(NpcRole role) {
        this.dataTracker.set(ROLE, role.ordinal());
        this.setCustomName(Text.literal(role.ruName));
        this.setCustomNameVisible(true);
    }

    public NpcRole getRole() {
        int i = this.dataTracker.get(ROLE);
        NpcRole[] vals = NpcRole.values();
        return (i >= 0 && i < vals.length) ? vals[i] : NpcRole.TRADER;
    }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (!this.getWorld().isClient && hand == Hand.MAIN_HAND && player instanceof ServerPlayerEntity sp) {
            NpcRole role = getRole();
            if (role == NpcRole.TRADER) {
                ItemStack held = player.getMainHandStack();
                if (held.isOf(ModItems.RAIDER_TOKEN)) {
                    held.decrement(1);
                    int roll = this.random.nextInt(8);
                    ItemStack reward = switch (roll) {
                        case 0 -> new ItemStack(ModItems.SPIKED_KNUCKLES, 1);
                        case 1 -> new ItemStack(ModItems.SPIKED_BAT, 1);
                        case 2 -> new ItemStack(ModItems.JAGGED_MACHETE, 1);
                        case 3 -> new ItemStack(ModItems.CANNED_STEW, 2);
                        case 4 -> new ItemStack(ModItems.ENERGY_DRINK, 1);
                        case 5 -> new ItemStack(ModItems.MED_BANDAGE, 2);
                        case 6 -> new ItemStack(ModItems.CHAIN_WRAPS, 1);
                        default -> new ItemStack(ModItems.MASK_WOLF, 1);
                    };
                    player.getInventory().offerOrDrop(reward);
                    player.playSound(SoundEvents.ENTITY_VILLAGER_TRADE, 1.0f, 0.85f);
                    player.sendMessage(Text.literal("§c[Торговец] §fОбменял жетон на: §e" + reward.getName().getString()), true);
                } else {
                    ModPackets.sendDialogue(sp, role.dialogueId);
                    player.sendMessage(Text.literal("§7(Держи в руке Жетон рейдера и нажми ПКМ для обмена)"), true);
                }
            } else {
                ModPackets.sendDialogue(sp, role.dialogueId);
            }
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "npc_ctrl", 4, state -> {
            state.getController().setAnimation(RawAnimation.begin().thenLoop("idle"));
            return PlayState.CONTINUE;
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
