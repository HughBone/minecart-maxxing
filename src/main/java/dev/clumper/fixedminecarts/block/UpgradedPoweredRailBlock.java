package dev.clumper.fixedminecarts.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * Tiered Powered Rail (Diamond or Netherite) with configurable top speed and acceleration.
 * Chains redstone power seamlessly with vanilla Powered Rails and other UpgradedPoweredRailBlocks.
 */
public class UpgradedPoweredRailBlock extends PoweredRailBlock {
    private final double maxSpeedBlocksPerTick;
    private final double boostAcceleration;
    private final double launchSpeed;

    public UpgradedPoweredRailBlock(
            BlockBehaviour.Properties properties,
            double maxSpeedBlocksPerTick,
            double boostAcceleration,
            double launchSpeed
    ) {
        super(properties);
        this.maxSpeedBlocksPerTick = maxSpeedBlocksPerTick;
        this.boostAcceleration = boostAcceleration;
        this.launchSpeed = launchSpeed;
    }

    public double getMaxSpeedBlocksPerTick() {
        return maxSpeedBlocksPerTick;
    }

    public double getBoostAcceleration() {
        return boostAcceleration;
    }

    public double getLaunchSpeed() {
        return launchSpeed;
    }

    public boolean isNetheriteTier() {
        return maxSpeedBlocksPerTick >= ModBlocks.NETHERITE_MAX_SPEED;
    }

    @Override
    protected boolean isSameRailWithPower(Level level, BlockPos pos, boolean forward, int distance, RailShape shape) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PoweredRailBlock) && !state.is(Blocks.POWERED_RAIL)) {
            return false;
        }
        RailShape neighborShape = state.getValue(SHAPE);
        if (shape == RailShape.EAST_WEST
                && (neighborShape == RailShape.NORTH_SOUTH
                || neighborShape == RailShape.ASCENDING_NORTH
                || neighborShape == RailShape.ASCENDING_SOUTH)) {
            return false;
        }
        if (shape == RailShape.NORTH_SOUTH
                && (neighborShape == RailShape.EAST_WEST
                || neighborShape == RailShape.ASCENDING_EAST
                || neighborShape == RailShape.ASCENDING_WEST)) {
            return false;
        }
        if (state.getValue(POWERED)) {
            return level.hasNeighborSignal(pos) || this.findPoweredRailSignal(level, pos, state, forward, distance + 1);
        }
        return false;
    }
}
