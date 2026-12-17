package dev.manifest.dlc;

import java.util.Arrays;

/** Программный холст: всё рисуется в массив пикселей, а на экран уходит одной текстурой. */
public final class Canvas {
    final int width, height;
    final int[] pixels;

    Canvas(int width, int height) {
        this.width = width;
        this.height = height;
        this.pixels = new int[width * height];
    }

    void clear() {
        Arrays.fill(pixels, 0);
    }

    /** Заливка прямоугольника [x1, x2) x [y1, y2) с обычным альфа-смешиванием. */
    public void fill(int x1, int y1, int x2, int y2, int argb) {
        int sa = argb >>> 24;
        if (sa == 0) return;
        for (int y = Math.max(0, y1); y < Math.min(height, y2); y++) {
            for (int x = Math.max(0, x1); x < Math.min(width, x2); x++) {
                int i = y * width + x, dst = pixels[i];
                int da = (dst >>> 24) * (255 - sa) / 255, a = sa + da;
                int r = (((argb >> 16) & 255) * sa + ((dst >> 16) & 255) * da) / a;
                int g = (((argb >> 8) & 255) * sa + ((dst >> 8) & 255) * da) / a;
                int b = ((argb & 255) * sa + (dst & 255) * da) / a;
                pixels[i] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
    }
}
