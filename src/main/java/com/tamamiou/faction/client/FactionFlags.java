package com.tamamiou.faction.client;

import net.minecraft.client.gui.GuiGraphics;

public final class FactionFlags {
    public static final int WIDTH = 20;
    public static final int HEIGHT = 40;
    public static final int COUNT = WIDTH * HEIGHT;

    public static final int[] COLORS = {
            0x00000000, 0xFFFFFFFF, 0xFF1A1A1A, 0xFFD32F2F,
            0xFFFF8A00, 0xFFFFD600, 0xFFB6FF00, 0xFF2E7D32,
            0xFF00E5FF, 0xFF40C4FF, 0xFF2962FF, 0xFF8E24AA,
            0xFFE040FB, 0xFFFF80AB, 0xFF795548, 0xFF9E9E9E
    };

    private FactionFlags() {
    }

    public static void draw(GuiGraphics graphics, int x, int y, int width, int[] pixels) {
        int cell = Math.max(1, width / WIDTH);
        graphics.fill(x, y, x + cell * WIDTH, y + cell * HEIGHT, 0xFF20202A);
        for (int row = 0; row < HEIGHT; row++) {
            for (int col = 0; col < WIDTH; col++) {
                int index = row * WIDTH + col;
                int value = index < pixels.length ? pixels[index] : 0;
                int color = (value >= 0 && value <= 15) ? COLORS[value] : value;
                if ((color >>> 24) == 0) {
                    continue;
                }
                graphics.fill(x + col * cell, y + row * cell,
                        x + (col + 1) * cell, y + (row + 1) * cell, color);
            }
        }
    }
}
