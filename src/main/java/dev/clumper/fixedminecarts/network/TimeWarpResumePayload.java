package dev.clumper.fixedminecarts.network;

import dev.clumper.fixedminecarts.FixedMinecartsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> Server: player right-clicked while in Time Warp to resume normal minecart speed.
 * delayTicks > 0 gives a just-clicked redstone button/lever time to flip the junction first.
 */
public record TimeWarpResumePayload(int delayTicks) implements CustomPacketPayload {
    public static final Type<TimeWarpResumePayload> TYPE = new Type<>(FixedMinecartsMod.id("time_warp_resume"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TimeWarpResumePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TimeWarpResumePayload::delayTicks,
            TimeWarpResumePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
