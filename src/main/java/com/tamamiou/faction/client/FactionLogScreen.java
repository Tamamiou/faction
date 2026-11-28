package com.tamamiou.faction.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class FactionLogScreen extends Screen {
    private final String json;
    private final String factionId;
    private final List<String> messages = new ArrayList<>();
    private int page;

    public FactionLogScreen(String json, String factionId) {
        super(Component.literal("阵营编辑器日志"));
        this.json = json;
        this.factionId = factionId;
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonArray array = root.getAsJsonArray("messages");
            if (array != null) {
                for (JsonElement element : array) {
                    messages.add(element.getAsString());
                }
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void init() {
        int x = 8;
        int y = 8;
        int w = width - 16;
        int h = height - 16;
        int perPage = Math.max(1, (h - 60) / 10);
        int maxPage = Math.max(0, (messages.size() - 1) / perPage);
        page = Math.min(page, maxPage);
        if (page > 0) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                page--;
                init();
            }).bounds(x + 8, y + h - 24, 50, 16).build());
        }
        if ((page + 1) * perPage < messages.size()) {
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                page++;
                init();
            }).bounds(x + 62, y + h - 24, 50, 16).build());
        }
        addRenderableWidget(Button.builder(Component.literal("返回"), b ->
                        Minecraft.getInstance().setScreen(new FactionEditorScreen(json, factionId)))
                .bounds(x + w - 80, y + h - 24, 72, 16).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = 8;
        int y = 8;
        int w = width - 16;
        int h = height - 16;
        graphics.fill(0, 0, width, height, 0xFF0B0B12);
        graphics.fill(x, y, x + w, y + h, 0xFF12121C);
        graphics.drawString(font, "本次世界 · 阵营编辑器日志", x + 8, y + 6, 0xFFFFFF, false);
        int perPage = Math.max(1, (h - 60) / 10);
        int line = 0;
        for (int i = page * perPage; i < messages.size() && line < perPage; i++, line++) {
            graphics.drawString(font, messages.get(i), x + 8, y + 24 + line * 10, 0xCCCCCC, false);
        }
        if (messages.isEmpty()) {
            graphics.drawString(font, "暂无提示", x + 8, y + 30, 0x777777, false);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
