package com.tamamiou.faction.net;

import com.tamamiou.faction.FactionMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenEditorPayload(String json) implements CustomPacketPayload {
    public static final Type<OpenEditorPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FactionMod.MODID, "open_editor"));

    public static final StreamCodec<ByteBuf, OpenEditorPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public OpenEditorPayload decode(ByteBuf buf) {
            return new OpenEditorPayload(ByteBufCodecs.STRING_UTF8.decode(buf));
        }

        @Override
        public void encode(ByteBuf buf, OpenEditorPayload payload) {
            ByteBufCodecs.STRING_UTF8.encode(buf, payload.json());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
