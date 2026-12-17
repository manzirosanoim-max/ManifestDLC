package dev.manifest.dlc;


/** Значки описаны формулами, поэтому остаются чёткими при любом размере. */
public enum Icons {
    FPS, PING, CLOCK, SERVER;

    private static float seg(float px, float py, float ax, float ay, float bx, float by) {
        float vx = bx - ax, vy = by - ay;
        float t = Math.max(0, Math.min(1, ((px - ax) * vx + (py - ay) * vy) / (vx * vx + vy * vy)));
        return (float) Math.hypot(px - ax - vx * t, py - ay - vy * t);
    }

    private static float box(float px, float py, float hw, float hh, float r) {
        float qx = Math.abs(px) - hw + r, qy = Math.abs(py) - hh + r;
        return (float) Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - r;
    }

    /** Расстояние до штриха значка в квадрате -1..1. */
    private float distance(float x, float y) {
        float t = 0.11f; // половина толщины линии
        switch (this) {
            case FPS: { // монитор с графиком
                float d = Math.abs(box(x, y + 0.14f, 0.86f, 0.64f, 0.2f)) - t;
                d = Math.min(d, seg(x, y, -0.42f, 0.82f, 0.42f, 0.82f) - t);
                d = Math.min(d, seg(x, y, -0.48f, 0.08f, -0.16f, -0.28f) - t);
                d = Math.min(d, seg(x, y, -0.16f, -0.28f, 0.12f, -0.02f) - t);
                return Math.min(d, seg(x, y, 0.12f, -0.02f, 0.48f, -0.42f) - t);
            }
            case PING: { // сигнал сети
                float cy = 0.62f;
                float len = (float) Math.hypot(x, y - cy);
                float d = len - 0.17f;
                if (-(y - cy) > Math.abs(x) * 0.85f) {
                    d = Math.min(d, Math.abs(len - 0.66f) - t);
                    d = Math.min(d, Math.abs(len - 1.22f) - t);
                }
                return d;
            }
            case CLOCK: {
                float d = Math.abs((float) Math.hypot(x, y) - 0.84f) - t;
                d = Math.min(d, seg(x, y, 0, 0, 0, -0.45f) - t);
                return Math.min(d, seg(x, y, 0, 0, 0.34f, 0.2f) - t);
            }
            default: { // глобус (интернет)
                float len = (float) Math.hypot(x, y);
                float d = Math.abs(len - 0.84f) - t;
                float k = 0.4f / 0.84f;
                float ellipse = Math.abs((float) Math.hypot(x / k, y) - 0.84f) * k - t * 0.85f;
                d = Math.min(d, ellipse);
                if (len < 0.84f) d = Math.min(d, Math.abs(y) - t * 0.85f);
                return d;
            }
        }
    }

    public void draw(Canvas g, int x, int y, int size, int rgb, float alpha) {
        float half = size / 2f;
        for (int j = 0; j < size; j++) {
            int start = 0, last = 0;
            for (int i = 0; i <= size; i++) {
                int level = 0;
                if (i < size) {
                    float d = distance((i + 0.5f - half) / half, (j + 0.5f - half) / half) * half;
                    level = Math.round(Math.max(0, Math.min(1, 0.5f - d)) * 8);
                }
                if (level != last) {
                    if (last > 0) g.fill(x + start, y + j, x + i, y + j + 1, Draw.argb(alpha * last / 8f, rgb));
                    start = i;
                    last = level;
                }
            }
        }
    }
}
