package com.tamamiou.faction.net;

import com.tamamiou.faction.FactionEditor;
import com.tamamiou.faction.FactionMod;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = FactionMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class FactionNetworking {
    private FactionNetworking() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(OpenEditorPayload.TYPE, OpenEditorPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.tamamiou.faction.client.ClientEditorHook.open(payload.json());
                    }
                }));
        registrar.playToServer(EditorActionPayload.TYPE, EditorActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) {
                        FactionEditor.handle(player, payload.action(), payload.faction(), payload.key(), payload.value());
                    }
                }));
    }

    public static void openEditor(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new OpenEditorPayload(FactionEditor.snapshot()));
    }
}
