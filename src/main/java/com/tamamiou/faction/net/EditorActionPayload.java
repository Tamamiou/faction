package com.tamamiou.faction.net;

import com.tamamiou.faction.FactionMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record EditorActionPayload(String action, String faction, String key, String value)
        implements CustomPacketPayload {
    public static final Type<EditorActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FactionMod.MODID, "editor_action"));

    public static final StreamCodec<ByteBuf, EditorActionPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public EditorActionPayload decode(ByteBuf buf) {
            return new EditorActionPayload(
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf));
        }

        @Override
        public void encode(ByteBuf buf, EditorActionPayload payload) {
            ByteBufCodecs.STRING_UTF8.encode(buf, payload.action());
            ByteBufCodecs.STRING_UTF8.encode(buf, payload.faction());
            ByteBufCodecs.STRING_UTF8.encode(buf, payload.key());
            ByteBufCodecs.STRING_UTF8.encode(buf, payload.value());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
