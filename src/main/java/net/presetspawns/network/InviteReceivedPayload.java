package net.presetspawns.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.presetspawns.PresetSpawns;

import java.util.UUID;

/** Server → client: someone invited you. youMove = accepting moves you to their spawn. */
public record InviteReceivedPayload(UUID from, String fromName, boolean youMove) implements CustomPacketPayload {
    public static final Type<InviteReceivedPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(PresetSpawns.MODID, "invite_received"));
    public static final StreamCodec<ByteBuf, InviteReceivedPayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, InviteReceivedPayload::from,
            ByteBufCodecs.STRING_UTF8, InviteReceivedPayload::fromName,
            ByteBufCodecs.BOOL, InviteReceivedPayload::youMove,
            InviteReceivedPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
