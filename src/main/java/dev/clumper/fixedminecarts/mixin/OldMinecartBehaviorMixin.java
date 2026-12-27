package dev.clumper.fixedminecarts.mixin;

import dev.clumper.fixedminecarts.block.TimeWarpRailBlock;
import dev.clumper.fixedminecarts.block.UpgradedPoweredRailBlock;
import dev.clumper.fixedminecarts.rail.MinecartEnhancementAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartBehavior;
import net.minecraft.world.entity.vehicle.minecart.OldMinecartBehavior;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(OldMinecartBehavior.class)
public abstract class OldMinecartBehaviorMixin extends MinecartBehavior {
    @Unique
    private boolean fm$inSubStep = false;

    protected OldMinecartBehaviorMixin(AbstractMinecart minecart) {
        super(minecart);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void fm$handleTrackJumpTick(CallbackInfo ci) {
        if (this.minecart instanceof MinecartEnhancementAccess access && access.fm$isTrackJumping()) {
            if (this.level() instanceof ServerLevel serverLevel) {
                access.fm$stepTrackJump(serverLevel);
            }
            ci.cancel();
        }
    }

    @Inject(method = "getMaxSpeed", at = @At("RETURN"), cancellable = true)
    private void fm$overrideMaxSpeed(ServerLevel level, CallbackInfoReturnable<Double> cir) {
        if (!(this.minecart instanceof MinecartEnhancementAccess access)) {
            return;
        }
        if (access.fm$isTimeWarped()) {
            cir.setReturnValue(0.04);
            return;
        }
        double boosted = access.fm$getBoostedMaxSpeed();
        if (this.minecart.isInWater()) {
            boosted *= 0.5;
        }
        if (boosted > cir.getReturnValue()) {
            BlockPos pos = this.minecart.getCurrentBlockPosOrRailBelow();
            BlockState state = level.getBlockState(pos);
            // Smoothly cap cornering speed on curved rails so super-fast carts never fly off 90-degree turns
            if (MinecartEnhancementAccess.isCurvedRail(state)) {
                cir.setReturnValue(Math.min(boosted, 0.72));
                return;
            }
            // Look 1 block ahead for curves or Time Warp rails so we brake smoothly before hitting them
            Vec3 vel = this.getDeltaMovement();
            double horiz = Math.hypot(vel.x, vel.z);
            if (horiz > 0.7) {
                BlockPos ahead = pos.offset((int) Math.signum(vel.x), 0, (int) Math.signum(vel.z));
                BlockState aheadState = level.getBlockState(ahead);
                if (MinecartEnhancementAccess.isCurvedRail(aheadState)) {
                    cir.setReturnValue(Math.min(boosted, 0.75));
                    return;
                }
            }
            cir.setReturnValue(boosted);
        }
    }

    /**
     * Lift the hardcoded 2.0 absolute speed clamp inside OldMinecartBehavior.moveAlongTrack
     * so Netherite Powered Rails can smoothly reach 2.5 blocks/tick (50 blocks/second).
     */
    @ModifyConstant(method = "moveAlongTrack", constant = @Constant(doubleValue = 2.0, ordinal = 0))
    private double fm$raiseAbsoluteSpeedCap(double original) {
        if (this.minecart instanceof MinecartEnhancementAccess access) {
            return Math.max(original, access.fm$getBoostedMaxSpeed());
        }
        return original;
    }

    /**
     * Sub-step high-speed movement (> 0.8 blocks/tick) so super-fast Netherite carts
     * never skip over 1-block Time Warp Rails, Detector Rails, or tight curves.
     */
    @Inject(method = "moveAlongTrack", at = @At("HEAD"), cancellable = true)
    private void fm$subStepHighSpeed(ServerLevel level, CallbackInfo ci) {
        if (fm$inSubStep || !(this.minecart instanceof MinecartEnhancementAccess access)) {
            return;
        }
        if (access.fm$isTimeWarped() || access.fm$isTrackJumping()) {
            return;
        }
        Vec3 vel = this.getDeltaMovement();
        double speed = Math.hypot(vel.x, vel.z);
        double maxSpeed = this.getMaxSpeed(level);
        double effectiveSpeed = Math.min(speed, maxSpeed);

        if (effectiveSpeed <= 0.85) {
            return;
        }

        // Split the tick into <= 0.5-block sub-steps along the track (longer ones ram the next step of a hill and bounce back)
        int steps = Math.min(5, (int) Math.ceil(effectiveSpeed / 0.5));
        double stepFraction = 1.0 / steps;
        fm$inSubStep = true;
        try {
            Vec3 fullVel = this.getDeltaMovement();
            for (int i = 0; i < steps; i++) {
                BlockPos pos = this.minecart.getCurrentBlockPosOrRailBelow();
                BlockState state = level.getBlockState(pos);
                if (!BaseRailBlock.isRail(state)) {
                    break;
                }
                // Immediately trigger Time Warp if a sub-step enters a Time Warp Rail!
                if (state.getBlock() instanceof TimeWarpRailBlock
                        && this.minecart.getFirstPassenger() != null
                        && access.fm$canTriggerTimeWarp(pos)) {
                    access.fm$enterTimeWarp(pos, fullVel);
                    break;
                }
                // Stop sub-stepping cleanly if entering a curve so vanilla cornering handles it
                if (MinecartEnhancementAccess.isCurvedRail(state)) {
                    this.setDeltaMovement(fullVel.scale(Math.min(1.0, 0.72 / Math.max(0.01, Math.hypot(fullVel.x, fullVel.z)))));
                    this.moveAlongTrack(level);
                    return;
                }

                // Temporarily scale velocity for this sub-step, run vanilla moveAlongTrack, then restore full velocity
                // (vanilla only moves a ridden cart 0.75x its velocity: make up for it, so 24 b/s is 24 b/s with someone in it)
                double share = stepFraction / (this.minecart.isVehicle() ? 0.75 : 1.0);
                Vec3 subVel = new Vec3(fullVel.x * share, fullVel.y, fullVel.z * share);
                this.setDeltaMovement(subVel);
                this.moveAlongTrack(level);

                Vec3 afterSub = this.getDeltaMovement();
                // Re-project full magnitude along the updated direction after the sub-step
                double afterHoriz = Math.hypot(afterSub.x, afterSub.z);
                if (afterHoriz > 0.001) {
                    double targetMag = Math.min(this.getMaxSpeed(level), Math.hypot(fullVel.x, fullVel.z));
                    fullVel = new Vec3(afterSub.x / afterHoriz * targetMag, afterSub.y, afterSub.z / afterHoriz * targetMag);
                } else {
                    fullVel = afterSub;
                    break;
                }
                // Apply upgraded powered rail boost on each rail we pass over, to the full speed, not the sub-step's share of it
                this.setDeltaMovement(fullVel);
                fm$applyUpgradedRailAcceleration(level, pos, state);
                fullVel = this.getDeltaMovement();
                double postBoostHoriz = Math.hypot(fullVel.x, fullVel.z);
                if (postBoostHoriz > this.getMaxSpeed(level)) {
                    fullVel = new Vec3(
                            fullVel.x / postBoostHoriz * this.getMaxSpeed(level),
                            fullVel.y,
                            fullVel.z / postBoostHoriz * this.getMaxSpeed(level)
                    );
                }
            }
            if (!access.fm$isTimeWarped()) {
                this.setDeltaMovement(fullVel);
            }
        } finally {
            fm$inSubStep = false;
        }
        ci.cancel();
    }

    @Inject(method = "moveAlongTrack", at = @At("TAIL"))
    private void fm$applyUpgradedRailBoostTail(ServerLevel level, CallbackInfo ci) {
        if (fm$inSubStep) {
            return;
        }
        BlockPos pos = this.minecart.getCurrentBlockPosOrRailBelow();
        BlockState state = level.getBlockState(pos);
        fm$applyUpgradedRailAcceleration(level, pos, state);
    }

    @Unique
    private void fm$applyUpgradedRailAcceleration(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof UpgradedPoweredRailBlock upgraded)) {
            return;
        }
        boolean powered = state.getValue(PoweredRailBlock.POWERED);
        Vec3 vel = this.getDeltaMovement();
        double horiz = Math.hypot(vel.x, vel.z);

        if (powered) {
            if (horiz > 0.01) {
                double newSpeed = Math.min(upgraded.getMaxSpeedBlocksPerTick(), horiz + upgraded.getBoostAcceleration());
                this.setDeltaMovement(vel.x / horiz * newSpeed, vel.y, vel.z / horiz * newSpeed);
            } else {
                // Launch from standstill when backed against a solid block (just like vanilla powered rails)
                RailShape shape = state.getValue(PoweredRailBlock.SHAPE);
                double launch = upgraded.getLaunchSpeed();
                if (shape == RailShape.EAST_WEST) {
                    if (this.minecart.isRedstoneConductor(pos.west())) {
                        this.setDeltaMovement(launch, vel.y, 0.0);
                    } else if (this.minecart.isRedstoneConductor(pos.east())) {
                        this.setDeltaMovement(-launch, vel.y, 0.0);
                    }
                } else if (shape == RailShape.NORTH_SOUTH) {
                    if (this.minecart.isRedstoneConductor(pos.north())) {
                        this.setDeltaMovement(0.0, vel.y, launch);
                    } else if (this.minecart.isRedstoneConductor(pos.south())) {
                        this.setDeltaMovement(0.0, vel.y, -launch);
                    }
                }
            }
        } else {
            // Unpowered upgraded rail brakes hard
            if (horiz < 0.03) {
                this.setDeltaMovement(Vec3.ZERO);
            } else {
                this.setDeltaMovement(vel.x * 0.45, 0.0, vel.z * 0.45);
            }
        }
    }
}
