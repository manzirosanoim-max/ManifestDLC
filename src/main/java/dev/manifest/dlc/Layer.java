package dev.manifest.dlc;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Текстура, которая перерисовывается только когда меняется содержимое (key). */
public final class Layer {
    private final Identifier id;
    private Canvas canvas;
    private NativeImage image;
    private DynamicTexture texture;
    private String key;

    Layer(String name) {
        this.id = Identifier.fromNamespaceAndPath("manifestdlc", name);
    }

    void show(GuiGraphicsExtractor graphics, int x, int y, int w, int h, String newKey, Consumer<Canvas> painter) {
        if (w <= 0 || h <= 0) return;
        if (canvas == null || canvas.width != w || canvas.height != h) {
            if (texture != null) Minecraft.getInstance().getTextureManager().release(id);
            canvas = new Canvas(w, h);
            image = new NativeImage(w, h, false);
            texture = new DynamicTexture(() -> "ManifestDLC " + id, image);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            key = null;
        }
        if (!newKey.equals(key)) {
            canvas.clear();
            painter.accept(canvas);
            for (int py = 0; py < h; py++) {
                for (int px = 0; px < w; px++) image.setPixel(px, py, canvas.pixels[py * w + px]);
            }
            texture.upload();
            key = newKey;
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, w, h, w, h);
    }
}
