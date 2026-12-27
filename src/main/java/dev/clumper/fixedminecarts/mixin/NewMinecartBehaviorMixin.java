package dev.clumper.fixedminecarts.mixin;

import dev.clumper.fixedminecarts.block.UpgradedPoweredRailBlock;
import dev.clumper.fixedminecarts.rail.MinecartEnhancementAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartBehavior;
import net.minecraft.world.entity.vehicle.minecart.NewMinecartBehavior;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ensures full compatibility when Minecraft's experimental "minecart_improvements" datapack is enabled.
 */
@Mixin(NewMinecartBehavior.class)
public abstract class NewMinecartBehaviorMixin extends MinecartBehavior {
    protected NewMinecartBehaviorMixin(AbstractMinecart minecart) {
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
            cir.setReturnValue(boosted);
        }
    }

    @Inject(method = "calculateBoostTrackSpeed", at = @At("HEAD"), cancellable = true)
    private void fm$boostUpgradedRails(Vec3 vel, BlockPos pos, BlockState state, CallbackInfoReturnable<Vec3> cir) {
        if (state.getBlock() instanceof UpgradedPoweredRailBlock upgraded && state.getValue(PoweredRailBlock.POWERED)) {
            double len = vel.length();
            if (len > 0.01) {
                double nextLen = Math.min(upgraded.getMaxSpeedBlocksPerTick(), len + upgraded.getBoostAcceleration());
                cir.setReturnValue(vel.normalize().scale(nextLen));
            } else {
                Vec3 dir = this.minecart.getRedstoneDirection(pos);
                if (dir.lengthSqr() > 0.0) {
                    cir.setReturnValue(dir.scale(upgraded.getLaunchSpeed()));
                }
            }
        }
    }

    @Inject(method = "calculateHaltTrackSpeed", at = @At("HEAD"), cancellable = true)
    private void fm$haltUnpoweredUpgradedRails(Vec3 vel, BlockState state, CallbackInfoReturnable<Vec3> cir) {
        if (state.getBlock() instanceof UpgradedPoweredRailBlock && !state.getValue(PoweredRailBlock.POWERED)) {
            cir.setReturnValue(vel.length() < 0.03 ? Vec3.ZERO : vel.scale(0.45));
        }
    }
}
