package dev.manifest.dlc;


/** Сглаженные фигуры на холсте, в реальных пикселях экрана. */
public final class Draw {
    private Draw() {}

    public static int argb(float alpha, int rgb) {
        int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    public static int hsb(float h, float s, float b) {
        return java.awt.Color.HSBtoRGB(h, s, b) & 0xFFFFFF;
    }

    public static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static void px(Canvas g, int x1, int y1, int x2, int y2, int color) {
        if ((color >>> 24) != 0 && x2 > x1 && y2 > y1) g.fill(x1, y1, x2, y2, color);
    }

    /** На сколько строка скруглённого прямоугольника отступает от края. */
    private static float inset(int row, int h, float r) {
        float cy = row + 0.5f;
        float d = cy < r ? r - cy : cy > h - r ? cy - (h - r) : 0f;
        return d <= 0 ? 0f : r - (float) Math.sqrt(Math.max(0f, r * r - d * d));
    }

    /** Скруглённый прямоугольник с вертикальным градиентом. */
    public static void round(Canvas g, int x, int y, int w, int h, float r,
                             int topRgb, int bottomRgb, float topAlpha, float bottomAlpha) {
        r = Math.min(r, Math.min(w, h) / 2f);
        for (int row = 0; row < h; row++) {
            float t = h <= 1 ? 0 : row / (float) (h - 1);
            int rgb = mix(topRgb, bottomRgb, t);
            float a = topAlpha + (bottomAlpha - topAlpha) * t;
            float in = inset(row, h, r);
            int full = (int) Math.ceil(in);
            px(g, x + full, y + row, x + w - full, y + row + 1, argb(a, rgb));
            float cover = full - in;
            if (cover > 0.02f) {
                px(g, x + full - 1, y + row, x + full, y + row + 1, argb(a * cover, rgb));
                px(g, x + w - full, y + row, x + w - full + 1, y + row + 1, argb(a * cover, rgb));
            }
        }
    }

    /** Тонкий световой кант: ярче сверху, слабее по центру. */
    public static void rim(Canvas g, int x, int y, int w, int h, float r, float alpha) {
        r = Math.min(r, Math.min(w, h) / 2f);
        for (int row = 0; row < h; row++) {
            float t = row / (float) Math.max(1, h - 1);
            float a = alpha * (t < 0.5f ? 1f - 1.6f * t : 0.2f + (t - 0.5f) * 0.7f);
            float in = inset(row, h, r);
            float next = row == 0 || row == h - 1 ? w / 2f
                    : inset(row < h / 2 ? row - 1 : row + 1, h, r);
            int left = Math.round(in);
            int len = Math.max(1, Math.round(next - in));
            if (row == 0 || row == h - 1) {
                px(g, x + left, y + row, x + w - left, y + row + 1, argb(a, 0xFFFFFF));
            } else {
                px(g, x + left, y + row, x + left + len, y + row + 1, argb(a, 0xFFFFFF));
                px(g, x + w - left - len, y + row, x + w - left, y + row + 1, argb(a, 0xFFFFFF));
            }
        }
    }

    /** Мягкая тень из нескольких расширяющихся слоёв. */
    public static void shadow(Canvas g, int x, int y, int w, int h, float r,
                              float strength, int size) {
        if (strength <= 0 || size <= 0) return;
        int layers = 10;
        for (int i = layers; i >= 1; i--) {
            int s = Math.max(1, size * i / layers);
            float a = strength * 0.09f;
            round(g, x - s, y - s + size / 3, w + 2 * s, h + 2 * s, r + s, 0, 0, a, a);
        }
    }

    /** Матовое зерно: редкие светлые и тёмные точки. */
    public static void grain(Canvas g, int x, int y, int w, int h, float r, float alpha) {
        if (alpha <= 0) return;
        int count = Math.min(420, w * h / 60);
        int seed = 0x2F6E2B1;
        for (int i = 0; i < count; i++) {
            seed = seed * 1103515245 + 12345;
            int gx = Math.floorMod(seed >>> 8, w);
            seed = seed * 1103515245 + 12345;
            int gy = Math.floorMod(seed >>> 8, h);
            float in = inset(gy, h, Math.min(r, h / 2f));
            if (gx <= in + 1 || gx >= w - in - 2) continue;
            px(g, x + gx, y + gy, x + gx + 1, y + gy + 1, argb(alpha, (i & 1) == 0 ? 0xFFFFFF : 0));
        }
    }
}
