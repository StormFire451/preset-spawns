package net.presetspawns.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.presetspawns.PresetSpawns;

import java.util.UUID;

/** Client → server: answer to an invite popup. */
public record RespondPayload(UUID from, boolean accept) implements CustomPacketPayload {
    public static final Type<RespondPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(PresetSpawns.MODID, "respond"));
    public static final StreamCodec<ByteBuf, RespondPayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, RespondPayload::from,
            ByteBufCodecs.BOOL, RespondPayload::accept,
            RespondPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
