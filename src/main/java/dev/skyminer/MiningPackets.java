package dev.skyminer;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

public final class MiningPackets {
    private MiningPackets() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Input.ID, Input.CODEC);
        PayloadTypeRegistry.playC2S().register(Probe.ID, Probe.CODEC);
        PayloadTypeRegistry.playS2C().register(Progress.ID, Progress.CODEC);
    }

    public record Input(MiningTarget target) implements CustomPayload {
        public static final Id<Input> ID = new Id<>(SkyMiner.id("mining_input"));
        public static final PacketCodec<RegistryByteBuf, Input> CODEC = PacketCodec.of(
                (packet, buf) -> writeTarget(buf, packet.target), buf -> new Input(readTarget(buf)));

        @Override
        public Id<Input> getId() {
            return ID;
        }
    }

    public enum Status {
        AVAILABLE, DEPLETED, MINING, CLEARED
    }

    public record Progress(MiningTarget target, Status status, int progress) implements CustomPayload {
        public static final Id<Progress> ID = new Id<>(SkyMiner.id("mining_progress"));
        public static final PacketCodec<RegistryByteBuf, Progress> CODEC = PacketCodec.of((packet, buf) -> {
            writeTarget(buf, packet.target);
            buf.writeEnumConstant(packet.status);
            buf.writeVarInt(packet.progress);
        }, buf -> new Progress(readTarget(buf), buf.readEnumConstant(Status.class), buf.readVarInt()));

        @Override
        public Id<Progress> getId() {
            return ID;
        }
    }

    public record Probe(MiningTarget target) implements CustomPayload {
        public static final Id<Probe> ID = new Id<>(SkyMiner.id("boundary_probe"));
        public static final PacketCodec<RegistryByteBuf, Probe> CODEC = PacketCodec.of(
                (packet, buf) -> writeTarget(buf, packet.target), buf -> new Probe(readTarget(buf)));

        @Override
        public Id<Probe> getId() {
            return ID;
        }
    }

    private static void writeTarget(RegistryByteBuf buf, MiningTarget target) {
        buf.writeBoolean(target != null);
        if (target != null) {
            buf.writeEnumConstant(target.kind());
            buf.writeBlockPos(target.pos());
        }
    }

    private static MiningTarget readTarget(RegistryByteBuf buf) {
        if (!buf.readBoolean()) {
            return null;
        }
        return new MiningTarget(buf.readEnumConstant(MiningTarget.Kind.class), BlockPos.fromLong(buf.readLong()));
    }
}
