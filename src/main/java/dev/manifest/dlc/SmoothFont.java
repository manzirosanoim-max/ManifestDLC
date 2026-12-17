package dev.manifest.dlc;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Гладкий шрифт Inter: маски букв из font.bin, уменьшенные под нужный размер. */
public final class SmoothFont {
    private static final float BASE = 64f;

    private record Glyph(int advance, int w, int h, int offX, int offY, byte[] mask) {}
    private record Span(int x, int y, int len, int level) {}

    private static final Map<Integer, Glyph> GLYPHS = new HashMap<>();
    private static final Map<Long, Span[]> CACHE = new HashMap<>();

    static {
        try (InputStream raw = SmoothFont.class.getResourceAsStream("/assets/manifestdlc/font.bin")) {
            DataInputStream in = new DataInputStream(raw);
            int count = in.readInt();
            in.readShort();
            in.readShort();
            for (int i = 0; i < count; i++) {
                int code = in.readInt();
                int advance = in.readUnsignedShort(), w = in.readUnsignedShort(), h = in.readUnsignedShort();
                int offX = in.readShort(), offY = in.readShort();
                byte[] mask = in.readNBytes(w * h);
                GLYPHS.put(code, new Glyph(advance, w, h, offX, offY, mask));
            }
        } catch (IOException e) {
            throw new IllegalStateException("font.bin не читается", e);
        }
    }

    private SmoothFont() {}

    private static Glyph glyph(int code) {
        Glyph g = GLYPHS.get(code);
        return g != null ? g : GLYPHS.get((int) '?');
    }

    public static int width(String text, int size) {
        float k = size / BASE, w = 0;
        for (int i = 0; i < text.length(); i++) w += glyph(text.charAt(i)).advance() * k;
        return (int) Math.ceil(w);
    }

    /** y - верх строки, size - высота шрифта в пикселях. */
    public static void draw(Canvas graphics, String text, int x, int y, int size, int rgb, float alpha) {
        float k = size / BASE, pen = x;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            Glyph gl = glyph(c);
            int ox = Math.round(pen + gl.offX() * k), oy = y + Math.round(gl.offY() * k);
            for (Span s : spans(c, gl, size)) {
                graphics.fill(ox + s.x(), oy + s.y(), ox + s.x() + s.len(), oy + s.y() + 1,
                        Draw.argb(alpha * s.level() / 8f, rgb));
            }
            pen += gl.advance() * k;
        }
    }

    private static Span[] spans(int code, Glyph gl, int size) {
        if (CACHE.size() > 4000) CACHE.clear();
        return CACHE.computeIfAbsent(((long) code << 16) | size, key -> build(gl, size / BASE));
    }

    private static Span[] build(Glyph gl, float k) {
        int w = (int) Math.ceil(gl.w() * k), h = (int) Math.ceil(gl.h() * k);
        java.util.List<Span> out = new java.util.ArrayList<>();
        for (int y = 0; y < h; y++) {
            int start = 0, last = 0;
            for (int x = 0; x <= w; x++) {
                int level = 0;
                if (x < w) {
                    // усредняем 4x4 отсчёта исходной маски
                    int sum = 0;
                    for (int sy = 0; sy < 4; sy++) {
                        for (int sx = 0; sx < 4; sx++) {
                            int mx = (int) ((x + (sx + 0.5f) / 4f) / k), my = (int) ((y + (sy + 0.5f) / 4f) / k);
                            if (mx < gl.w() && my < gl.h()) sum += gl.mask()[my * gl.w() + mx] & 255;
                        }
                    }
                    level = Math.round(sum / 16f / 255f * 8f);
                }
                if (level != last) {
                    if (last > 0) out.add(new Span(start, y, x - start, last));
                    start = x;
                    last = level;
                }
            }
        }
        return out.toArray(new Span[0]);
    }
}
