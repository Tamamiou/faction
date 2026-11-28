package com.tamamiou.faction.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tamamiou.faction.net.EditorActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class FactionPickerScreen extends Screen {
    private final String json;
    private final String factionId;
    private final List<Row> rows = new ArrayList<>();
    private String filter = "";
    private int page;
    private int x;
    private int y;
    private int w;
    private int h;
    private EditBox search;

    public FactionPickerScreen(String json, String factionId) {
        super(Component.literal("选择父级阵营"));
        this.json = json;
        this.factionId = factionId;
        parse();
    }

    private void parse() {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonArray array = root.getAsJsonArray("factions");
            if (array == null) return;
            for (JsonElement element : array) {
                JsonObject object = element.getAsJsonObject();
                String id = object.get("id").getAsString();
                if (id.equals(factionId)) continue;
                Row row = new Row();
                row.id = id;
                row.name = object.has("name") ? object.get("name").getAsString() : id;
                rows.add(row);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void init() {
        x = 8;
        y = 8;
        w = width - 16;
        h = height - 16;
        clearWidgets();
        search = new EditBox(font, x + 8, y + 26, Math.max(120, w / 2), 16, Component.literal("搜索名称或 ID"));
        search.setValue(filter);
        search.setResponder(value -> {
            filter = value;
            page = 0;
            init();
        });
        addRenderableWidget(search);

        List<Row> filtered = rows.stream()
                .filter(row -> filter.isBlank()
                        || row.id.toLowerCase().contains(filter.toLowerCase())
                        || row.name.toLowerCase().contains(filter.toLowerCase()))
                .toList();
        int listY = y + 52;
        int rowH = 20;
        int max = Math.max(1, (y + h - 30 - listY) / rowH);
        page = Math.min(page, Math.max(0, (filtered.size() - 1) / max));
        for (int i = page * max; i < filtered.size() && i < (page + 1) * max; i++) {
            Row row = filtered.get(i);
            addRenderableWidget(Button.builder(Component.literal(row.name + "  [" + row.id + "]"), b -> {
                PacketDistributor.sendToServer(new EditorActionPayload("set_rank_parent", factionId, row.id, ""));
                Minecraft.getInstance().setScreen(new FactionEditorScreen(json, factionId));
            }).bounds(x + 8, listY + (i - page * max) * rowH, w - 16, 16).build());
        }
        if (page > 0) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                page--;
                init();
            }).bounds(x + 8, y + h - 24, 40, 16).build());
        }
        if ((page + 1) * max < filtered.size()) {
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                page++;
                init();
            }).bounds(x + 52, y + h - 24, 40, 16).build());
        }
        addRenderableWidget(Button.builder(Component.literal("返回"), b ->
                        Minecraft.getInstance().setScreen(new FactionEditorScreen(json, factionId)))
                .bounds(x + w - 70, y + h - 24, 70, 16).build());
        search.setFocused(true);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xFF0B0B12);
        graphics.fill(x, y, x + w, y + h, 0xFF12121C);
        graphics.drawString(font, "选择父级阵营 · " + factionId, x + 8, y + 6, 0xFFFFFF, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class Row {
        String id;
        String name;
    }
}
