package net.presetspawns.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.presetspawns.PresetSpawns;

import java.util.UUID;

/** Client → server: invite this player (picked in the menu). */
public record SendInvitePayload(UUID target) implements CustomPacketPayload {
    public static final Type<SendInvitePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(PresetSpawns.MODID, "send_invite"));
    public static final StreamCodec<ByteBuf, SendInvitePayload> CODEC =
            UUIDUtil.STREAM_CODEC.map(SendInvitePayload::new, SendInvitePayload::target);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
