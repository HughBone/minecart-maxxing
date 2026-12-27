package dev.clumper.fixedminecarts.mixin;

import dev.clumper.fixedminecarts.block.ModBlocks;
import dev.clumper.fixedminecarts.block.TimeWarpRailBlock;
import dev.clumper.fixedminecarts.block.UpgradedPoweredRailBlock;
import dev.clumper.fixedminecarts.network.ModNetworking;
import dev.clumper.fixedminecarts.rail.MinecartEnhancementAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractMinecart.class)
public abstract class AbstractMinecartMixin implements MinecartEnhancementAccess {
    @Unique
    private double fm$boostedMaxSpeed = ModBlocks.VANILLA_MAX_SPEED;
    @Unique
    private int fm$boostHoldTicks = 0;

    // Time Warp state
    @Unique
    private boolean fm$timeWarped = false;
    @Unique
    private Vec3 fm$preWarpVelocity = Vec3.ZERO;
    @Unique
    private BlockPos fm$warpRailPos = null;
    @Unique
    private BlockPos fm$lastWarpRailPos = null;
    @Unique
    private int fm$warpCooldownTicks = 0;
    @Unique
    private int fm$warpTicksRemaining = 0;
    @Unique
    private int fm$resumeDelayTicks = -1;

    // Mario Kart World Track Jump state
    @Unique
    private boolean fm$trackJumping = false;
    @Unique
    private Vec3 fm$jumpStartPos = Vec3.ZERO;
    @Unique
    private Vec3 fm$jumpTargetPos = Vec3.ZERO;
    @Unique
    private BlockPos fm$jumpTargetRailPos = null;
    @Unique
    private Vec3 fm$jumpForwardVel = Vec3.ZERO;
    @Unique
    private double fm$jumpArcHeight = 1.0;
    @Unique
    private int fm$jumpElapsedTicks = 0;
    @Unique
    private static final int FM$JUMP_DURATION_TICKS = 7;
    @Unique
    private int fm$jumpCooldownTicks = 0;

    @Override
    public double fm$getBoostedMaxSpeed() {
        return fm$boostedMaxSpeed;
    }

    @Override
    public void fm$applyBoostSpeed(double maxSpeedBlocksPerTick, int holdTicks) {
        if (maxSpeedBlocksPerTick > fm$boostedMaxSpeed) {
            fm$boostedMaxSpeed = maxSpeedBlocksPerTick;
        }
        fm$boostHoldTicks = Math.max(fm$boostHoldTicks, holdTicks);
    }

    @Override
    public boolean fm$isTimeWarped() {
        return fm$timeWarped;
    }

    @Override
    public boolean fm$canTriggerTimeWarp(BlockPos railPos) {
        if (fm$timeWarped || fm$trackJumping) {
            return false;
        }
        if (fm$warpCooldownTicks > 0 && railPos.equals(fm$lastWarpRailPos)) {
            return false;
        }
        return fm$warpCooldownTicks <= 5;
    }

    @Override
    public void fm$enterTimeWarp(BlockPos railPos, Vec3 preWarpVelocity) {
        AbstractMinecart self = (AbstractMinecart) (Object) this;
        fm$timeWarped = true;
        fm$warpRailPos = railPos.immutable();
        fm$lastWarpRailPos = fm$warpRailPos;
        fm$warpTicksRemaining = 160; // up to 8 seconds of slow-mo decision time
        fm$resumeDelayTicks = -1;

        double horiz = Math.hypot(preWarpVelocity.x, preWarpVelocity.z);
        if (horiz < 0.35) {
            // Guarantee a clean forward speed when resuming
            double yawRad = Math.toRadians(self.getYRot());
            double fallbackSpeed = Math.max(0.4, fm$boostedMaxSpeed * 0.75);
            if (horiz > 0.01) {
                fm$preWarpVelocity = new Vec3(
                        preWarpVelocity.x / horiz * fallbackSpeed,
                        0.0,
                        preWarpVelocity.z / horiz * fallbackSpeed
                );
            } else {
                fm$preWarpVelocity = new Vec3(-Math.sin(yawRad) * fallbackSpeed, 0.0, Math.cos(yawRad) * fallbackSpeed);
            }
        } else {
            fm$preWarpVelocity = new Vec3(preWarpVelocity.x, 0.0, preWarpVelocity.z);
        }

        // Slow cart smoothly into bullet-time crawl
        double savedHoriz = Math.max(0.01, Math.hypot(fm$preWarpVelocity.x, fm$preWarpVelocity.z));
        self.setDeltaMovement(
                fm$preWarpVelocity.x / savedHoriz * 0.04,
                0.0,
                fm$preWarpVelocity.z / savedHoriz * 0.04
        );

        if (self.level() instanceof ServerLevel serverLevel) {
            setTimeWarpRailActive(serverLevel, fm$warpRailPos, true);
            serverLevel.playSound(
                    null,
                    self.getX(), self.getY(), self.getZ(),
                    SoundEvents.AMETHYST_BLOCK_RESONATE,
                    SoundSource.BLOCKS,
                    0.9f,
                    0.55f
            );
            serverLevel.sendParticles(
                    ParticleTypes.END_ROD,
                    self.getX(), self.getY() + 0.5, self.getZ(),
                    16,
                    0.4, 0.3, 0.4,
                    0.04
            );
            ServerPlayer rider = fm$getRiderPlayer(self);
            if (rider != null) {
                ModNetworking.sendTimeWarpState(rider, true, savedHoriz);
            }
        }
    }

    @Override
    public void fm$requestTimeWarpResume(int delayTicks) {
        if (!fm$timeWarped) {
            return;
        }
        if (delayTicks <= 0) {
            fm$cancelTimeWarp(true);
        } else if (fm$resumeDelayTicks < 0 || delayTicks < fm$resumeDelayTicks) {
            fm$resumeDelayTicks = delayTicks;
        }
    }

    @Override
    public void fm$cancelTimeWarp(boolean restoreSpeed) {
        if (!fm$timeWarped) {
            return;
        }
        AbstractMinecart self = (AbstractMinecart) (Object) this;
        fm$timeWarped = false;
        fm$resumeDelayTicks = -1;
        fm$warpCooldownTicks = 28;

        if (self.level() instanceof ServerLevel serverLevel) {
            if (fm$warpRailPos != null) {
                setTimeWarpRailActive(serverLevel, fm$warpRailPos, false);
            }
            if (restoreSpeed) {
                self.setDeltaMovement(fm$preWarpVelocity);
                double restoredSpeed = Math.hypot(fm$preWarpVelocity.x, fm$preWarpVelocity.z);
                if (restoredSpeed > fm$boostedMaxSpeed) {
                    fm$applyBoostSpeed(restoredSpeed, 100);
                }
                serverLevel.playSound(
                        null,
                        self.getX(), self.getY(), self.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.BLOCKS,
                        1.0f,
                        1.65f
                );
                serverLevel.sendParticles(
                        ParticleTypes.ELECTRIC_SPARK,
                        self.getX(), self.getY() + 0.4, self.getZ(),
                        18,
                        0.35, 0.25, 0.35,
                        0.08
                );
            }
            ServerPlayer rider = fm$getRiderPlayer(self);
            if (rider != null) {
                ModNetworking.sendTimeWarpState(rider, false, Math.hypot(self.getDeltaMovement().x, self.getDeltaMovement().z));
            }
        }
        fm$warpRailPos = null;
    }

    @Override
    public boolean fm$isTrackJumping() {
        return fm$trackJumping;
    }

    @Override
    public int fm$getJumpCooldown() {
        return fm$jumpCooldownTicks;
    }

    @Override
    public boolean fm$startTrackJump(BlockPos targetRailPos, Vec3 forwardVelocity, double arcHeight) {
        AbstractMinecart self = (AbstractMinecart) (Object) this;
        fm$trackJumping = true;
        fm$jumpStartPos = self.position();
        fm$jumpTargetRailPos = targetRailPos.immutable();
        fm$jumpTargetPos = new Vec3(
                targetRailPos.getX() + 0.5,
                targetRailPos.getY() + 0.0625,
                targetRailPos.getZ() + 0.5
        );
        fm$jumpForwardVel = new Vec3(forwardVelocity.x, 0.0, forwardVelocity.z);
        fm$jumpArcHeight = arcHeight;
        fm$jumpElapsedTicks = 0;
        fm$jumpCooldownTicks = FM$JUMP_DURATION_TICKS + 4;
        return true;
    }

    @Override
    public void fm$stepTrackJump(ServerLevel level) {
        AbstractMinecart self = (AbstractMinecart) (Object) this;
        fm$jumpElapsedTicks++;
        double t = Math.min(1.0, (double) fm$jumpElapsedTicks / (double) FM$JUMP_DURATION_TICKS);

        double x = Mth.lerp(t, fm$jumpStartPos.x, fm$jumpTargetPos.x);
        double z = Mth.lerp(t, fm$jumpStartPos.z, fm$jumpTargetPos.z);
        double linearY = Mth.lerp(t, fm$jumpStartPos.y, fm$jumpTargetPos.y);
        double parabola = 4.0 * t * (1.0 - t) * fm$jumpArcHeight;
        double y = linearY + parabola;

        Vec3 prevPos = self.position();
        self.setPos(x, y, z);
        self.setDeltaMovement(x - prevPos.x, y - prevPos.y, z - prevPos.z);
        self.resetFallDistance();
        self.syncVelocity = true;
        self.syncPosition = true;

        if (fm$jumpElapsedTicks % 2 == 0) {
            level.sendParticles(
                    ParticleTypes.ELECTRIC_SPARK,
                    x, y + 0.1, z,
                    3, 0.15, 0.05, 0.15, 0.02
            );
        }

        if (fm$jumpElapsedTicks >= FM$JUMP_DURATION_TICKS) {
            fm$trackJumping = false;
            self.setPos(fm$jumpTargetPos.x, fm$jumpTargetPos.y, fm$jumpTargetPos.z);
            self.setOnRails(true);

            // Mario Kart World mini-turbo landing boost (+12% speed burst!)
            Vec3 landingVel = fm$jumpForwardVel.scale(1.12);
            double landingSpeed = Math.hypot(landingVel.x, landingVel.z);
            double cap = Math.max(ModBlocks.NETHERITE_MAX_SPEED, fm$boostedMaxSpeed * 1.12);
            if (landingSpeed > cap) {
                landingVel = landingVel.scale(cap / landingSpeed);
                landingSpeed = cap;
            }
            if (landingSpeed > fm$boostedMaxSpeed) {
                fm$applyBoostSpeed(landingSpeed, 30);
            }
            self.setDeltaMovement(landingVel);
            self.syncVelocity = true;
        self.syncPosition = true;

            level.playSound(
                    null,
                    fm$jumpTargetPos.x, fm$jumpTargetPos.y, fm$jumpTargetPos.z,
                    SoundEvents.GRINDSTONE_USE,
                    SoundSource.PLAYERS,
                    0.95f,
                    1.35f
            );
            level.sendParticles(
                    ParticleTypes.CRIT,
                    fm$jumpTargetPos.x, fm$jumpTargetPos.y + 0.15, fm$jumpTargetPos.z,
                    12, 0.25, 0.1, 0.25, 0.06
            );
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void fm$onTickHead(CallbackInfo ci) {
        AbstractMinecart self = (AbstractMinecart) (Object) this;
        if (!(self.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        if (fm$jumpCooldownTicks > 0) {
            fm$jumpCooldownTicks--;
        }
        if (fm$warpCooldownTicks > 0) {
            fm$warpCooldownTicks--;
        }

        if (fm$trackJumping) {
            return;
        }

        BlockPos railPos = self.getCurrentBlockPosOrRailBelow();
        BlockState railState = serverLevel.getBlockState(railPos);
        ServerPlayer rider = fm$getRiderPlayer(self);

        // 1. Upgraded Powered Rail detection & speed tier activation
        if (railState.getBlock() instanceof UpgradedPoweredRailBlock upgraded) {
            if (railState.getValue(PoweredRailBlock.POWERED)) {
                fm$applyBoostSpeed(upgraded.getMaxSpeedBlocksPerTick(), 140);
                if (self.tickCount % 2 == 0 && Math.hypot(self.getDeltaMovement().x, self.getDeltaMovement().z) > 0.3) {
                    serverLevel.sendParticles(
                            upgraded.isNetheriteTier() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.GLOW,
                            self.getX(), self.getY() + 0.2, self.getZ(),
                            upgraded.isNetheriteTier() ? 3 : 2,
                            0.2, 0.1, 0.2,
                            0.01
                    );
                }
            } else {
                // Unpowered upgraded rail brakes immediately
                fm$boostHoldTicks = 0;
                fm$boostedMaxSpeed = ModBlocks.VANILLA_MAX_SPEED;
            }
        } else {
            // Hold boosted speed across regular rails, then gently decay
            if (fm$boostHoldTicks > 0) {
                fm$boostHoldTicks--;
            } else if (fm$boostedMaxSpeed > ModBlocks.VANILLA_MAX_SPEED) {
                fm$boostedMaxSpeed = Math.max(ModBlocks.VANILLA_MAX_SPEED, fm$boostedMaxSpeed - 0.012);
            }
        }

        // 2. Time Warp Rail trigger & bullet-time management
        if (railState.getBlock() instanceof TimeWarpRailBlock && rider != null && fm$canTriggerTimeWarp(railPos)) {
            fm$enterTimeWarp(railPos, self.getDeltaMovement());
        }

        if (fm$timeWarped) {
            if (rider == null) {
                fm$cancelTimeWarp(false);
                return;
            }
            if (fm$resumeDelayTicks >= 0) {
                fm$resumeDelayTicks--;
                if (fm$resumeDelayTicks < 0) {
                    fm$cancelTimeWarp(true);
                    return;
                }
            }
            fm$warpTicksRemaining--;
            if (fm$warpTicksRemaining <= 0) {
                fm$cancelTimeWarp(true);
                return;
            }
            // Keep cart creeping smoothly at dramatic slow-motion speed
            Vec3 current = self.getDeltaMovement();
            double curHoriz = Math.hypot(current.x, current.z);
            if (curHoriz > 0.045) {
                self.setDeltaMovement(current.x / curHoriz * 0.04, current.y, current.z / curHoriz * 0.04);
            }
            if (self.tickCount % 3 == 0) {
                serverLevel.sendParticles(
                        ParticleTypes.PORTAL,
                        self.getX(), self.getY() + 0.4, self.getZ(),
                        4, 0.35, 0.25, 0.35, 0.02
                );
            }
        }

        // Periodic speed HUD sync when riding fast
        if (rider != null && self.tickCount % 4 == 0 && !fm$timeWarped) {
            double speed = Math.hypot(self.getDeltaMovement().x, self.getDeltaMovement().z);
            ModNetworking.sendTimeWarpState(rider, false, speed);
        }
    }

    @Unique
    private static ServerPlayer fm$getRiderPlayer(AbstractMinecart cart) {
        Entity passenger = cart.getFirstPassenger();
        return passenger instanceof ServerPlayer sp ? sp : null;
    }

    @Unique
    private static void setTimeWarpRailActive(ServerLevel level, BlockPos pos, boolean active) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TimeWarpRailBlock && state.getValue(TimeWarpRailBlock.ACTIVE) != active) {
            level.setBlockAndUpdate(pos, state.setValue(TimeWarpRailBlock.ACTIVE, active));
        }
    }
}
