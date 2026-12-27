package dev.clumper.fixedminecarts.rail;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

/**
 * Mario Kart World-style parallel track jumping!
 * Projects the player's WASD camera-relative directional intent perpendicular to the current rail,
 * locates a parallel rail within 1..6 blocks sideways (and +/-2 vertically), and launches a clean parabolic hop.
 */
public final class TrackJumpHandler {
    private static final int MAX_LATERAL_SEARCH = 6;
    private static final int[] VERTICAL_OFFSETS = {0, 1, -1, 2, -2};

    public static void register() {
        // Handler invoked directly from ModNetworking
    }

    public static void handleTrackJump(ServerPlayer player, float rawDirX, float rawDirZ) {
        if (!(player.getVehicle() instanceof AbstractMinecart cart)
                || !(cart instanceof MinecartEnhancementAccess access)) {
            return;
        }
        if (access.fm$isTrackJumping() || access.fm$getJumpCooldown() > 0) {
            return;
        }

        double inputLen = Math.hypot(rawDirX, rawDirZ);
        if (inputLen < 0.1) {
            return;
        }
        double inX = rawDirX / inputLen;
        double inZ = rawDirZ / inputLen;

        ServerLevel level = player.level();
        BlockPos railPos = cart.getCurrentBlockPosOrRailBelow();
        BlockState railState = level.getBlockState(railPos);
        if (!BaseRailBlock.isRail(railState)) {
            return;
        }

        RailShape shape = railState.getValue(((BaseRailBlock) railState.getBlock()).getShapeProperty());
        Direction.Axis trackAxis = getTrackAxis(shape, cart.getDeltaMovement());
        if (trackAxis == null) {
            return;
        }

        // Lateral axis is perpendicular to track travel axis
        int latStepX = 0;
        int latStepZ = 0;
        if (trackAxis == Direction.Axis.X) {
            // Track runs East-West, so parallel tracks sit North (-Z) or South (+Z)
            if (Math.abs(inZ) < 0.35) {
                return;
            }
            latStepZ = inZ > 0 ? 1 : -1;
        } else {
            // Track runs North-South, so parallel tracks sit West (-X) or East (+X)
            if (Math.abs(inX) < 0.35) {
                return;
            }
            latStepX = inX > 0 ? 1 : -1;
        }

        // Preserve forward travel direction along the track axis so the cart hops diagonally forward like MKW
        Vec3 vel = cart.getDeltaMovement();
        int forwardLeadX = 0;
        int forwardLeadZ = 0;
        if (trackAxis == Direction.Axis.X) {
            double speedX = vel.x;
            forwardLeadX = (int) Math.round(Math.max(-3.0, Math.min(3.0, speedX * 4.0)));
        } else {
            double speedZ = vel.z;
            forwardLeadZ = (int) Math.round(Math.max(-3.0, Math.min(3.0, speedZ * 4.0)));
        }

        BlockPos targetRail = findParallelRail(level, railPos, latStepX, latStepZ, forwardLeadX, forwardLeadZ, trackAxis);
        if (targetRail == null) {
            return;
        }

        double lateralDist = Math.abs((targetRail.getX() - railPos.getX()) * latStepX
                + (targetRail.getZ() - railPos.getZ()) * latStepZ);
        double arcHeight = 0.85 + lateralDist * 0.16;

        // If the cart was in Time Warp, cancel Time Warp cleanly before jumping
        if (access.fm$isTimeWarped()) {
            access.fm$cancelTimeWarp(true);
        }

        // Ensure forward velocity stays crisp along the track axis
        Vec3 forwardVel = cart.getDeltaMovement();
        if (Math.hypot(forwardVel.x, forwardVel.z) < 0.25) {
            Vec3 look = player.getLookAngle();
            if (trackAxis == Direction.Axis.X) {
                forwardVel = new Vec3(look.x >= 0 ? 0.35 : -0.35, 0.0, 0.0);
            } else {
                forwardVel = new Vec3(0.0, 0.0, look.z >= 0 ? 0.35 : -0.35);
            }
        }

        if (access.fm$startTrackJump(targetRail, forwardVel, arcHeight)) {
            level.playSound(
                    null,
                    cart.getX(), cart.getY(), cart.getZ(),
                    SoundEvents.BREEZE_JUMP,
                    SoundSource.PLAYERS,
                    0.85f,
                    1.25f
            );
            level.sendParticles(
                    ParticleTypes.CLOUD,
                    cart.getX(), cart.getY() + 0.2, cart.getZ(),
                    10,
                    0.25, 0.1, 0.25,
                    0.06
            );
        }
    }

    private static Direction.Axis getTrackAxis(RailShape shape, Vec3 vel) {
        return switch (shape) {
            case EAST_WEST, ASCENDING_EAST, ASCENDING_WEST -> Direction.Axis.X;
            case NORTH_SOUTH, ASCENDING_NORTH, ASCENDING_SOUTH -> Direction.Axis.Z;
            default -> {
                if (Math.abs(vel.x) >= Math.abs(vel.z)) {
                    yield Direction.Axis.X;
                }
                yield Direction.Axis.Z;
            }
        };
    }

    private static BlockPos findParallelRail(
            ServerLevel level,
            BlockPos origin,
            int latStepX,
            int latStepZ,
            int forwardLeadX,
            int forwardLeadZ,
            Direction.Axis trackAxis
    ) {
        // First search with natural forward lead so high-speed jumps feel diagonal and responsive,
        // then fall back to adjacent (0 lead) if the parallel track is short.
        int[] leadScale = {1, 0};
        for (int scale : leadScale) {
            int fX = forwardLeadX * scale;
            int fZ = forwardLeadZ * scale;
            for (int dist = 1; dist <= MAX_LATERAL_SEARCH; dist++) {
                for (int dy : VERTICAL_OFFSETS) {
                    BlockPos candidate = origin.offset(
                            latStepX * dist + fX,
                            dy,
                            latStepZ * dist + fZ
                    );
                    BlockState candidateState = level.getBlockState(candidate);
                    if (BaseRailBlock.isRail(candidateState)) {
                        // Also allow slight adjustment: check that candidate rail isn't blocked right above it
                        if (!level.getBlockState(candidate.above()).isSuffocating(level, candidate.above())) {
                            // Prefer parallel rails aligned on the same axis, or any rail at that spot
                            RailShape candidateShape = candidateState.getValue(
                                    ((BaseRailBlock) candidateState.getBlock()).getShapeProperty());
                            Direction.Axis candAxis = getTrackAxis(candidateShape, Vec3.ZERO);
                            if (candAxis == trackAxis || dist >= 1) {
                                return candidate;
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    private TrackJumpHandler() {
    }
}
