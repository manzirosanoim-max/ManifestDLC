package dev.manifest.dlc;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Окно настроек (ПКМ по плашке). */
public class SettingsScreen extends Screen {
    private record Slider(String name, Supplier<Float> get, Consumer<Float> set) {}

    private static final int PANEL_W = 210, ROW = 15, HEAD = 26, FOOT = 46;
    // готовые цвета стекла: оттенок, насыщенность, яркость
    private static final float[][] PRESETS = {
            {0.62f, 0.25f, 0.22f}, {0.00f, 0.00f, 0.08f}, {0.58f, 0.55f, 0.55f},
            {0.77f, 0.50f, 0.42f}, {0.95f, 0.50f, 0.50f}, {0.40f, 0.45f, 0.35f}, {0.60f, 0.04f, 0.92f}
    };

    private static final Layer LAYER = new Layer("settings_layer");

    private final Screen parent;
    private final Slider[] sliders;
    private final long opened = System.nanoTime();
    private int active = -1;

    public SettingsScreen(Screen parent) {
        super(Component.literal("ManifestDLC"));
        this.parent = parent;
        this.sliders = new Slider[] {
                new Slider("Цвет стекла", () -> Config.get().hue, v -> Config.get().hue = v),
                new Slider("Насыщенность", () -> Config.get().saturation, v -> Config.get().saturation = v),
                new Slider("Тон", () -> Config.get().brightness, v -> Config.get().brightness = v),
                new Slider("Матовость", () -> Config.get().opacity, v -> Config.get().opacity = v),
                new Slider("Тень", () -> Config.get().shadow, v -> Config.get().shadow = v),
                new Slider("Размер тени", () -> Config.get().shadowSize, v -> Config.get().shadowSize = v),
                new Slider("Блик", () -> Config.get().shine, v -> Config.get().shine = v),
                new Slider("Зерно", () -> Config.get().grain, v -> Config.get().grain = v),
                new Slider("Цвет значков", () -> Config.get().accentHue, v -> Config.get().accentHue = v),
                new Slider("Яркость значков", () -> 1f - Config.get().accentSaturation,
                        v -> Config.get().accentSaturation = 1f - v),
        };
    }

    private int panelH() {
        return HEAD + sliders.length * ROW + FOOT;
    }

    // Если экран низкий, окно уменьшается целиком
    private float fit() {
        return Math.min(1f, (height - 8f) / panelH());
    }

    private int px() {
        return Math.round((width / fit() - PANEL_W) / 2f);
    }

    private int py() {
        return Math.round((height / fit() - panelH()) / 2f);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        // без затемнения, чтобы плашка HUD сразу показывала изменения
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        float p = Math.min(1f, (System.nanoTime() - opened) / 300_000_000f);
        float a = 1f - (float) Math.pow(1f - p, 3);
        float gui = (float) minecraft.getWindow().getGuiScale();
        float k = gui * fit();
        int screenX = Math.round(px() * k), screenY = Math.round((py() + (1f - a) * 8) * k);
        int w = Math.round(PANEL_W * k), h = Math.round(panelH() * k);
        int margin = Math.round(14 * k);
        int alpha = Math.round(a * 16);

        graphics.pose().pushMatrix();
        graphics.pose().scale(1f / gui);
        LAYER.show(graphics, screenX - margin, screenY - margin, w + margin * 2, h + margin * 2,
                w + "|" + h + "|" + alpha + "|" + Config.revision(), c -> paint(c, margin, w, h, k, alpha / 16f));
        graphics.pose().popMatrix();
    }

    private void paint(Canvas graphics, int origin, int w, int h, float k, float a) {
        int x = origin, y = origin;

        // тёмная подложка держит текст читаемым при любом цвете стекла
        Draw.shadow(graphics, x, y, w, h, 12 * k, 0.6f * a, Math.round(8 * k));
        Draw.round(graphics, x, y, w, h, 12 * k, 0x20232B, 0x111318, 0.90f * a, 0.90f * a);
        Draw.rim(graphics, x, y, w, h, 12 * k, 0.4f * a);

        SmoothFont.draw(graphics, "ManifestDLC", x + Math.round(12 * k), y + Math.round(7 * k),
                Math.round(11 * k), 0xFFFFFF, a);

        for (int i = 0; i < sliders.length; i++) {
            int rowY = y + Math.round((HEAD + i * ROW) * k);
            SmoothFont.draw(graphics, sliders[i].name(), x + Math.round(12 * k), rowY + Math.round(2 * k),
                    Math.round(7.5f * k), 0xC9CDD6, a);
            int tx = x + Math.round(92 * k), tw = Math.round(106 * k);
            int ty = rowY + Math.round(5 * k), th = Math.max(2, Math.round(3 * k));
            float v = sliders[i].get().get();
            int fill = Draw.hsb(Config.get().accentHue, Config.get().accentSaturation, 1f);
            if (i == 0 || i == 8) { // радуга для выбора цвета
                for (int s = 0; s < tw; s++) {
                    graphics.fill(tx + s, ty, tx + s + 1, ty + th, Draw.argb(a, Draw.hsb(s / (float) tw, 0.7f, 1f)));
                }
            } else {
                Draw.round(graphics, tx, ty, tw, th, th / 2f, 0x3A3F4A, 0x3A3F4A, a, a);
                Draw.round(graphics, tx, ty, Math.round(tw * v), th, th / 2f, fill, fill, a, a);
            }
            int knob = Math.round(7 * k);
            Draw.round(graphics, tx + Math.round(tw * v) - knob / 2, ty + th / 2 - knob / 2, knob, knob,
                    knob / 2f, 0xFFFFFF, 0xE4E7EE, a, a);
        }

        int fy = y + Math.round((HEAD + sliders.length * ROW + 4) * k);
        for (int i = 0; i < PRESETS.length; i++) {
            int size = Math.round(14 * k);
            int color = Draw.hsb(PRESETS[i][0], PRESETS[i][1], PRESETS[i][2]);
            int sx = x + Math.round((12 + i * 27) * k);
            Draw.round(graphics, sx - 1, fy - 1, size + 2, size + 2, size / 2f + 1, 0xFFFFFF, 0xFFFFFF, 0.5f * a, 0.5f * a);
            Draw.round(graphics, sx, fy, size, size, size / 2f, color, color, a, a);
        }
        int by = fy + Math.round(20 * k);
        Draw.round(graphics, x + Math.round(12 * k), by, Math.round(186 * k), Math.round(15 * k), 7 * k,
                0x3A3F4A, 0x30343D, a, a);
        String reset = "Сбросить";
        int size = Math.round(8 * k);
        SmoothFont.draw(graphics, reset, x + (w - SmoothFont.width(reset, size)) / 2, by + Math.round(2.5f * k),
                size, 0xFFFFFF, a);
    }

    private void apply(int index, double mouseX) {
        double lx = mouseX / fit() - px();
        float v = (float) Math.max(0, Math.min(1, (lx - 92) / 106.0));
        if (index == 3) v = Math.max(0.1f, v); // чтобы плашка не пропала совсем
        sliders[index].set().accept(v);
        Config.markDirty();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() != 0) return super.mouseClicked(event, doubled);
        double lx = event.x() / fit() - px(), ly = event.y() / fit() - py();
        int row = (int) Math.floor((ly - HEAD) / ROW);
        if (lx >= 86 && lx <= 204 && ly >= HEAD && row < sliders.length) {
            active = row;
            apply(row, event.x());
            return true;
        }
        double fy = HEAD + sliders.length * ROW + 4;
        if (ly >= fy && ly <= fy + 14) {
            int i = (int) Math.floor((lx - 12) / 27);
            if (i >= 0 && i < PRESETS.length && lx - 12 - i * 27 <= 14) {
                Config cfg = Config.get();
                cfg.hue = PRESETS[i][0];
                cfg.saturation = PRESETS[i][1];
                cfg.brightness = PRESETS[i][2];
                Config.markDirty();
                return true;
            }
        }
        if (ly >= fy + 20 && ly <= fy + 35 && lx >= 12 && lx <= 198) {
            Config.resetLook();
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (active < 0) return super.mouseDragged(event, dx, dy);
        apply(active, event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        active = -1;
        Config.saveIfDirty();
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        Config.saveIfDirty();
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
