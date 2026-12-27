package dev.clumper.fixedminecarts.rail;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

/**
 * Duck interface mixed onto AbstractMinecart to track upgraded rail speeds,
 * Time Warp junction slow-motion state, and Mario Kart World parallel track hops.
 */
public interface MinecartEnhancementAccess {
    double fm$getBoostedMaxSpeed();

    void fm$applyBoostSpeed(double maxSpeedBlocksPerTick, int holdTicks);

    boolean fm$isTimeWarped();

    boolean fm$canTriggerTimeWarp(BlockPos railPos);

    void fm$enterTimeWarp(BlockPos railPos, Vec3 preWarpVelocity);

    void fm$requestTimeWarpResume(int delayTicks);

    void fm$cancelTimeWarp(boolean restoreSpeed);

    boolean fm$isTrackJumping();

    int fm$getJumpCooldown();

    boolean fm$startTrackJump(BlockPos targetRailPos, Vec3 forwardVelocity, double arcHeight);

    void fm$stepTrackJump(ServerLevel level);

    static boolean isCurvedRail(BlockState state) {
        if (!BaseRailBlock.isRail(state)) {
            return false;
        }
        RailShape shape = state.getValue(((BaseRailBlock) state.getBlock()).getShapeProperty());
        return shape == RailShape.NORTH_EAST
                || shape == RailShape.NORTH_WEST
                || shape == RailShape.SOUTH_EAST
                || shape == RailShape.SOUTH_WEST;
    }
}
