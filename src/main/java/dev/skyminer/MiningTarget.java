package dev.skyminer;

import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

public record MiningTarget(Kind kind, BlockPos pos) {
    public enum Kind {
        BEDROCK(2000), SKY(40), VOID(40);

        public final int duration;

        Kind(int duration) {
            this.duration = duration;
        }
    }

    public static MiningTarget aimedAt(PlayerEntity player) {
        World world = player.getWorld();
        ItemStack held = player.getMainHandStack();
        if (!SkyMiner.canMineBedrock(held)) {
            return null;
        }

        double reach = player.getBlockInteractionRange();
        Vec3d eye = player.getEyePos();
        Vec3d direction = player.getRotationVec(1);
        Vec3d end = eye.add(direction.multiply(reach));
        BlockHitResult block = world.raycast(new RaycastContext(
                eye, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player));
        boolean hitBlock = block.getType() == HitResult.Type.BLOCK;

        if (held.isOf(SkyMiner.BEDROCK_PICKAXE) && world.getRegistryKey().equals(World.OVERWORLD)
                && Math.abs(direction.y) > 1e-7) {
            boolean up = direction.y > 0;
            int height = up ? world.getTopY() : world.getBottomY();
            double distance = (height - eye.y) / direction.y;
            if (distance > 0 && distance <= reach
                    && (!hitBlock || distance * distance < eye.squaredDistanceTo(block.getPos()) - 1e-7)) {
                Vec3d intersection = eye.add(direction.multiply(distance));
                return new MiningTarget(up ? Kind.SKY : Kind.VOID,
                        new BlockPos(MathHelper.floor(intersection.x), height, MathHelper.floor(intersection.z)));
            }
        }

        if (hitBlock && world.getBlockState(block.getBlockPos()).isOf(Blocks.BEDROCK)) {
            return new MiningTarget(Kind.BEDROCK, block.getBlockPos());
        }
        return null;
    }

    public Vec3d center() {
        if (kind == Kind.BEDROCK) {
            return Vec3d.ofCenter(pos);
        }
        return new Vec3d(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
    }
}
