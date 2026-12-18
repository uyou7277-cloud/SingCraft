package de.singcraft;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class SingCraftClient implements ClientModInitializer {
    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("singcraft", path);
    }

    @Override
    public void onInitializeClient() {
        Settings settings = Settings.load();
        CustomSky.initialize(settings);
        SpotifySession spotify = new SpotifySession();
        LyricsPlayback playback = new LyricsPlayback(spotify);
        WorldLyrics worldLyrics = new WorldLyrics(settings, playback);
        MusicHud musicHud = new MusicHud(settings);
        KeyMapping menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.singcraft.menu",
                InputConstants.Type.KEYBOARD, InputConstants.KEY_K, KeyMapping.Category.register(id("controls"))));

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> spotify.start());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            LyricLight.update(null, null, 0);
            spotify.close();
            playback.close();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null) {
                LyricLight.update(null, null, 0);
            }
            playback.tick(client.level != null && (settings.enabled || (settings.hud.enabled && settings.hud.lyrics)));
            while (menu.consumeClick()) {
                if (client.gui.screen() == null) {
                    client.gui.setScreen(new SingCraftScreen(settings, playback, spotify, menu));
                }
            }
        });
        LevelExtractionEvents.END_EXTRACTION.register(worldLyrics::extract);
        LevelRenderEvents.COLLECT_SUBMITS.register(WorldLyrics::submit);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("music_hud"), (graphics, delta) -> {
            if (Minecraft.getInstance().gui.screen() == null) {
                musicHud.render(graphics, playback, spotify, false);
            }
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof HudSettingsScreen)
                    && (!(screen instanceof StudioScreen studio) || studio.fitsMusicHud())) {
                ScreenEvents.afterExtract(screen).register((current, graphics, mouseX, mouseY, tick) ->
                        musicHud.render(graphics, playback, spotify, true));
            }
        });
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, id("attribution"), (graphics, delta) -> {
            if (worldLyrics.credit() != null) {
                var font = Minecraft.getInstance().font;
                String credit = worldLyrics.credit().label;
                graphics.text(font, credit, graphics.guiWidth() - font.width(credit) - 7,
                        graphics.guiHeight() - 14, 0xffd6d2c8);
            }
        });
    }
}
