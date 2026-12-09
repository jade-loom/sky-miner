package dev.skyminer.client.mixin;

import dev.skyminer.client.ClientMining;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
abstract class MinecraftClientMixin {
    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void skyminer$handleBoundaryClick(CallbackInfoReturnable<Boolean> callback) {
        if (ClientMining.canIntercept((MinecraftClient) (Object) this)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void skyminer$handleMiningHold(boolean breaking, CallbackInfo callback) {
        if (ClientMining.interceptHold((MinecraftClient) (Object) this, breaking)) {
            callback.cancel();
        }
    }
}
