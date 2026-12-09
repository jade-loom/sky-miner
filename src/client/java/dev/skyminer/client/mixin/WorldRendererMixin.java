package dev.skyminer.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyminer.client.SkyCapture;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldRenderer.class)
abstract class WorldRendererMixin {
    @Shadow
    private VertexBuffer darkSkyBuffer;

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/render/WorldRenderer;renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V"))
    private void skyminer$captureSky(WorldRenderer renderer, Matrix4f view, Matrix4f projection, float tickDelta,
                                    Camera camera, boolean thickFog, Runnable skyFog, Operation<Void> original) {
        original.call(renderer, view, projection, tickDelta, camera, thickFog, skyFog);
        SkyCapture.capture(renderer, darkSkyBuffer, view, projection, tickDelta, camera, thickFog, skyFog);
    }

    @Inject(method = "getCloudsFramebuffer", at = @At("HEAD"), cancellable = true)
    private void skyminer$redirectCapturedClouds(CallbackInfoReturnable<Framebuffer> callback) {
        Framebuffer target = SkyCapture.cloudTarget();
        if (target != null) {
            callback.setReturnValue(target);
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void skyminer$deleteCaptures(CallbackInfo callback) {
        SkyCapture.close();
    }
}
