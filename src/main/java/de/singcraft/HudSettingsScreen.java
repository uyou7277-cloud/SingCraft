package de.singcraft;

import de.singcraft.Studio.Icon;
import de.singcraft.Studio.Kind;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class HudSettingsScreen extends StudioScreen {
    private final MusicHud renderer;
    private final long openedAt = System.nanoTime();

    HudSettingsScreen(Screen parent, Settings settings) {
        super(label("title"), parent, settings);
        renderer = new MusicHud(settings);
    }

    @Override
    protected void init() {
        super.init();
        bodyY -= rowHeight;
        stageHeight = bodyY - stageY - 6;
        HudSettings hud = settings.hud;
        int y = bodyY;
        toggle(inner, y, Icon.HUD, label("visible"), () -> hud.enabled, v -> hud.enabled = v);
        toggle(right, y, Icon.LYRICS, label("lyrics"), () -> hud.lyrics, v -> hud.lyrics = v);
        y += rowHeight;
        toggle(inner, y, Icon.WAVE, label("waveform"), () -> hud.waveform, v -> hud.waveform = v);
        toggle(
                right,
                y,
                Icon.PROGRESS,
                label("progress"),
                () -> hud.progress,
                v -> hud.progress = v);
        y += rowHeight;
        toggle(
                inner,
                y,
                Icon.EYE,
                label("show_in_menus"),
                () -> hud.showInMenus,
                v -> hud.showInMenus = v);
        int positionY = y;
        var position =
                addRenderableWidget(
                        new Button(
                                right,
                                y,
                                column,
                                rowHeight,
                                hud.position.label(),
                                b -> {
                                    var positions = HudSettings.Position.values();
                                    hud.position =
                                            positions[
                                                    (hud.position.ordinal() + 1)
                                                            % positions.length];
                                    b.setMessage(hud.position.label());
                                },
                                msg -> msg.get()) {
                            @Override
                            protected void extractContents(
                                    GuiGraphicsExtractor g, int mx, int my, float tick) {
                                if (isHoveredOrFocused())
                                    HudStyle.panel(
                                            g,
                                            right,
                                            positionY,
                                            column,
                                            rowHeight,
                                            Studio.HOVER,
                                            7);
                                Studio.rowLabel(
                                        g,
                                        font,
                                        Icon.TARGET,
                                        getMessage(),
                                        right,
                                        positionY,
                                        column - 22,
                                        rowHeight,
                                        true);
                                Icon.NEXT.draw(
                                        g,
                                        right + column - 18,
                                        positionY + (rowHeight - 10) / 2,
                                        10,
                                        Studio.ACCENT);
                            }
                        });
        position.setTooltip(Tooltip.create(label("position")));
        y += rowHeight;
        addRenderableWidget(
                Studio.slider(
                        font,
                        inner,
                        y,
                        column,
                        rowHeight,
                        Icon.SIZE,
                        label("scale"),
                        70,
                        140,
                        hud.scale,
                        1,
                        v -> Math.round(v) + "%",
                        v -> hud.scale = (int) v));
        addRenderableWidget(
                Studio.slider(
                        font,
                        right,
                        y,
                        column,
                        rowHeight,
                        Icon.OPACITY,
                        label("opacity"),
                        25,
                        100,
                        hud.opacity,
                        1,
                        v -> Math.round(v) + "%",
                        v -> hud.opacity = (int) v));
        int center = y + rowHeight + rowHeight / 2;
        addRenderableWidget(
                new ColorField(
                        font,
                        inner + column - 7,
                        center,
                        46,
                        label("accent"),
                        hud.accent,
                        () -> hud.accent,
                        v -> hud.accent = v,
                        false));
        addRenderableWidget(
                new ColorField(
                        font,
                        right + column - 7,
                        center,
                        46,
                        label("background"),
                        hud.background,
                        () -> hud.background,
                        v -> hud.background = v,
                        false));
        action(
                inner,
                footer,
                column,
                buttonHeight,
                label("reset"),
                Icon.RESET,
                Kind.QUIET,
                b -> {
                    settings.hud = new HudSettings();
                    rebuildWidgets();
                });
        done();
    }

    @Override
    void drawStudio(GuiGraphicsExtractor g, int top, int headerHeight, int mx, int my) {
        Studio.sky(g, settings.skyTheme, inner, stageY, innerWidth, stageHeight);
        g.fillGradient(
                inner, stageY, inner + innerWidth, stageY + stageHeight, 0x21101025, 0x74111020);
        Studio.corners(g, inner, stageY, innerWidth, stageHeight, 8, Studio.PANEL);
        HudSettings hud = settings.hud;
        float maxScale =
                Math.min(
                        (innerWidth - 16) / (float) MusicHud.WIDTH,
                        (stageHeight - 10) / (float) MusicHud.HEIGHT);
        float scale = Math.min(1f, maxScale / 1.4f) * hud.scale / 100f;
        int x =
                inner
                        + 8
                        + Math.round(
                                (innerWidth - 16 - MusicHud.WIDTH * scale)
                                        * hud.position.alignment);
        int y =
                hud.position.bottom
                        ? stageY + stageHeight - 6 - Math.round(MusicHud.HEIGHT * scale)
                        : stageY + 5;
        long now = System.nanoTime();
        if (hud.enabled) {
            renderer.preview(g, font, x, y, scale, now, (now - openedAt) / 1_000_000);
        } else {
            Studio.caption(
                    g,
                    font,
                    label("disabled"),
                    inner,
                    stageY,
                    innerWidth,
                    stageHeight,
                    1,
                    HudStyle.TEXT,
                    true);
        }
        columns(g, 5);
        Studio.rowLabel(
                g,
                font,
                Icon.PALETTE,
                label("accent"),
                inner,
                bodyY + 4 * rowHeight,
                column - 81,
                rowHeight,
                true);
        Studio.rowLabel(
                g,
                font,
                Icon.PALETTE,
                label("background"),
                right,
                bodyY + 4 * rowHeight,
                column - 81,
                rowHeight,
                true);
    }

    private static Component label(String key) {
        return Component.translatable("singcraft.hud." + key);
    }
}
