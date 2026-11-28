package com.tamamiou.faction;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class FlagCodec {
    private FlagCodec() {
    }

    public static String encode(int[] pixels) {
        try {
            ByteBuffer buffer = ByteBuffer.allocate(pixels.length * 4);
            for (int pixel : pixels) {
                buffer.putInt(pixel);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (GZIPOutputStream gzip = new GZIPOutputStream(out)) {
                gzip.write(buffer.array());
            }
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            return "";
        }
    }

    public static int[] decode(String text, int expected) {
        if (text == null || text.isBlank()) {
            return new int[expected];
        }
        try {
            byte[] compressed = Base64.getDecoder().decode(text);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
                gzip.transferTo(out);
            }
            ByteBuffer buffer = ByteBuffer.wrap(out.toByteArray());
            int[] pixels = new int[expected];
            for (int i = 0; i < expected && buffer.remaining() >= 4; i++) {
                pixels[i] = buffer.getInt();
            }
            return pixels;
        } catch (Exception e) {
            return new int[expected];
        }
    }
}
