package dev.manifest.dlc;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.Identifier;

public class ManifestDLC implements ClientModInitializer {
    public static final String VERSION = "1.0.0";

    private final DiscordRpc rpc = new DiscordRpc();
    private int ticks;

    @Override
    public void onInitializeClient() {
        Config.load();

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("manifestdlc", "hud"), HudRenderer::render);

        // Плавное появление при каждом входе в мир
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> HudRenderer.restartAnimation());

        // Управление мышью, пока открыт чат
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;

            ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, horizontal, vertical) ->
                    !HudRenderer.scroll(x, y, vertical));
            ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
                if (!HudRenderer.contains(event.x(), event.y())) return true;
                if (event.button() == 0) {
                    HudRenderer.startDrag(event.x(), event.y());
                    return false;
                }
                if (event.button() == 1) {
                    client.gui.setScreen(new SettingsScreen(s));
                    return false;
                }
                return true;
            });
            ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) ->
                    !HudRenderer.drag(event.x(), event.y()));
            ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> !HudRenderer.stopDrag());
            ScreenEvents.remove(screen).register(s -> {
                HudRenderer.stopDrag();
                Config.saveIfDirty();
            });
        });

        rpc.start();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (++ticks % 40 != 0) return; // раз в 2 секунды
            String server = client.level == null ? null : HudRenderer.serverName(client);
            String nick = client.getUser().getName();
            rpc.update(Config.get().discordEnabled, Config.get().discordClientId,
                    server == null ? "В главном меню"
                            : Config.get().discordShowServer ? "Играет на " + server : "Играет в Minecraft",
                    nick + " · v" + VERSION);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            Config.saveIfDirty();
            rpc.stop();
        });
    }
}
