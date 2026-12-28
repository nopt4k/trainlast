package com.brawler.lasttrain.mixin;

import com.brawler.lasttrain.client.ClientState;
import com.brawler.lasttrain.network.ModPackets;
import com.brawler.lasttrain.registry.ModBlocks;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void lasttrain$fistsOnlyAttack(CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (client.player == null || client.world == null) return;

        // If in Hijack Mini-Game Phase 2, every LMB click punches/smashes windshield!
        if (ClientState.hijackActive) {
            if (ClientState.hijackPhase == 2) {
                ClientState.triggerPunch();
                PacketByteBuf buf = PacketByteBufs.create();
                buf.writeInt(2);
                ClientPlayNetworking.send(ModPackets.C2S_HIJACK_INPUT, buf);
            }
            cir.setReturnValue(true);
            return;
        }

        int targetId = -1;
        if (client.crosshairTarget instanceof EntityHitResult ehr) {
            targetId = ehr.getEntity().getId();
        } else if (client.targetedEntity != null) {
            targetId = client.targetedEntity.getId();
        }

        boolean hitNormalBlock = targetId == -1
                && client.crosshairTarget != null
                && client.crosshairTarget.getType() == HitResult.Type.BLOCK
                && !client.world.getBlockState(((BlockHitResult) client.crosshairTarget).getBlockPos()).isOf(ModBlocks.SUPPLY_CRATE);

        if (!hitNormalBlock) {
            ClientState.triggerPunch();
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeInt(ClientState.comboIndex);
            buf.writeInt(targetId);
            ClientPlayNetworking.send(ModPackets.C2S_PUNCH, buf);
            cir.setReturnValue(true);
        }
    }
}
