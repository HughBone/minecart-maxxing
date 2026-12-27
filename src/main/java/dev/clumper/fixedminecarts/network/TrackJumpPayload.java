package dev.clumper.fixedminecarts.network;

import dev.clumper.fixedminecarts.FixedMinecartsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> Server: player pressed WASD while riding a minecart to hop onto a parallel track.
 */
public record TrackJumpPayload(float dirX, float dirZ) implements CustomPacketPayload {
    public static final Type<TrackJumpPayload> TYPE = new Type<>(FixedMinecartsMod.id("track_jump"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TrackJumpPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, TrackJumpPayload::dirX,
            ByteBufCodecs.FLOAT, TrackJumpPayload::dirZ,
            TrackJumpPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
