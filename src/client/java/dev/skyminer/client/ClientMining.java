package dev.skyminer.client;

import dev.skyminer.MiningPackets;
import dev.skyminer.MiningTarget;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.Objects;

public final class ClientMining {
    private static ClientWorld world;
    private static MiningTarget aimed;
    private static MiningTarget held;
    private static ItemStack tool;
    private static int slot;
    private static int inputTicks;
    private static int progress;
    private static boolean available;
    private static boolean attackingThisTick;

    private ClientMining() {}

    public static boolean canIntercept(MinecraftClient client) {
        return canMine(client) && ClientPlayNetworking.canSend(MiningPackets.Input.ID)
                && !(client.crosshairTarget instanceof EntityHitResult)
                && MiningTarget.aimedAt(client.player) != null;
    }

    public static boolean interceptHold(MinecraftClient client, boolean breaking) {
        if (!breaking || !canIntercept(client)) {
            return false;
        }
        attackingThisTick = true;
        client.interactionManager.cancelBlockBreaking();
        return true;
    }

    private static boolean canMine(MinecraftClient client) {
        return client.player != null && client.interactionManager != null && client.player.isAlive()
                && client.interactionManager.getCurrentGameMode() == GameMode.SURVIVAL
                && !client.player.isUsingItem() && !client.player.hasVehicle();
    }

    static void tick(MinecraftClient client) {
        if (world != client.world) {
            clearInput();
            reset();
            world = client.world;
        }
        MiningTarget target = canIntercept(client) && client.currentScreen == null && client.getOverlay() == null
                ? MiningTarget.aimedAt(client.player) : null;
        if (!Objects.equals(aimed, target)) {
            aimed = target;
            available = false;
            progress = 0;
            if (isBoundary(target)) {
                ClientPlayNetworking.send(new MiningPackets.Probe(target));
            }
        }

        if (isBoundary(aimed) && client.player.age % 8 == 0) {
            ClientPlayNetworking.send(new MiningPackets.Probe(aimed));
        }
        if (!attackingThisTick || target == null || !client.options.attackKey.isPressed()) {
            clearInput();
        } else {
            ItemStack currentTool = client.player.getMainHandStack();
            int currentSlot = client.player.getInventory().selectedSlot;
            if (held != null && (tool != currentTool || slot != currentSlot)) {
                clearInput();
            }
            if (!target.equals(held)) {
                held = target;
                tool = currentTool;
                slot = currentSlot;
                inputTicks = 0;
                progress = 0;
            }
            if (inputTicks % 4 == 0) {
                ClientPlayNetworking.send(new MiningPackets.Input(target));
            }
            if (inputTicks % 6 == 0 && (progress > 0 || inputTicks == 0)) {
                client.player.swingHand(Hand.MAIN_HAND);
                if (target.kind() == MiningTarget.Kind.BEDROCK
                        && client.crosshairTarget instanceof BlockHitResult hit && hit.getBlockPos().equals(target.pos())) {
                    client.particleManager.addBlockBreakingParticles(target.pos(), hit.getSide());
                }
            }
            inputTicks++;
        }
        attackingThisTick = false;
    }

    private static void clearInput() {
        if (held != null) {
            if (ClientPlayNetworking.canSend(MiningPackets.Input.ID)) {
                ClientPlayNetworking.send(new MiningPackets.Input(null));
            }
            held = null;
            tool = null;
            progress = 0;
        }
    }

    static void reset() {
        world = null;
        aimed = null;
        held = null;
        tool = null;
        progress = 0;
        available = false;
        attackingThisTick = false;
    }

    static void receive(MiningPackets.Progress packet) {
        if (packet.target() == null || !packet.target().equals(aimed)) {
            return;
        }
        switch (packet.status()) {
            case AVAILABLE -> available = true;
            case DEPLETED -> {
                progress = 0;
                available = false;
            }
            case MINING -> {
                if (packet.target().equals(held)) {
                    progress = packet.progress();
                    available = true;
                }
            }
            case CLEARED -> progress = 0;
        }
    }

    static void drawHud(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (aimed == null || client.options.hudHidden || client.currentScreen != null) {
            return;
        }
        int x = context.getScaledWindowWidth() / 2;
        int y = context.getScaledWindowHeight() / 2 + 13;
        if (progress > 0 && aimed.equals(held)) {
            double fraction = (double) progress / aimed.kind().duration;
            String key = switch (aimed.kind()) {
                case BEDROCK -> "hud.skyminer.bedrock_progress";
                case SKY -> "hud.skyminer.sky_progress";
                case VOID -> "hud.skyminer.void_progress";
            };
            Text label = Text.translatable(key, (int) (fraction * 100));
            context.drawCenteredTextWithShadow(client.textRenderer, label, x, y, 0xFFFFFF);
            context.fill(x - 40, y + 11, x + 40, y + 14, 0xBE171920);
            context.fill(x - 40, y + 11, x - 40 + Math.max(1, (int) (80 * fraction)), y + 14, 0xFF8EE6FF);
        } else if (available && isBoundary(aimed)) {
            Text label = Text.translatable(aimed.kind() == MiningTarget.Kind.SKY ? "hud.skyminer.sky" : "hud.skyminer.void",
                    client.options.attackKey.getBoundKeyLocalizedText());
            context.drawCenteredTextWithShadow(client.textRenderer, label, x, y, 0xFFFFFF);
        }
    }

    static void drawTarget(WorldRenderContext context) {
        if (!available || !isBoundary(aimed) || context.matrixStack() == null || context.consumers() == null
                || MinecraftClient.getInstance().options.hudHidden) {
            return;
        }
        BlockPos pos = aimed.pos();
        Vec3d eye = context.camera().getPos();
        double x = pos.getX() - eye.x;
        double y = pos.getY() - eye.y;
        double z = pos.getZ() - eye.z;
        float green = aimed.kind() == MiningTarget.Kind.SKY ? 0.86F : 0.49F;
        WorldRenderer.drawBox(context.matrixStack(), context.consumers().getBuffer(RenderLayer.getLines()),
                x, y - 0.006, z, x + 1, y + 0.006, z + 1, 0.62F, green, 1, 0.95F);
    }

    private static boolean isBoundary(MiningTarget target) {
        return target != null && target.kind() != MiningTarget.Kind.BEDROCK;
    }
}
