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
import java.util.Comparator;
import java.util.List;

public final class FactionEditorScreen extends Screen {
    private final List<FactionRow> factions = new ArrayList<>();
    private final List<String> messages = new ArrayList<>();
    private final String rawJson;
    private FactionRow selected;
    private int page;
    private String factionFilter = "";
    private final List<Button> factionButtons = new ArrayList<>();
    private final List<Button> pageButtons = new ArrayList<>();

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int leftW;
    private int rightX;
    private int rightW;
    private int midX;
    private int midW;
    private int rowTop;
    private int rowH;
    private int saveY;

    private EditBox idField;
    private EditBox nameField;

    public FactionEditorScreen(String json) {
        this(json, null);
    }

    public FactionEditorScreen(String json, String initialId) {
        super(Component.literal("阵营编辑器"));
        this.rawJson = json;
        parse(json);
        factions.sort(Comparator.comparing(row -> row.id));
        selected = factions.stream().filter(row -> row.id.equals(initialId)).findFirst()
                .orElse(factions.isEmpty() ? null : factions.get(0));
    }

    private void parse(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonArray factionArray = root.getAsJsonArray("factions");
            if (factionArray != null) {
                for (JsonElement element : factionArray) {
                    JsonObject object = element.getAsJsonObject();
                    FactionRow row = new FactionRow();
                    row.id = object.get("id").getAsString();
                    row.name = object.has("name") ? object.get("name").getAsString() : row.id;
                    row.rankParent = object.has("rank_parent") ? object.get("rank_parent").getAsString() : null;
                    JsonElement flag = object.get("flag");
                    if (flag != null && flag.isJsonPrimitive() && flag.getAsJsonPrimitive().isString()) {
                        System.arraycopy(com.tamamiou.faction.FlagCodec.decode(flag.getAsString(), 800), 0, row.flag, 0, row.flag.length);
                    } else if (flag != null && flag.isJsonArray()) {
                        JsonArray array = flag.getAsJsonArray();
                        for (int i = 0; i < Math.min(row.flag.length, array.size()); i++) {
                            row.flag[i] = array.get(i).getAsInt();
                        }
                    }
                    row.combatant = object.has("combatant") && object.get("combatant").getAsBoolean();
                    row.anger = object.has("anger") && object.get("anger").getAsBoolean();
                    row.auto = object.has("auto_join") && object.get("auto_join").getAsBoolean();
                    JsonArray members = object.getAsJsonArray("members");
                    if (members != null) {
                        for (JsonElement member : members) {
                            row.members.add(member.getAsString());
                        }
                    }
                    factions.add(row);
                }
            }
            JsonArray messageArray = root.getAsJsonArray("messages");
            if (messageArray != null) {
                for (JsonElement element : messageArray) {
                    messages.add(element.getAsString());
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void layout() {
        panelW = Math.max(260, Math.min(520, width - 12));
        panelH = Math.max(170, Math.min(310, height - 12));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        leftW = Math.max(88, Math.min(130, Math.round(panelW * 0.25F)));
        rightW = Math.max(90, Math.min(120, Math.round(panelW * 0.27F)));
        midX = panelX + leftW + 8;
        rightX = panelX + panelW - rightW;
        midW = rightX - midX - 8;
        rowH = Math.max(16, Math.min(24, (panelH - 70) / 6));
        rowTop = panelY + 22;
        saveY = panelY + panelH - 22;
    }

    @Override
    protected void init() {
        layout();
        clearWidgets();

        int listX = panelX + 6;
        int listTop = panelY + 42;
        EditBox search = new EditBox(font, listX, panelY + 20, leftW - 8, 16, Component.literal("搜索 ID/名称"));
        search.setValue(factionFilter);
        search.setResponder(value -> {
            factionFilter = value;
            page = 0;
            rebuildFactionList(listX, listTop);
        });
        addRenderableWidget(search);
        rebuildFactionList(listX, listTop);
        addRenderableWidget(Button.builder(Component.literal("日志"), b -> openLog())
                .bounds(listX, saveY, leftW - 8, 16).build());

        int bx = midX;
        int edge = rightX + rightW;
        int top = rowTop;
        int gap = 2;

        idField = new EditBox(font, bx, top, midW, 16, Component.literal("ID"));
        idField.setMaxLength(128);
        addRenderableWidget(idField);
        int small = Math.max(32, (rightW - gap) / 2);
        addRenderableWidget(Button.builder(Component.literal("新建"), b -> send("add_faction", idField.getValue(), "", ""))
                .bounds(rightX, top, small, 16).build());
        addRenderableWidget(Button.builder(Component.literal("删除"), b -> send("remove_faction", selectedId(), "", ""))
                .bounds(edge - small, top, small, 16).build());

        int row2 = top + rowH;
        nameField = new EditBox(font, bx, row2, midW, 16, Component.literal("名称"));
        nameField.setMaxLength(128);
        if (selected != null) {
            nameField.setValue(selected.name);
        }
        addRenderableWidget(nameField);
        addRenderableWidget(Button.builder(Component.literal("重命名"), b -> send("rename", selectedId(), nameField.getValue(), ""))
                .bounds(rightX, row2, rightW, 16).build());

        int row3 = top + rowH * 2;
        addRenderableWidget(Button.builder(Component.literal("父级关系"), b -> openParentPage())
                .bounds(rightX, row3, rightW, 16).build());
        int row4 = top + rowH * 3;
        addRenderableWidget(Button.builder(Component.literal("关系管理"), b -> openRelations())
                .bounds(rightX, row4, rightW, 16).build());
        int row5 = top + rowH * 4;
        addRenderableWidget(Button.builder(Component.literal("战斗:" + onOff(selected != null && selected.combatant)), b ->
                send("toggle_combatant", selectedId(), "", ""))
                .bounds(rightX, row5, rightW, 16).build());
        int row6 = top + rowH * 5;
        addRenderableWidget(Button.builder(Component.literal("愤怒:" + onOff(selected != null && selected.anger)), b ->
                send("toggle_anger", selectedId(), "", ""))
                .bounds(rightX, row6, rightW, 16).build());
        int row7 = top + rowH * 6;
        addRenderableWidget(Button.builder(Component.literal("生物选择"), b -> openEntityPicker())
                .bounds(rightX, row7, rightW, 16).build());
        int row8 = top + rowH * 7;
        addRenderableWidget(Button.builder(Component.literal("绘制旗帜"), b -> openFlagEditor())
                .bounds(rightX, row8, rightW, 16).build());

        int closeW = Math.max(48, Math.min(70, rightW));
        addRenderableWidget(Button.builder(Component.literal("保存并启用"), b -> send("save", "", "", ""))
                .bounds(bx, saveY, Math.max(80, midW), 16).build());
        addRenderableWidget(Button.builder(Component.literal("关闭"), b -> onClose())
                .bounds(edge - closeW, saveY, closeW, 16).build());
    }

    private void rebuildFactionList(int listX, int listTop) {
        for (Button button : factionButtons) {
            removeWidget(button);
        }
        for (Button button : pageButtons) {
            removeWidget(button);
        }
        factionButtons.clear();
        pageButtons.clear();

        List<FactionRow> filtered = factions.stream()
                .filter(row -> factionFilter.isBlank()
                        || row.id.toLowerCase().contains(factionFilter.toLowerCase())
                        || row.name.toLowerCase().contains(factionFilter.toLowerCase()))
                .toList();
        int max = Math.max(1, Math.min(9, (saveY - listTop - 80) / rowH));
        int maxPage = Math.max(0, (filtered.size() - 1) / max);
        page = Math.min(page, maxPage);
        for (int i = page * max; i < filtered.size() && i < (page + 1) * max; i++) {
            FactionRow row = filtered.get(i);
            Button button = Button.builder(Component.literal(trim(row.name, leftW - 12)), b -> select(row))
                    .bounds(listX, listTop + (i - page * max) * rowH, leftW - 8, 16).build();
            factionButtons.add(button);
            addRenderableWidget(button);
        }
        if (page > 0) {
            Button prev = Button.builder(Component.literal("<"), b -> {
                page--;
                rebuildFactionList(listX, listTop);
            }).bounds(listX, saveY - 78, Math.max(24, (leftW - 12) / 2), 16).build();
            pageButtons.add(prev);
            addRenderableWidget(prev);
        }
        if ((page + 1) * max < filtered.size()) {
            Button next = Button.builder(Component.literal(">"), b -> {
                page++;
                rebuildFactionList(listX, listTop);
            }).bounds(listX + Math.max(24, (leftW - 12) / 2) + 2, saveY - 78,
                    Math.max(24, (leftW - 12) / 2), 16).build();
            pageButtons.add(next);
            addRenderableWidget(next);
        }
    }

    private void select(FactionRow row) {
        selected = row;
        init();
    }

    private static String trim(String value, int width) {
        if (value == null) {
            return "";
        }
        int max = Math.max(4, width / 6);
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }

    private static String onOff(boolean value) {
        return value ? "开" : "关";
    }

    private String selectedId() {
        return selected == null ? "" : selected.id;
    }

    private String factionName(String id) {
        for (FactionRow row : factions) {
            if (row.id.equals(id)) {
                return row.name;
            }
        }
        return id;
    }

    private void openEntityPicker() {
        if (selected != null) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new EntityPickerScreen(selected.id, rawJson));
        }
    }

    private void openRelations() {
        if (selected != null) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new RelationEditorScreen(rawJson, selected.id));
        }
    }

    private void openParentPage() {
        if (selected != null) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new ParentScreen(rawJson, selected.id));
        }
    }

    private void openFlagEditor() {
        if (selected != null) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new FlagEditorScreen(rawJson, selected.id));
        }
    }

    private void openLog() {
        net.minecraft.client.Minecraft.getInstance().setScreen(new FactionLogScreen(rawJson, selectedId()));
    }

    private void send(String action, String faction, String key, String value) {
        PacketDistributor.sendToServer(new EditorActionPayload(action, faction == null ? "" : faction,
                key == null ? "" : key, value == null ? "" : value));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Solid backdrop: avoid showing the previous screen/world through this editor.
        graphics.fill(0, 0, width, height, 0xFF0B0B12);
        graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xFF12121C);
        int headerH = 18;
        graphics.fill(panelX, panelY, panelX + panelW, panelY + headerH, 0xFF4A4A55);
        graphics.fill(panelX, panelY + headerH - 1, panelX + panelW, panelY + headerH, 0xFF25252E);
        int titleX = panelX + (panelW - font.width(title)) / 2;
        graphics.drawString(font, title, titleX, panelY + 5, 0xFFFFFF, false);

        int messageY = saveY - 56;
        int shown = 0;
        for (int i = Math.max(0, messages.size() - 2); i < messages.size() && shown < 2; i++, shown++) {
            messageY = drawWrapped(graphics, stripTime(messages.get(i)), listX(), messageY,
                    leftW - 8, 0xE0B050, 9);
            if (messageY > saveY - 18) {
                break;
            }
        }

        if (selected != null) {
            String idText = trim("ID: " + selected.id, panelW / 2);
            graphics.drawString(font, idText, panelX + panelW - 6 - font.width(idText),
                    panelY + 5, 0xDDDDDD, false);
            int flagY = rowTop + rowH * 2;
            int flagSize = Math.max(20, Math.min(midW, (saveY - 8 - flagY) / 2));
            int flagX = midX + (midW - flagSize) / 2;
            FactionFlags.draw(graphics, flagX, flagY, flagSize, selected.flag);
            graphics.drawString(font, "阵营旗帜", flagX, flagY + 2, 0xE0E0E0, false);
        } else {
            graphics.drawString(font, "没有阵营", midX, rowTop + rowH * 2, 0xAAAAAA, false);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private int listX() {
        return panelX + 6;
    }

    private static String stripTime(String text) {
        return text.replaceFirst("^\\[\\d{2}:\\d{2}(:\\d{2})?\\]\\s*", "");
    }

    private int drawWrapped(GuiGraphics graphics, String text, int x, int y, int width,
                            int color, int lineHeight) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (font.width(line.toString() + c) > width && !line.isEmpty()) {
                graphics.drawString(font, line.toString(), x, y, color, false);
                y += lineHeight;
                line.setLength(0);
            }
            line.append(c);
        }
        if (!line.isEmpty()) {
            graphics.drawString(font, line.toString(), x, y, color, false);
            y += lineHeight;
        }
        return y;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Intentionally empty: this editor uses its own solid backdrop.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class FactionRow {
        String id;
        String name;
        String rankParent;
        final int[] flag = new int[800];
        boolean combatant;
        boolean anger;
        boolean auto;
        final List<String> members = new ArrayList<>();
    }

}
