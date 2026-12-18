package de.singcraft;

import de.singcraft.Studio.Icon;
import de.singcraft.Studio.Kind;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.Function;

final class SingCraftScreen extends StudioScreen {
    private final LyricsPlayback playback;
    private final SpotifySession spotify;
    private final KeyMapping menu;

    private enum Tab {
        LYRICS(Icon.LYRICS),
        MOTION(Icon.MOTION),
        SKIES(Icon.MOON);
        final Icon icon;

        Tab(Icon icon) {
            this.icon = icon;
        }
    }

    private final Studio.Preview preview = new Studio.Preview();
    private Tab tab = Tab.LYRICS;
    private long switched;
    private float oldIndex;
    private Button sourceButton;
    private Lyrics.Source shownSource;

    SingCraftScreen(
            Settings settings, LyricsPlayback playback, SpotifySession spotify, KeyMapping menu) {
        super(Component.literal("SingCraft"), null, settings);
        this.playback = playback;
        this.spotify = spotify;
        this.menu = menu;
    }

    @Override
    protected void init() {
        super.init();
        int tabWidth = innerWidth / 3;
        for (Tab item : Tab.values()) {
            int x = inner + item.ordinal() * tabWidth;
            var text = Studio.label(item.name().toLowerCase(Locale.ROOT));
            addRenderableWidget(
                    new Button(
                            x,
                            tabsY,
                            tabWidth,
                            tabHeight,
                            text,
                            b -> {
                                if (tab == item) return;
                                oldIndex = indicator();
                                switched = System.nanoTime();
                                tab = item;
                                rebuildWidgets();
                            },
                            msg -> msg.get()) {
                        @Override
                        protected void extractContents(
                                GuiGraphicsExtractor g, int mx, int my, float tick) {
                            if (isHoveredOrFocused())
                                HudStyle.panel(
                                        g,
                                        x + 1,
                                        tabsY + 2,
                                        tabWidth - 2,
                                        tabHeight - 5,
                                        Studio.CONTROL,
                                        5);
                            int color =
                                    tab == item
                                            ? Studio.ACCENT
                                            : isHoveredOrFocused() ? HudStyle.TEXT : Studio.SUBTLE;
                            Studio.iconLabel(
                                    g, font, item.icon, text, x, tabsY, tabWidth, tabHeight, 1,
                                    color);
                        }
                    });
        }
        switch (tab) {
            case LYRICS -> lyricsControls();
            case MOTION -> motionControls();
            case SKIES -> skyControls();
        }
        int sourceW = innerWidth * 18 / 100;
        int keysW = innerWidth * 30 / 100;
        int playW = innerWidth * 28 / 100;
        int playX = inner + innerWidth - playW;
        int hudX = inner + sourceW + keysW;
        shownSource = playback.source();
        sourceButton =
                action(
                        inner,
                        footer,
                        sourceW,
                        buttonHeight,
                        Component.literal(shownSource.label),
                        Icon.LINK,
                        Kind.QUIET,
                        b -> ConfirmLinkScreen.confirmLinkNow(this, playback.sourcePage()));
        sourceButton.setTooltip(
                Tooltip.create(Component.translatable("singcraft.settings.source")));
        action(
                inner + sourceW,
                footer,
                keysW,
                buttonHeight,
                Component.translatable(
                        "singcraft.settings.controls", menu.getTranslatedKeyMessage()),
                Icon.KEYS,
                Kind.QUIET,
                b -> minecraft.gui.setScreen(new KeyBindsScreen(this, minecraft.options)));
        action(
                hudX,
                footer,
                playX - hudX - 5,
                buttonHeight,
                Component.translatable("singcraft.hud.title"),
                Icon.HUD,
                Kind.SECONDARY,
                b -> minecraft.gui.setScreen(new HudSettingsScreen(this, settings)));
        action(
                                playX,
                                footer,
                                playW,
                                buttonHeight,
                                Studio.label("world_preview"),
                                Icon.PLAY,
                                Kind.PRIMARY,
                                b -> {
                                    playback.startPreview();
                                    onClose();
                                })
                        .active =
                minecraft.level != null;
    }

    private void lyricsControls() {
        int y = bodyY;
        toggle(
                inner,
                y,
                Icon.LYRICS,
                Studio.label("enabled"),
                () -> settings.enabled,
                v -> settings.enabled = v);
        toggle(
                right,
                y,
                Icon.CLOCK,
                Studio.label("word_timing"),
                () -> settings.wordTiming,
                v -> settings.wordTiming = v);
        y += rowHeight;
        slider(
                inner,
                y,
                Icon.TEXT,
                "size",
                .04,
                .18,
                settings.size,
                .005,
                v -> Math.round(v * 1000) + "%",
                v -> settings.size = v);
        slider(
                right,
                y,
                Icon.LINES,
                "words_per_group",
                0,
                Settings.MAX_WORDS_PER_GROUP,
                settings.wordsPerGroup,
                1,
                v ->
                        v == 0
                                ? Component.translatable("singcraft.settings.whole_line")
                                        .getString()
                                : Long.toString(Math.round(v)),
                v -> settings.wordsPerGroup = (int) v);
        y += rowHeight;
        toggle(
                inner,
                y,
                Icon.SHADOW,
                Studio.label("shadow"),
                () -> settings.shadow,
                v -> settings.shadow = v);
        slider(
                right,
                y,
                Icon.SPARK,
                "glow",
                0,
                100,
                settings.glow,
                5,
                v -> Math.round(v) + "%",
                v -> settings.glow = (int) v);
        int lastY = y + rowHeight;
        addRenderableWidget(
                new Button(
                        inner,
                        lastY,
                        column,
                        rowHeight,
                        Component.translatable("singcraft.colors.title"),
                        b ->
                                minecraft.gui.setScreen(
                                        new LyricColorsScreen(this, settings, playback)),
                        msg -> msg.get()) {
                    @Override
                    protected void extractContents(
                            GuiGraphicsExtractor g, int mx, int my, float tick) {
                        int center = lastY + rowHeight / 2;
                        int fill = isHoveredOrFocused() ? Studio.HOVER : Studio.CONTROL;
                        if (isHoveredOrFocused())
                            HudStyle.panel(g, inner, lastY, column, rowHeight, fill, 7);
                        Studio.rowLabel(
                                g,
                                font,
                                Icon.PALETTE,
                                getMessage(),
                                inner,
                                lastY,
                                column - 58,
                                rowHeight,
                                true);
                        int start = inner + column - 54;
                        swatch(g, start, center, settings.colors.text, fill);
                        swatch(g, start + 9, center, settings.colors.upcoming, fill);
                        swatch(g, start + 18, center, settings.colors.highlight, fill);
                        Icon.NEXT.draw(g, inner + column - 17, center - 5, 10, Studio.ACCENT);
                    }
                });
        var light =
                slider(
                        right,
                        lastY,
                        Icon.LIGHT,
                        "light",
                        0,
                        15,
                        settings.light,
                        1,
                        v -> Math.round(v) + " / 15",
                        v -> settings.light = (int) v);
        light.active = LyricLight.available();
        light.setTooltip(
                Tooltip.create(
                        Component.translatable(
                                light.active
                                        ? "singcraft.settings.light_help"
                                        : "singcraft.settings.light_missing")));
    }

    private static void swatch(GuiGraphicsExtractor g, int x, int center, int rgb, int fill) {
        HudStyle.circle(g, x - 1, center - 7, 14, fill);
        HudStyle.circle(g, x, center - 6, 12, 0xff000000 | rgb);
    }

    private void motionControls() {
        int y = bodyY;
        slider(
                inner,
                y,
                Icon.MOTION,
                "motion",
                0,
                100,
                settings.motion,
                5,
                v -> Math.round(v) + "%",
                v -> settings.motion = (int) v);
        slider(
                right,
                y,
                Icon.CLOCK,
                "offset",
                -2000,
                2000,
                settings.offsetMs,
                25,
                v -> String.format(Locale.ROOT, "%+d ms", Math.round(v)),
                v -> settings.offsetMs = (int) v);
        y += rowHeight;
        Function<Double, String> blocks =
                v ->
                        Component.translatable(
                                        "singcraft.studio.blocks",
                                        String.format(Locale.ROOT, "%.1f", v))
                                .getString();
        slider(
                inner,
                y,
                Icon.HEIGHT,
                "height",
                .6,
                5,
                settings.height,
                .1,
                blocks,
                v -> settings.height = v);
        slider(
                right,
                y,
                Icon.DISTANCE,
                "distance",
                5,
                24,
                settings.distance,
                .5,
                blocks,
                v -> settings.distance = v);
        y += rowHeight;
        toggle(inner, y, Icon.MOON, Studio.label("sky"), () -> settings.sky, v -> settings.sky = v);
        toggle(
                right,
                y,
                Icon.EYE,
                Studio.label("see_through"),
                () -> settings.seeThrough,
                v -> settings.seeThrough = v);
        action(
                inner,
                y + rowHeight + 4,
                innerWidth,
                rowHeight - 4,
                positionLabel(),
                Icon.SHUFFLE,
                Kind.SECONDARY,
                b -> {
                    settings.repositionPerGroup = !settings.repositionPerGroup;
                    b.setMessage(positionLabel());
                });
    }

    private Component positionLabel() {
        return Component.translatable(
                settings.repositionPerGroup
                        ? "singcraft.settings.position_per_group"
                        : "singcraft.settings.position_per_line");
    }

    private AbstractSliderButton slider(
            int x,
            int y,
            Icon icon,
            String key,
            double min,
            double max,
            double initial,
            double step,
            Function<Double, String> format,
            DoubleConsumer apply) {
        return addRenderableWidget(
                Studio.slider(
                        font,
                        x,
                        y,
                        column,
                        rowHeight,
                        icon,
                        Component.translatable("singcraft.settings." + key),
                        min,
                        max,
                        initial,
                        step,
                        format,
                        apply));
    }

    private void skyControls() {
        int gap = innerWidth < 350 ? 4 : 6;
        int rows = Math.ceilDiv(SkyTheme.values().length, 3);
        int cardH = (bodyHeight - (rows - 1) * gap) / rows;
        for (var theme : SkyTheme.values()) {
            int index = theme.ordinal();
            int col = index % 3;
            int x = inner + col * (innerWidth + gap) / 3;
            int y = bodyY + index / 3 * (cardH + gap);
            int cardW = inner + (col + 1) * (innerWidth + gap) / 3 - gap - x;
            addRenderableWidget(
                    new Button(
                            x,
                            y,
                            cardW,
                            cardH,
                            theme.title(),
                            b -> settings.skyTheme = theme,
                            msg -> msg.get()) {
                        @Override
                        protected void extractContents(
                                GuiGraphicsExtractor g, int mx, int my, float tick) {
                            boolean selected = settings.skyTheme == theme;
                            int border =
                                    selected
                                            ? Studio.ACCENT
                                            : isHoveredOrFocused() ? HudStyle.TEXT : Studio.LINE;
                            int inset = selected ? 2 : 1;
                            HudStyle.panel(g, x, y, cardW, cardH, border, 7);
                            Studio.sky(
                                    g,
                                    theme,
                                    x + inset,
                                    y + inset,
                                    cardW - 2 * inset,
                                    cardH - 2 * inset);
                            g.fillGradient(
                                    x + inset,
                                    y + inset,
                                    x + cardW - inset,
                                    y + cardH - inset,
                                    0x00090919,
                                    0xf0090919);
                            Studio.corners(
                                    g,
                                    x + inset,
                                    y + inset,
                                    cardW - 2 * inset,
                                    cardH - 2 * inset,
                                    7 - inset,
                                    border);
                            Studio.corners(g, x, y, cardW, cardH, 7, Studio.PANEL);
                            Studio.caption(
                                    g,
                                    font,
                                    getMessage(),
                                    x + 8,
                                    y + cardH - 18,
                                    cardW - (cardH < 34 ? 29 : 16),
                                    15,
                                    .94f,
                                    HudStyle.TEXT,
                                    false);
                            if (selected) {
                                HudStyle.circle(g, x + cardW - 19, y + 5, 13, Studio.ACCENT);
                                Icon.CHECK.draw(g, x + cardW - 17, y + 7, 9, Studio.INK);
                            }
                        }
                    });
        }
    }

    private float indicator() {
        float t = (float) LyricAnimation.smoothstep((System.nanoTime() - switched) / 180_000_000.0);
        return oldIndex + (tab.ordinal() - oldIndex) * t;
    }

    @Override
    void drawStudio(GuiGraphicsExtractor g, int top, int headerHeight, int mx, int my) {
        Playback current = spotify.playback();
        String status =
                current == null
                        ? Component.translatable(playback.status()).getString()
                        : current.track().artist() + "  ·  " + current.track().title();
        float size = innerWidth < 350 ? .78f : .86f;
        int available = innerWidth - 143;
        var styled = Component.literal(status).setStyle(HudStyle.FACE);
        if (font.width(styled) * size > available) {
            status =
                    font.substrByWidth(styled, (int) (available / size) - 12)
                                    .getString()
                                    .stripTrailing()
                            + "…";
        }
        var text = Component.literal(status);
        int length = Studio.measure(font, text, size);
        int x = inner + innerWidth - 30 - length;
        int middle = top + headerHeight / 2;
        if (current == null) HudStyle.circle(g, x - 10, middle - 2, 5, Studio.SUBTLE);
        else
            (current.playing() ? Icon.WAVE : Icon.PAUSE)
                    .draw(g, x - 16, middle - 6, 12, Studio.MINT);
        Studio.caption(g, font, text, x, top, length + 1, headerHeight, size, Studio.SUBTLE, false);
        if (mx >= x - 16 && mx < x + length && my >= top && my < stageY) {
            Component state = Component.translatable(playback.status());
            if (current == null) g.setTooltipForNextFrame(state, mx, my);
            else g.setComponentTooltipForNextFrame(font, java.util.List.of(styled, state), mx, my);
        }
        preview.draw(g, font, settings, inner, stageY, innerWidth, stageHeight);
        int base = tabsY + tabHeight - 1;
        g.fill(inner, base, inner + innerWidth, base + 1, Studio.LINE);
        int tabW = innerWidth / 3;
        int start = inner + Math.round(tabW * indicator());
        HudStyle.panel(g, start, base - 1, tabW, 2, Studio.ACCENT);
        if (tab != Tab.SKIES) columns(g, tab == Tab.LYRICS ? 4 : 3);
        if (shownSource != playback.source()) {
            shownSource = playback.source();
            sourceButton.setMessage(Component.literal(shownSource.label));
        }
    }
}
