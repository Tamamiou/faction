package com.tamamiou.faction.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class FlagFilePickerScreen extends Screen {
    private static final String FOLDER = "faction_flags";

    private final String json;
    private final String factionId;
    private final List<File> files = new ArrayList<>();
    private String filter = "";
    private String status = "";
    private int page;
    private EditBox search;

    public FlagFilePickerScreen(String json, String factionId) {
        super(Component.literal("选择旗帜图片"));
        this.json = json;
        this.factionId = factionId;
        loadFiles();
    }

    private Path folder() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve(FOLDER);
    }

    private void loadFiles() {
        files.clear();
        Path folder = folder();
        try {
            Files.createDirectories(folder);
            try (var stream = Files.list(folder)) {
                stream.filter(Files::isRegularFile)
                        .map(Path::toFile)
                        .filter(file -> {
                            String name = file.getName().toLowerCase();
                            return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg");
                        })
                        .sorted(Comparator.comparing(File::getName))
                        .forEach(files::add);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void init() {
        clearWidgets();
        int x = 8;
        int y = 8;
        int w = width - 16;
        int h = height - 16;
        search = new EditBox(font, x + 8, y + 34, Math.max(140, w / 2), 16, Component.literal("搜索图片名"));
        search.setValue(filter);
        search.setResponder(value -> {
            filter = value;
            page = 0;
            init();
        });
        addRenderableWidget(search);

        List<File> filtered = files.stream()
                .filter(file -> filter.isBlank() || file.getName().toLowerCase().contains(filter.toLowerCase()))
                .toList();
        int listY = y + 58;
        int row = 20;
        int max = Math.max(1, (y + h - 34 - listY) / row);
        page = Math.min(page, Math.max(0, (filtered.size() - 1) / max));
        for (int i = page * max; i < filtered.size() && i < (page + 1) * max; i++) {
            File file = filtered.get(i);
            addRenderableWidget(Button.builder(Component.literal(file.getName()), b -> openFile(file))
                    .bounds(x + 8, listY + (i - page * max) * row, w - 16, 16).build());
        }
        if (page > 0) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                page--;
                init();
            }).bounds(x + 8, y + h - 24, 50, 16).build());
        }
        if ((page + 1) * max < filtered.size()) {
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                page++;
                init();
            }).bounds(x + 62, y + h - 24, 50, 16).build());
        }
        addRenderableWidget(Button.builder(Component.literal("返回"), b ->
                        Minecraft.getInstance().setScreen(new FlagEditorScreen(json, factionId)))
                .bounds(x + w - 80, y + h - 24, 72, 16).build());
        if (search != null) {
            search.setFocused(true);
        }
    }

    private void openFile(File file) {
        try {
            BufferedImage image = ImageIO.read(file);
            if (image == null || image.getWidth() != 20 || image.getHeight() != 40) {
                status = "图片必须是 20×40 像素。";
                return;
            }
            int[] pixels = new int[800];
            for (int y = 0; y < 40; y++) {
                for (int x = 0; x < 20; x++) {
                    pixels[y * 20 + x] = image.getRGB(x, y);
                }
            }
            Minecraft.getInstance().setScreen(new FlagEditorScreen(json, factionId, pixels));
        } catch (Exception e) {
            status = "图片读取失败。";
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = 8;
        int y = 8;
        int w = width - 16;
        int h = height - 16;
        graphics.fill(0, 0, width, height, 0xFF0B0B12);
        graphics.fill(x, y, x + w, y + h, 0xFF12121C);
        graphics.drawString(font, "选择旗帜图片 · " + FOLDER, x + 8, y + 6, 0xFFFFFF, false);
        graphics.drawString(font, folder().toString(), x + 8, y + 20, 0x777777, false);
        if (files.isEmpty()) {
            graphics.drawString(font, "把 20×40 的 PNG/JPG 放进上面的文件夹，再点导入图片。",
                    x + 8, y + 64, 0xE0B050, false);
        }
        if (!status.isBlank()) {
            graphics.drawString(font, status, x + 8, y + h - 40, 0xE0B050, false);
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
