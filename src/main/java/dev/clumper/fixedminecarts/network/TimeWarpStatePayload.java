package dev.clumper.fixedminecarts.network;

import dev.clumper.fixedminecarts.FixedMinecartsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> Client: syncs whether the player's current minecart is in Time Warp slow-motion
 * and displays the current cart speed (blocks/sec) for the subtle HUD indicator.
 */
public record TimeWarpStatePayload(boolean active, float speedBlocksPerSec) implements CustomPacketPayload {
    public static final Type<TimeWarpStatePayload> TYPE = new Type<>(FixedMinecartsMod.id("time_warp_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TimeWarpStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, TimeWarpStatePayload::active,
            ByteBufCodecs.FLOAT, TimeWarpStatePayload::speedBlocksPerSec,
            TimeWarpStatePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
