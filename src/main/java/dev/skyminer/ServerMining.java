package dev.skyminer;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

public final class ServerMining {
    private static final int INPUT_TIMEOUT = 10;
    private static final Map<ServerPlayerEntity, InputState> PLAYERS = new IdentityHashMap<>();

    private ServerMining() {}

    static void input(ServerPlayerEntity player, MiningPackets.Input packet) {
        InputState state = PLAYERS.computeIfAbsent(player, ignored -> new InputState());
        if (!Objects.equals(state.heldTarget, packet.target())) {
            clearProgress(player, state);
            state.heldTarget = packet.target();
            state.finished = false;
        }
        state.lastInput = player.getServer().getTicks();
    }

    static void probe(ServerPlayerEntity player, MiningPackets.Probe packet) {
        if (packet.target() != null && packet.target().kind() != MiningTarget.Kind.BEDROCK) {
            PLAYERS.computeIfAbsent(player, ignored -> new InputState()).probe = packet.target();
        }
    }

    static void remove(ServerPlayerEntity player) {
        PLAYERS.remove(player);
    }

    public static void onSlotChanged(ServerPlayerEntity player) {
        InputState state = PLAYERS.get(player);
        if (state != null) {
            clearProgress(player, state);
            state.heldTarget = null;
            state.finished = false;
        }
    }

    public static void onBedrockChanged(ServerWorld world, BlockPos pos) {
        PLAYERS.forEach((player, state) -> {
            if (state.attempt != null && state.attempt.world == world
                    && state.heldTarget.kind() == MiningTarget.Kind.BEDROCK && state.heldTarget.pos().equals(pos)) {
                clearProgress(player, state);
            }
        });
    }

    static void tick(MinecraftServer server) {
        PLAYERS.entrySet().removeIf(entry -> {
            ServerPlayerEntity player = entry.getKey();
            if (player.getServer() != server) {
                return false;
            }
            InputState state = entry.getValue();
            if (server.getPlayerManager().getPlayer(player.getUuid()) != player) {
                return true;
            }
            if (state.heldTarget != null && server.getTicks() - state.lastInput > INPUT_TIMEOUT) {
                clearProgress(player, state);
                state.heldTarget = null;
                state.finished = false;
            }
            tickPlayer(player, state);
            return state.heldTarget == null && state.probe == null;
        });
    }

    private static void tickPlayer(ServerPlayerEntity player, InputState state) {
        if (!player.isAlive() || player.interactionManager.getGameMode() != GameMode.SURVIVAL) {
            clearProgress(player, state);
            state.heldTarget = null;
            state.probe = null;
            return;
        }

        ServerWorld world = player.getServerWorld();
        MiningTarget aimed = MiningTarget.aimedAt(player);
        if (state.probe != null) {
            if (state.probe.equals(aimed)) {
                send(player, aimed, available(world, aimed) ? MiningPackets.Status.AVAILABLE
                        : MiningPackets.Status.DEPLETED, 0);
            }
            state.probe = null;
        }
        if (state.heldTarget == null || !state.heldTarget.equals(aimed)
                || (aimed.kind() == MiningTarget.Kind.BEDROCK && !world.canPlayerModifyAt(player, aimed.pos()))) {
            clearProgress(player, state);
            return;
        }
        if (state.finished) {
            return;
        }
        if (!available(world, aimed)) {
            clearProgress(player, state);
            send(player, aimed, MiningPackets.Status.DEPLETED, 0);
            player.sendMessage(Text.translatable("status.skyminer.depleted"), true);
            state.finished = true;
            return;
        }

        ItemStack tool = player.getMainHandStack();
        MiningTarget.Kind kind = aimed.kind();
        BlockState block = kind == MiningTarget.Kind.BEDROCK ? world.getBlockState(aimed.pos()) : null;
        int duration = miningDuration(player, kind, tool);
        Attempt attempt = state.attempt;
        if (attempt != null && (attempt.world != world || attempt.tool != tool
                || attempt.slot != player.getInventory().selectedSlot || attempt.block != block
                || attempt.duration != duration)) {
            clearProgress(player, state);
            return;
        }
        if (attempt == null) {
            attempt = new Attempt(world, tool, player.getInventory().selectedSlot, block, duration);
            state.attempt = attempt;
        }

        attempt.ticks++;
        if (attempt.ticks >= attempt.duration) {
            complete(player, world, aimed, tool);
            clearProgress(player, state);
            state.finished = true;
        } else if (attempt.ticks == 1 || attempt.ticks % 4 == 0) {
            // The HUD measures bedrock progress on the unenchanted 2,000-tick scale.
            int progress = Math.max(1, attempt.ticks * kind.duration / attempt.duration);
            send(player, aimed, MiningPackets.Status.MINING, progress);
        }
    }

    private static int miningDuration(ServerPlayerEntity player, MiningTarget.Kind kind, ItemStack tool) {
        if (kind != MiningTarget.Kind.BEDROCK) {
            return kind.duration;
        }
        double bonus = player.getAttributeValue(EntityAttributes.PLAYER_MINING_EFFICIENCY);
        if (bonus == 0) {
            return kind.duration;
        }
        // Vanilla adds mining efficiency to speeds above 1. Bedrock has no
        // vanilla tool speed, so use the pickaxe's normal speed on stone.
        double baseSpeed = tool.getMiningSpeedMultiplier(Blocks.STONE.getDefaultState());
        return baseSpeed > 1 ? (int) Math.ceil(kind.duration * baseSpeed / (baseSpeed + bonus)) : kind.duration;
    }

    private static boolean available(ServerWorld world, MiningTarget target) {
        return target.kind() == MiningTarget.Kind.BEDROCK ? world.getBlockState(target.pos()).isOf(Blocks.BEDROCK)
                : !HarvestedBoundaries.of(world).contains(target);
    }

    private static void complete(ServerPlayerEntity player, ServerWorld world, MiningTarget target, ItemStack tool) {
        if (!target.equals(MiningTarget.aimedAt(player)) || player.getMainHandStack() != tool) {
            return;
        }
        if (target.kind() == MiningTarget.Kind.BEDROCK) {
            if (!world.getBlockState(target.pos()).isOf(Blocks.BEDROCK) || !world.canPlayerModifyAt(player, target.pos())
                    || !world.breakBlock(target.pos(), false, player)) {
                return;
            }
            Block.dropStack(world, target.pos(), new ItemStack(Blocks.BEDROCK));
        } else {
            HarvestedBoundaries harvested = HarvestedBoundaries.of(world);
            if (harvested.contains(target)) {
                return;
            }
            ItemStack reward = new ItemStack(target.kind() == MiningTarget.Kind.SKY ? SkyMiner.SKY_BLOCK : SkyMiner.VOID_BLOCK);
            if (!player.getInventory().insertStack(reward)) {
                player.sendMessage(Text.translatable("status.skyminer.inventory_full"), true);
                return;
            }
            harvested.record(target);
            send(player, target, MiningPackets.Status.DEPLETED, 0);
            showPickup(world, player, target);
        }
        tool.damage(1, player, EquipmentSlot.MAINHAND);
    }

    private static void showPickup(ServerWorld world, ServerPlayerEntity player, MiningTarget target) {
        Vec3d origin = target.center();
        Vec3d destination = player.getEyePos().subtract(0, 0.3, 0);
        for (int step = 0; step < 9; step++) {
            Vec3d particle = origin.lerp(destination, step / 9.0);
            world.spawnParticles(ParticleTypes.END_ROD, particle.x, particle.y, particle.z, 1, 0, 0, 0, 0);
        }
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.45F, 1.3F);
    }

    private static void clearProgress(ServerPlayerEntity player, InputState state) {
        if (state.attempt != null) {
            send(player, state.heldTarget, MiningPackets.Status.CLEARED, 0);
            state.attempt = null;
        }
    }

    private static void send(ServerPlayerEntity player, MiningTarget target, MiningPackets.Status status, int progress) {
        ServerPlayNetworking.send(player, new MiningPackets.Progress(target, status, progress));
    }

    private static final class InputState {
        private MiningTarget heldTarget;
        private MiningTarget probe;
        private Attempt attempt;
        private int lastInput;
        private boolean finished;
    }

    private static final class Attempt {
        private final ServerWorld world;
        private final ItemStack tool;
        private final int slot;
        private final BlockState block;
        private final int duration;
        private int ticks;

        private Attempt(ServerWorld world, ItemStack tool, int slot, BlockState block, int duration) {
            this.world = world;
            this.tool = tool;
            this.slot = slot;
            this.block = block;
            this.duration = duration;
        }
    }
}
