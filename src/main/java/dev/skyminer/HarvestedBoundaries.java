package dev.skyminer;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.PersistentState;

final class HarvestedBoundaries extends PersistentState {
    private static final Type<HarvestedBoundaries> TYPE = new Type<>(
            HarvestedBoundaries::new, HarvestedBoundaries::fromNbt, null);
    private final LongSet sky;
    private final LongSet lowerVoid;

    private HarvestedBoundaries() {
        this(new long[0], new long[0]);
    }

    private HarvestedBoundaries(long[] sky, long[] lowerVoid) {
        this.sky = new LongOpenHashSet(sky);
        this.lowerVoid = new LongOpenHashSet(lowerVoid);
    }

    private static HarvestedBoundaries fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        return new HarvestedBoundaries(nbt.getLongArray("sky"), nbt.getLongArray("void"));
    }

    static HarvestedBoundaries of(ServerWorld dimension) {
        return dimension.getPersistentStateManager().getOrCreate(TYPE, "skyminer_boundaries");
    }

    boolean contains(MiningTarget target) {
        return coordinates(target).contains(pack(target.pos()));
    }

    void record(MiningTarget target) {
        if (coordinates(target).add(pack(target.pos()))) {
            markDirty();
        }
    }

    private LongSet coordinates(MiningTarget target) {
        return switch (target.kind()) {
            case SKY -> sky;
            case VOID -> lowerVoid;
            case BEDROCK -> throw new IllegalArgumentException("Bedrock is not a boundary");
        };
    }

    private static long pack(BlockPos pos) {
        return ChunkPos.toLong(pos.getX(), pos.getZ());
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        nbt.putLongArray("sky", sky.toLongArray());
        nbt.putLongArray("void", lowerVoid.toLongArray());
        return nbt;
    }
}
