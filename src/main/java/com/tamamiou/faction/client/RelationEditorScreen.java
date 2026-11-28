package com.tamamiou.faction.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tamamiou.faction.net.EditorActionPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class RelationEditorScreen extends Screen {
    private final String json;
    private final String factionId;
    private final List<Faction> factions = new ArrayList<>();
    private final List<Relation> relations = new ArrayList<>();
    private final java.util.Map<String, String> names = new java.util.HashMap<>();
    private String filter = "";
    private String target;
    private EditBox search;
    private int x;
    private int y;
    private int w;
    private int h;

    public RelationEditorScreen(String json, String factionId) {
        super(Component.literal("关系管理"));
        this.json = json;
        this.factionId = factionId;
        parse();
    }

    private void parse() {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonArray f = root.getAsJsonArray("factions");
            if (f != null) {
                for (JsonElement e : f) {
                    JsonObject o = e.getAsJsonObject();
                    Faction faction = new Faction();
                    faction.id = o.get("id").getAsString();
                    faction.name = o.has("name") ? o.get("name").getAsString() : faction.id;
                    factions.add(faction);
                    names.put(faction.id, faction.name);
                }
            }
            JsonArray r = root.getAsJsonArray("relations");
            if (r != null) {
                for (JsonElement e : r) {
                    JsonObject o = e.getAsJsonObject();
                    Relation rel = new Relation();
                    rel.a = o.get("a").getAsString();
                    rel.b = o.get("b").getAsString();
                    rel.type = o.has("type") ? o.get("type").getAsString() : "hostile";
                    rel.priority = o.has("priority") ? o.get("priority").getAsInt() : 0;
                    relations.add(rel);
                }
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
        search = new EditBox(font, x + 8, y + 26, Math.min(220, w / 2), 16, Component.literal("搜索名称或 ID"));
        search.setValue(filter);
        search.setResponder(value -> {
            filter = value;
            init();
        });
        addRenderableWidget(search);

        int listY = y + 58;
        int row = 18;
        int max = Math.max(1, (y + h - 54 - listY) / row);
        int count = 0;
        for (Faction faction : factions) {
            if (faction.id.equals(factionId)) continue;
            if (!filter.isBlank()) {
                String q = filter.toLowerCase();
                if (!faction.id.toLowerCase().contains(q) && !faction.name.toLowerCase().contains(q)) continue;
            }
            if (count >= max) break;
            addRenderableWidget(Button.builder(Component.literal(faction.name + "  [" + faction.id + "]"), b -> target = faction.id)
                    .bounds(x + 8, listY + count * row, Math.max(150, w / 2), 16).build());
            count++;
        }

        int bx = x + w - 110;
        addRenderableWidget(Button.builder(Component.literal("敌对"), b -> set("hostile"))
                .bounds(bx, y + 46, 100, 18).build());
        addRenderableWidget(Button.builder(Component.literal("友好"), b -> set("friendly"))
                .bounds(bx, y + 68, 100, 18).build());
        addRenderableWidget(Button.builder(Component.literal("中立"), b -> set("neutral"))
                .bounds(bx, y + 90, 100, 18).build());
        addRenderableWidget(Button.builder(Component.literal("返回"), b ->
                        net.minecraft.client.Minecraft.getInstance().setScreen(new FactionEditorScreen(json, factionId)))
                .bounds(bx, y + h - 24, 100, 18).build());
        if (search != null) {
            search.setFocused(true);
        }
    }

    private void set(String type) {
        if (target == null) return;
        PacketDistributor.sendToServer(new EditorActionPayload("relation", factionId, target, type));
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xFF0B0B12);
        graphics.fill(x, y, x + w, y + h, 0xFF12121C);
        graphics.drawString(font, "关系管理 · " + factionId, x + 8, y + 6, 0xFFFFFF, false);
        graphics.drawString(font, "左键选择目标阵营：" + (target == null ? "未选择" : name(target)), x + 8, y + 44, 0xAAAAAA, false);
        graphics.drawString(font, "完整关系：", x + 8, y + h - 92, 0xCCCCCC, false);
        int line = 0;
        int maxLines = Math.max(1, (h - 100) / 11);
        for (Relation rel : relations) {
            if (!rel.a.equals(factionId) && !rel.b.equals(factionId)) continue;
            if (line >= maxLines) break;
            graphics.drawString(font, name(rel.a) + " <-> " + name(rel.b) + "  " + typeName(rel.type) + "  " + rel.priority,
                    x + 8, y + h - 80 + line * 11, 0xCC6666, false);
            line++;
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

    private String name(String id) {
        return names.getOrDefault(id, id);
    }

    private static String typeName(String type) {
        return switch (type) {
            case "hostile" -> "敌对";
            case "friendly" -> "友好";
            default -> "中立";
        };
    }

    private static final class Faction {
        String id;
        String name;
    }

    private static final class Relation {
        String a;
        String b;
        String type;
        int priority;
    }
}
