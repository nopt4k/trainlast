package com.brawler.lasttrain.mixin;

import com.brawler.lasttrain.client.ClientState;
import com.brawler.lasttrain.client.FirstPersonFistsRenderer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
    private void lasttrain$renderFists(AbstractClientPlayerEntity player, float tickDelta, float pitch,
                                       Hand hand, float swingProgress, ItemStack item, float equipProgress,
                                       MatrixStack matrices, VertexConsumerProvider vertexConsumers,
                                       int light, CallbackInfo ci) {
        if (player.isUsingItem() && item.isFood()) return;
        if (ClientState.maskAnimTicks > 0 || ClientState.grappleActive || item.isEmpty() || !item.isFood()) {
            if (hand == Hand.MAIN_HAND) {
                FirstPersonFistsRenderer.renderBothFists(player, tickDelta, matrices, vertexConsumers, light);
            }
            ci.cancel();
        }
    }
}
