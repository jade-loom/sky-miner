package dev.skyminer.client;

import dev.skyminer.MiningPackets;
import dev.skyminer.SkyMiner;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;

public final class SkyMinerClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(MiningPackets.Progress.ID,
                (packet, context) -> ClientMining.receive(packet));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientMining.reset());
        ClientTickEvents.END_CLIENT_TICK.register(ClientMining::tick);
        HudRenderCallback.EVENT.register((context, counter) -> ClientMining.drawHud(context));
        WorldRenderEvents.AFTER_ENTITIES.register(ClientMining::drawTarget);
        CoreShaderRegistrationCallback.EVENT.register(context -> context.register(
                SkyMiner.id("boundary"), VertexFormats.POSITION_COLOR, BoundaryRenderer::setShader));
        BlockEntityRendererFactories.register(SkyMiner.BOUNDARY_ENTITY, BoundaryRenderer::new);
    }
}
