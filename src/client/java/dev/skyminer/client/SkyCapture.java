package dev.skyminer.client;

import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DimensionEffects;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class SkyCapture {
    private static Framebuffer sky;
    private static Framebuffer lowerVoid;
    private static boolean capturingClouds;

    private SkyCapture() {}

    public static void capture(WorldRenderer renderer, VertexBuffer lowerSky, Matrix4f view, Matrix4f projection,
                               float tickDelta, Camera camera, boolean thickFog, Runnable skyFog) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer main = client.getFramebuffer();
        ensureSize(main.textureWidth, main.textureHeight);
        try {
            copySkyColor(main);
            lowerVoid.beginWrite(false);
            float[] color = RenderSystem.getShaderFogColor();
            RenderSystem.clearColor(color[0], color[1], color[2], 0);
            RenderSystem.depthMask(true);
            RenderSystem.clear(GlConst.GL_COLOR_BUFFER_BIT | GlConst.GL_DEPTH_BUFFER_BIT, MinecraftClient.IS_SYSTEM_MAC);

            if (client.world.getDimensionEffects().getSkyType() == DimensionEffects.SkyType.NORMAL
                    && shouldRenderLowerSky(camera, thickFog)) {
                drawLowerSky(lowerSky, projection, camera, skyFog);
            }

            if (client.options.getCloudRenderModeValue() != CloudRenderMode.OFF) {
                drawClouds(renderer, view, projection, tickDelta, camera, thickFog);
            }
        } finally {
            main.beginWrite(false);
            RenderSystem.depthMask(true);
        }
    }

    private static void ensureSize(int width, int height) {
        if (sky == null) {
            sky = new SimpleFramebuffer(width, height, true, MinecraftClient.IS_SYSTEM_MAC);
            lowerVoid = new SimpleFramebuffer(width, height, true, MinecraftClient.IS_SYSTEM_MAC);
        } else if (sky.textureWidth != width || sky.textureHeight != height) {
            sky.resize(width, height, MinecraftClient.IS_SYSTEM_MAC);
            lowerVoid.resize(width, height, MinecraftClient.IS_SYSTEM_MAC);
        }
    }

    private static void copySkyColor(Framebuffer main) {
        GlStateManager._glBindFramebuffer(GlConst.GL_READ_FRAMEBUFFER, main.fbo);
        GlStateManager._glBindFramebuffer(GlConst.GL_DRAW_FRAMEBUFFER, sky.fbo);
        GlStateManager._glBlitFrameBuffer(0, 0, main.textureWidth, main.textureHeight,
                0, 0, sky.textureWidth, sky.textureHeight, GlConst.GL_COLOR_BUFFER_BIT, GlConst.GL_NEAREST);
    }

    private static boolean shouldRenderLowerSky(Camera camera, boolean thickFog) {
        CameraSubmersionType medium = camera.getSubmersionType();
        return !thickFog && medium != CameraSubmersionType.LAVA && medium != CameraSubmersionType.POWDER_SNOW
                && !(camera.getFocusedEntity() instanceof LivingEntity entity
                && (entity.hasStatusEffect(StatusEffects.BLINDNESS) || entity.hasStatusEffect(StatusEffects.DARKNESS)));
    }

    private static void drawLowerSky(VertexBuffer lowerSky, Matrix4f projection, Camera camera, Runnable skyFog) {
        skyFog.run();
        // Keep the view pointed below the horizon at every viewing angle. Yaw and
        // pitch still follow the camera, so the lower disc's fog stays view-relative.
        float pitch = 75 + camera.getPitch() / 6;
        Matrix4f down = new Matrix4f().rotationX((float) Math.toRadians(pitch))
                .rotateY((float) Math.toRadians(camera.getYaw() + 180)).translate(0, 12, 0);
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(0, 0, 0, 1);
        try {
            lowerSky.bind();
            lowerSky.draw(down, projection, GameRenderer.getPositionProgram());
        } finally {
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.depthMask(true);
        }
    }

    private static void drawClouds(WorldRenderer renderer, Matrix4f view, Matrix4f projection, float tickDelta,
                                   Camera camera, boolean thickFog) {
        sky.beginWrite(false);
        RenderSystem.clear(GlConst.GL_DEPTH_BUFFER_BIT, MinecraftClient.IS_SYSTEM_MAC);
        float renderDistance = MinecraftClient.getInstance().gameRenderer.getViewDistance();
        BackgroundRenderer.applyFog(camera, BackgroundRenderer.FogType.FOG_TERRAIN,
                Math.max(renderDistance, 32), thickFog, tickDelta);
        Vec3d eye = camera.getPos();
        capturingClouds = true;
        try {
            renderer.renderClouds(new MatrixStack(), view, projection, tickDelta, eye.x, eye.y, eye.z);
        } finally {
            capturingClouds = false;
        }
    }

    public static Framebuffer cloudTarget() {
        return capturingClouds ? sky : null;
    }

    static boolean ready() {
        return sky != null;
    }

    static void bindTextures() {
        RenderSystem.setShaderTexture(0, sky.getColorAttachment());
        RenderSystem.setShaderTexture(1, lowerVoid.getColorAttachment());
    }

    public static void close() {
        if (sky != null) {
            sky.delete();
            lowerVoid.delete();
            sky = null;
            lowerVoid = null;
        }
    }
}
