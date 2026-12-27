package dev.clumper.fixedminecarts.network;

import dev.clumper.fixedminecarts.rail.MinecartEnhancementAccess;
import dev.clumper.fixedminecarts.rail.TrackJumpHandler;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;

public final class ModNetworking {
    public static void registerCommon() {
        PayloadTypeRegistry.serverboundPlay().register(TrackJumpPayload.TYPE, TrackJumpPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(TimeWarpResumePayload.TYPE, TimeWarpResumePayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TimeWarpStatePayload.TYPE, TimeWarpStatePayload.STREAM_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(TrackJumpPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> TrackJumpHandler.handleTrackJump(player, payload.dirX(), payload.dirZ()));
        });

        ServerPlayNetworking.registerGlobalReceiver(TimeWarpResumePayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            int clampedDelay = Math.max(0, Math.min(10, payload.delayTicks()));
            context.server().execute(() -> {
                if (player.getVehicle() instanceof AbstractMinecart cart && cart instanceof MinecartEnhancementAccess access) {
                    if (access.fm$isTimeWarped()) {
                        access.fm$requestTimeWarpResume(clampedDelay);
                    }
                }
            });
        });
    }

    public static void sendTimeWarpState(ServerPlayer player, boolean active, double speedBlocksPerTick) {
        if (ServerPlayNetworking.canSend(player, TimeWarpStatePayload.TYPE)) {
            ServerPlayNetworking.send(player, new TimeWarpStatePayload(active, (float) (speedBlocksPerTick * 20.0)));
        }
    }

    private ModNetworking() {
    }
}
