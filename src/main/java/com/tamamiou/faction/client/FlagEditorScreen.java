package com.tamamiou.faction.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.tamamiou.faction.net.EditorActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.InputStream;
import java.util.Optional;

public final class FlagEditorScreen extends Screen {
    private final String json;
    private final String factionId;
    private int[] pixels = new int[800];
    private int selected = FactionFlags.COLORS[1];
    private int canvasX;
    private int canvasY;
    private int cell;
    private int paletteX;
    private int paletteY;
    private String status = "";
    private int lastCellX = -1;
    private int lastCellY = -1;

    public FlagEditorScreen(String json, String factionId) {
        super(Component.literal("绘制阵营旗帜"));
        this.json = json;
        this.factionId = factionId;
        parse();
    }

    public FlagEditorScreen(String json, String factionId, int[] imported) {
        this(json, factionId);
        if (imported != null && imported.length >= 800) {
            System.arraycopy(imported, 0, pixels, 0, 800);
        }
    }

    private void parse() {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonArray array = root.getAsJsonArray("factions");
            if (array == null) return;
            for (JsonElement element : array) {
                JsonObject object = element.getAsJsonObject();
                if (!factionId.equals(object.get("id").getAsString())) continue;
                JsonElement flag = object.get("flag");
                if (flag != null && flag.isJsonPrimitive() && flag.getAsJsonPrimitive().isString()) {
                    pixels = com.tamamiou.faction.FlagCodec.decode(flag.getAsString(), 800);
                } else if (flag != null && flag.isJsonArray()) {
                    JsonArray flagArray = flag.getAsJsonArray();
                    for (int i = 0; i < Math.min(pixels.length, flagArray.size()); i++) {
                        int value = flagArray.get(i).getAsInt();
                        pixels[i] = (value >= 0 && value <= 15) ? FactionFlags.COLORS[value] : value;
                    }
                }
                return;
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
        cell = Math.max(3, Math.min(10, Math.min((h - 100) / 40, (w - 200) / 20)));
        canvasX = x + 12;
        canvasY = y + 30;
        paletteX = canvasX + cell * 20 + 14;
        paletteY = canvasY;

        addRenderableWidget(Button.builder(Component.literal("导入手持旗帜"), b -> importHeldBanner())
                .bounds(x + 8, y + h - 46, 140, 18).build());
        addRenderableWidget(Button.builder(Component.literal("导入图片"), b -> importImageFile())
                .bounds(x + 152, y + h - 46, 100, 18).build());
        addRenderableWidget(Button.builder(Component.literal("保存旗帜"), b -> {
            PacketDistributor.sendToServer(new EditorActionPayload("set_flag", factionId,
                    com.tamamiou.faction.FlagCodec.encode(pixels), ""));
            Minecraft.getInstance().setScreen(new FactionEditorScreen(json, factionId));
        }).bounds(x + w - 160, y + h - 24, 90, 18).build());
        addRenderableWidget(Button.builder(Component.literal("返回"), b ->
                        Minecraft.getInstance().setScreen(new FactionEditorScreen(json, factionId)))
                .bounds(x + w - 64, y + h - 24, 56, 18).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = 8;
        int y = 8;
        int w = width - 16;
        int h = height - 16;
        graphics.fill(0, 0, width, height, 0xFF0B0B12);
        graphics.fill(x, y, x + w, y + h, 0xFF12121C);
        graphics.drawString(font, "绘制阵营旗帜 · " + factionId, x + 8, y + 6, 0xFFFFFF, false);
        graphics.fill(canvasX - 1, canvasY - 1, canvasX + cell * 20 + 1, canvasY + cell * 40 + 1, 0xFF888888);
        FactionFlags.draw(graphics, canvasX, canvasY, cell * 20, pixels);
        graphics.drawString(font, "颜色", paletteX, paletteY - 12, 0xCCCCCC, false);
        for (int i = 0; i < 16; i++) {
            int px = paletteX + (i % 4) * 22;
            int py = paletteY + (i / 4) * 22;
            graphics.fill(px - 1, py - 1, px + 19, py + 19, FactionFlags.COLORS[i] == selected ? 0xFFFFFFFF : 0xFF555555);
            int color = FactionFlags.COLORS[i];
            graphics.fill(px, py, px + 18, py + 18, (color >>> 24) == 0 ? 0xFF20202A : color);
        }
        graphics.drawString(font, "左键绘制，右键清除，按住拖动连续绘制", canvasX, canvasY + cell * 40 + 8, 0x999999, false);
        if (!status.isBlank()) {
            graphics.drawString(font, status, canvasX, canvasY + cell * 40 + 20, 0xE0B050, false);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (selectPalette(mouseX, mouseY)) return true;
        int px = (int) ((mouseX - canvasX) / cell);
        int py = (int) ((mouseY - canvasY) / cell);
        if (px >= 0 && px < 20 && py >= 0 && py < 40) {
            paintTo(px, py, button);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        int px = (int) ((mouseX - canvasX) / cell);
        int py = (int) ((mouseY - canvasY) / cell);
        if (px >= 0 && px < 20 && py >= 0 && py < 40) {
            paintTo(px, py, button);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private boolean selectPalette(double mouseX, double mouseY) {
        for (int i = 0; i < 16; i++) {
            int cx = paletteX + (i % 4) * 22;
            int cy = paletteY + (i / 4) * 22;
            if (mouseX >= cx && mouseX < cx + 18 && mouseY >= cy && mouseY < cy + 18) {
                selected = FactionFlags.COLORS[i];
                return true;
            }
        }
        return false;
    }

    private void paintTo(int x, int y, int button) {
        int color = button == 1 ? 0 : selected;
        if (lastCellX < 0 || lastCellY < 0) {
            paintCell(x, y, color);
        } else {
            int dx = x - lastCellX;
            int dy = y - lastCellY;
            int steps = Math.max(Math.abs(dx), Math.abs(dy));
            for (int i = 0; i <= steps; i++) {
                paintCell(lastCellX + Math.round(dx * (float) i / Math.max(1, steps)),
                        lastCellY + Math.round(dy * (float) i / Math.max(1, steps)), color);
            }
        }
        lastCellX = x;
        lastCellY = y;
    }

    private void paintCell(int x, int y, int color) {
        if (x >= 0 && x < 20 && y >= 0 && y < 40) {
            pixels[y * 20 + x] = color;
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        lastCellX = -1;
        lastCellY = -1;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void importImageFile() {
        Minecraft.getInstance().setScreen(new FlagFilePickerScreen(json, factionId));
    }

    private void importHeldBanner() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof BannerItem banner)) {
            status = "主手不是原版旗帜。";
            return;
        }
        int base = 0xFF000000 | banner.getColor().getTextureDiffuseColor();
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = base;
        }
        BannerPatternLayers layers = stack.get(DataComponents.BANNER_PATTERNS);
        int applied = 0;
        if (layers != null) {
            for (BannerPatternLayers.Layer layer : layers.layers()) {
                int color = 0xFF000000 | layer.color().getTextureDiffuseColor();
                ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(
                        layer.pattern().value().assetId().getNamespace(),
                        "textures/entity/banner/" + layer.pattern().value().assetId().getPath() + ".png");
                Optional<Resource> resource = mc.getResourceManager().getResource(texture);
                if (resource.isEmpty()) continue;
                try (InputStream input = resource.get().open(); NativeImage image = NativeImage.read(input)) {
                    for (int r = 0; r < 40; r++) {
                        for (int c = 0; c < 20; c++) {
                            if ((image.getPixelRGBA(1 + c, 1 + r) >>> 24) != 0) {
                                pixels[r * 20 + c] = color;
                            }
                        }
                    }
                    applied++;
                } catch (Exception ignored) {
                }
            }
        }
        status = "已导入手持旗帜，应用 " + applied + " 层图案。";
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
