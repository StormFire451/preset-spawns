package net.presetspawns.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.presetspawns.PresetSpawns;

import java.util.List;
import java.util.UUID;

/** Server → client: open the partner picker. minutesLeft: -1 = no limit, 0 = you can't move (others can still join you). */
public record OpenMenuPayload(List<Entry> entries, int minutesLeft) implements CustomPacketPayload {
    public record Entry(UUID id, String name, int size, int max, boolean youMove) {
        public static final StreamCodec<ByteBuf, Entry> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Entry::id,
                ByteBufCodecs.STRING_UTF8, Entry::name,
                ByteBufCodecs.VAR_INT, Entry::size,
                ByteBufCodecs.VAR_INT, Entry::max,
                ByteBufCodecs.BOOL, Entry::youMove,
                Entry::new);
    }

    public static final Type<OpenMenuPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(PresetSpawns.MODID, "open_menu"));
    public static final StreamCodec<ByteBuf, OpenMenuPayload> CODEC = StreamCodec.composite(
            Entry.CODEC.apply(ByteBufCodecs.list()), OpenMenuPayload::entries,
            ByteBufCodecs.VAR_INT, OpenMenuPayload::minutesLeft,
            OpenMenuPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
