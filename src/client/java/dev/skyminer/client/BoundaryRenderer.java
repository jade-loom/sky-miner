package dev.skyminer.client;

import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.skyminer.SkyMiner;
import net.minecraft.block.BlockState;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.joml.Matrix4f;

final class BoundaryRenderer implements BlockEntityRenderer<SkyMiner.BoundaryBlockEntity> {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int[][] FACE_CORNERS = {
            {0b000, 0b100, 0b101, 0b001}, // Down
            {0b010, 0b011, 0b111, 0b110}, // Up
            {0b000, 0b010, 0b110, 0b100}, // North
            {0b001, 0b101, 0b111, 0b011}, // South
            {0b000, 0b001, 0b011, 0b010}, // West
            {0b100, 0b110, 0b111, 0b101}  // East
    };
    private static ShaderProgram shader;
    private static final RenderLayer LAYER = new RenderLayer("skyminer_boundary",
            VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS, 32768, true, false,
            BoundaryRenderer::beginLayer, () -> {}) {};

    BoundaryRenderer(BlockEntityRendererFactory.Context context) {}

    static void setShader(ShaderProgram program) {
        shader = program;
    }

    private static void beginLayer() {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GlConst.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.setShader(() -> shader);
        SkyCapture.bindTextures();
    }

    @Override
    public void render(SkyMiner.BoundaryBlockEntity entity, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider consumers, int light, int overlay) {
        World world = entity.getWorld();
        if (world == null || shader == null || !SkyCapture.ready()) {
            return;
        }
        BlockPos pos = entity.getPos();
        int material = entity.getCachedState().isOf(SkyMiner.SKY_BLOCK) ? 0xFF000000 : 0xFFFF0000;
        VertexConsumer vertices = consumers.getBuffer(LAYER);
        Matrix4f transform = matrices.peek().getPositionMatrix();
        for (Direction side : DIRECTIONS) {
            BlockPos neighbor = pos.offset(side);
            BlockState adjacent = world.getBlockState(neighbor);
            if (adjacent.isOf(SkyMiner.SKY_BLOCK) || adjacent.isOf(SkyMiner.VOID_BLOCK)
                    || adjacent.isOpaqueFullCube(world, neighbor)) {
                continue;
            }
            for (int corner : FACE_CORNERS[side.ordinal()]) {
                float x = (corner >> 2) & 1;
                float y = (corner >> 1) & 1;
                float z = corner & 1;
                vertices.vertex(transform, x, y, z).color(material).texture(0, 0)
                        .overlay(overlay).light(light).normal(side.getOffsetX(), side.getOffsetY(), side.getOffsetZ());
            }
        }
    }
}
