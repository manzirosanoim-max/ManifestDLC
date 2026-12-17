package dev.manifest.dlc;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;

public final class HudRenderer {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    // Границы плашки в координатах GUI (для мыши)
    private static float left, top, width, height;

    private static final Layer LAYER = new Layer("hud_layer");

    private static long appearStart = -1, lastFrame, fpsWindow;
    private static int frames, fps;
    private static float shownScale = -1;
    private static boolean dragging;
    private static double grabX, grabY;

    private HudRenderer() {}

    public static void restartAnimation() {
        appearStart = -1;
    }

    public static String serverName(Minecraft mc) {
        ServerData server = mc.getCurrentServer();
        return server != null ? server.ip : "Одиночная игра";
    }

    private static String ping(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null) return "0 ms";
        PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return (info == null ? 0 : info.getLatency()) + " ms";
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Config cfg = Config.get();
        long now = System.nanoTime();
        if (appearStart < 0) appearStart = now;

        frames++;
        if (now - fpsWindow >= 500_000_000L) {
            fps = Math.round(frames * 1e9f / (now - fpsWindow));
            frames = 0;
            fpsWindow = now;
        }

        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        if (shownScale < 0) shownScale = cfg.scale;
        shownScale += (cfg.scale - shownScale) * (1f - (float) Math.exp(-dt * 16f));

        // Плавное появление: прозрачность + выезд сверху
        float p = Math.min(1f, (now - appearStart) / 700_000_000f);
        float ease = 1f - (float) Math.pow(1f - p, 3);

        float gui = (float) mc.getWindow().getGuiScale();
        float k = gui * shownScale; // пикселей на единицу макета

        String[] values = { fps + " fps", ping(mc), LocalTime.now().format(TIME), serverName(mc) };
        Icons[] icons = { Icons.FPS, Icons.PING, Icons.CLOCK, Icons.SERVER };

        int h = Math.round(22 * k), pad = Math.round(9 * k), icon = Math.round(10 * k);
        int font = Math.round(9.5f * k), gap = Math.round(4 * k), between = Math.round(15 * k);

        int w = pad * 2 + between * (values.length - 1);
        for (int i = 0; i < values.length; i++) {
            // цифры меняются, поэтому ширину считаем по нулям, чтобы плашка не дёргалась
            String sizing = i < 3 ? values[i].replaceAll("[0-9]", "0") : values[i];
            w += icon + gap + SmoothFont.width(sizing, font);
        }

        float screenW = graphics.guiWidth() * gui, screenH = graphics.guiHeight() * gui;
        int x = Math.round(cfg.x * Math.max(0, screenW - w));
        int y = Math.round(cfg.y * Math.max(0, screenH - h));
        left = x / gui;
        top = y / gui;
        width = w / gui;
        height = h / gui;
        y -= Math.round((1f - ease) * 14 * k);

        boolean chat = mc.gui.screen() instanceof ChatScreen;
        int alpha = Math.round(ease * 32); // ступени прозрачности при появлении
        int margin = Math.round(cfg.shadowSize * 14 * k) + 6; // место под тень
        int fullW = w;
        String key = String.join("|", values) + "|" + w + "|" + h + "|" + alpha + "|" + chat + "|" + Config.revision();

        graphics.pose().pushMatrix();
        graphics.pose().scale(1f / gui); // дальше всё в реальных пикселях
        LAYER.show(graphics, x - margin, y - margin, w + margin * 2, h + margin * 2, key, c ->
                paint(c, margin, fullW, h, k, alpha / 32f, chat, values, icons, pad, icon, font, gap, between));
        graphics.pose().popMatrix();
    }

    private static void paint(Canvas c, int origin, int w, int h, float k, float a, boolean chat,
                              String[] values, Icons[] icons, int pad, int icon, int font, int gap, int between) {
        Config cfg = Config.get();
        int x = origin, y = origin;

        drawGlass(c, x, y, w, h, h / 2f, k, a);
        if (chat) Draw.rim(c, x - 3, y - 3, w + 6, h + 6, h / 2f + 3, 0.45f * a);

        int accent = Draw.hsb(cfg.accentHue, cfg.accentSaturation, 1f);
        int textColor = cfg.brightness > 0.7f && cfg.opacity > 0.5f ? 0x16181D : 0xF4F6FA;
        if (textColor != 0xF4F6FA) accent = Draw.mix(accent, 0, 0.55f);

        int cx = x + pad;
        for (int i = 0; i < values.length; i++) {
            icons[i].draw(c, cx, y + (h - icon) / 2, icon, accent, a);
            cx += icon + gap;
            SmoothFont.draw(c, values[i], cx, y + Math.round(h / 2f - font * 0.6f), font, textColor, a);
            String sizing = i < 3 ? values[i].replaceAll("[0-9]", "0") : values[i];
            cx += SmoothFont.width(sizing, font);
            if (i < values.length - 1) {
                int sep = cx + between / 2;
                c.fill(sep, y + h / 3, sep + Math.max(1, Math.round(k * 0.4f)), y + h - h / 3,
                        Draw.argb(0.22f * a, textColor));
                cx += between;
            }
        }
    }

    /** Матовое "жидкое стекло". Используется и в окне настроек. */
    static void drawGlass(Canvas g, int x, int y, int w, int h, float r, float k, float a) {
        Config cfg = Config.get();
        int base = Draw.hsb(cfg.hue, cfg.saturation, cfg.brightness);
        int light = Draw.mix(base, 0xFFFFFF, 0.16f);
        int dark = Draw.mix(base, 0x000000, 0.18f);

        Draw.shadow(g, x, y, w, h, r, cfg.shadow * a, Math.round(cfg.shadowSize * 10 * k));
        Draw.round(g, x, y, w, h, r, light, dark, cfg.opacity * a, cfg.opacity * a);
        // блик сверху
        int inset = Math.max(1, Math.round(k));
        Draw.round(g, x + inset, y + inset, w - inset * 2, Math.min(h / 2, Math.round(16 * k)),
                Math.max(0, r - inset), 0xFFFFFF, 0xFFFFFF, 0.22f * cfg.shine * a, 0f);
        Draw.grain(g, x, y, w, h, r, 0.10f * cfg.grain * a);
        Draw.rim(g, x, y, w, h, r, 0.75f * cfg.shine * a);
    }

    // ---------- мышь (пока открыт чат) ----------

    public static boolean contains(double mx, double my) {
        return mx >= left && mx <= left + width && my >= top && my <= top + height;
    }

    public static boolean scroll(double mx, double my, double amount) {
        if (!contains(mx, my)) return false; // вне плашки колесо листает чат
        Config cfg = Config.get();
        cfg.scale = Math.max(0.5f, Math.min(2.5f, cfg.scale + (float) Math.signum(amount) * 0.1f));
        Config.markDirty();
        return true;
    }

    public static void startDrag(double mx, double my) {
        dragging = true;
        grabX = mx - left;
        grabY = my - top;
    }

    public static boolean drag(double mx, double my) {
        if (!dragging) return false;
        Minecraft mc = Minecraft.getInstance();
        float freeW = mc.getWindow().getGuiScaledWidth() - width;
        float freeH = mc.getWindow().getGuiScaledHeight() - height;
        Config cfg = Config.get();
        if (freeW > 0) cfg.x = (float) Math.max(0, Math.min(1, (mx - grabX) / freeW));
        if (freeH > 0) cfg.y = (float) Math.max(0, Math.min(1, (my - grabY) / freeH));
        Config.markDirty();
        return true;
    }

    public static boolean stopDrag() {
        if (!dragging) return false;
        dragging = false;
        Config.saveIfDirty();
        return true;
    }
}
