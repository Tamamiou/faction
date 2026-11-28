package com.tamamiou.faction.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tamamiou.faction.net.EditorActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class ParentScreen extends Screen {
    private final String json;
    private final String factionId;
    private final List<Row> rows = new ArrayList<>();

    public ParentScreen(String json, String factionId) {
        super(Component.literal("父级关系"));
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
                Row row = new Row();
                row.id = object.get("id").getAsString();
                row.name = object.has("name") ? object.get("name").getAsString() : row.id;
                row.parent = object.has("rank_parent") ? object.get("rank_parent").getAsString() : null;
                rows.add(row);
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
        addRenderableWidget(Button.builder(Component.literal("选择父级"), b ->
                        Minecraft.getInstance().setScreen(new FactionPickerScreen(json, factionId)))
                .bounds(x + 8, y + h - 24, 120, 18).build());
        addRenderableWidget(Button.builder(Component.literal("清除父级"), b -> {
            PacketDistributor.sendToServer(new EditorActionPayload("set_rank_parent", factionId, "", ""));
            Minecraft.getInstance().setScreen(new FactionEditorScreen(json, factionId));
        }).bounds(x + 132, y + h - 24, 120, 18).build());
        addRenderableWidget(Button.builder(Component.literal("返回"), b ->
                        Minecraft.getInstance().setScreen(new FactionEditorScreen(json, factionId)))
                .bounds(x + w - 80, y + h - 24, 72, 18).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = 8;
        int y = 8;
        int w = width - 16;
        int h = height - 16;
        graphics.fill(0, 0, width, height, 0xFF0B0B12);
        graphics.fill(x, y, x + w, y + h, 0xFF12121C);
        Row self = find(factionId);
        graphics.drawString(font, "父级关系 · " + (self == null ? factionId : self.name),
                x + 8, y + 6, 0xFFFFFF, false);
        int lineY = y + 28;
        lineY = drawWrapped(graphics, "父级: " + names(ancestors(self)), x + 8, lineY, w - 16, 0xCCCCCC);
        lineY += 4;
        drawWrapped(graphics, "子级: " + names(descendants(self)), x + 8, lineY, w - 16, 0xCCCCCC);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private int drawWrapped(GuiGraphics graphics, String text, int x, int y, int width, int color) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (font.width(line.toString() + c) > width && !line.isEmpty()) {
                graphics.drawString(font, line.toString(), x, y, color, false);
                y += 10;
                line.setLength(0);
            }
            line.append(c);
        }
        if (!line.isEmpty()) {
            graphics.drawString(font, line.toString(), x, y, color, false);
            y += 10;
        }
        return y;
    }

    private String names(List<String> names) {
        return names.isEmpty() ? "无" : String.join(", ", names);
    }

    private List<String> ancestors(Row self) {
        List<String> names = new ArrayList<>();
        if (self == null) return names;
        String parent = self.parent;
        for (int i = 0; i < 64 && parent != null; i++) {
            Row row = find(parent);
            if (row == null || names.contains(row.name)) break;
            names.add(row.name);
            parent = row.parent;
        }
        return names;
    }

    private List<String> descendants(Row self) {
        List<String> names = new ArrayList<>();
        if (self == null) return names;
        for (Row row : rows) {
            if (!row.id.equals(self.id) && hasAncestor(row, self.id)) {
                names.add(row.name);
            }
        }
        return names;
    }

    private boolean hasAncestor(Row row, String id) {
        String parent = row.parent;
        for (int i = 0; i < 64 && parent != null; i++) {
            if (parent.equals(id)) return true;
            Row p = find(parent);
            if (p == null) return false;
            parent = p.parent;
        }
        return false;
    }

    private Row find(String id) {
        for (Row row : rows) {
            if (row.id.equals(id)) return row;
        }
        return null;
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
        String parent;
    }
}
