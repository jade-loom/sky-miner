package dev.skyminer.mixin;

import dev.skyminer.ServerMining;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerWorld.class)
abstract class ServerWorldMixin {
    @Inject(method = "onBlockChanged", at = @At("HEAD"))
    private void skyminer$clearChangedBedrock(BlockPos pos, BlockState before, BlockState after, CallbackInfo callback) {
        if (before != after && before.isOf(Blocks.BEDROCK)) {
            ServerMining.onBedrockChanged((ServerWorld) (Object) this, pos);
        }
    }
}
