package com.tamamiou.faction.client;

import net.minecraft.client.Minecraft;

public final class ClientEditorHook {
    private ClientEditorHook() {
    }

    public static void open(String json) {
        Minecraft.getInstance().setScreen(new FactionEditorScreen(json));
    }
}
