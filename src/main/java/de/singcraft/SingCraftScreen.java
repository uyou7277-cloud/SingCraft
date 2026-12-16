package de.singcraft;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Function;

final class SingCraftScreen extends Screen {
    private final Settings settings;
    private final LyricsPlayback playback;
    private final SpotifySession spotify;
    private final KeyMapping menu;

    private enum Tab {
        LYRICS,
        MOTION,
        SKIES
    }

    private final Studio.Preview preview = new Studio.Preview();
    private Tab tab = Tab.LYRICS;
    private int top,
            left,
            panelWidth,
            panelHeight,
            inner,
            innerWidth,
            stageY,
            stageHeight,
            tabsY,
            bodyY,
            bodyHeight;
    private int rowHeight;
    private Button sourceButton;
    private Lyrics.Source shownSource;

    SingCraftScreen(
            Settings settings, LyricsPlayback playback, SpotifySession spotify, KeyMapping menu) {
        super(Component.literal("SingCraft"));
        this.settings = settings;
        this.playback = playback;
        this.spotify = spotify;
        this.menu = menu;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(492, width - 12);
        panelHeight = Math.min(310, height - 8);
        top = (height - panelHeight) / 2;
        left = (width - panelWidth) / 2;
        inner = left + 10;
        innerWidth = panelWidth - 20;
        stageY = top + 31;
        stageHeight = Math.clamp((int) (panelHeight * .31), 34, 100);
        tabsY = stageY + stageHeight + 5;
        bodyY = tabsY + 21;
        int footer = top + panelHeight - 23;
        bodyHeight = footer - 5 - bodyY;
        rowHeight = Math.min(25, bodyHeight / 4);

        int closeWidth = 24;
        addRenderableWidget(
                        Studio.button(
                                font,
                                inner + innerWidth - closeWidth,
                                top + 6,
                                closeWidth,
                                17,
                                Component.literal("×"),
                                () -> false,
                                button -> onClose()))
                .setTooltip(Tooltip.create(Component.translatable("gui.done")));
        int tabWidth = (innerWidth - 8) / 3;
        for (Tab item : Tab.values()) {
            int x = inner + item.ordinal() * (tabWidth + 4);
            addRenderableWidget(
                    Studio.button(
                            font,
                            x,
                            tabsY,
                            tabWidth,
                            17,
                            Studio.label(item.name().toLowerCase(Locale.ROOT)),
                            () -> tab == item,
                            button -> {
                                tab = item;
                                rebuildWidgets();
                            }));
        }
        switch (tab) {
            case LYRICS -> lyricsControls();
            case MOTION -> motionControls();
            case SKIES -> skyControls();
        }
        int gap = 4, col = (innerWidth - 3 * gap) / 4;
        shownSource = playback.source();
        sourceButton =
                action(
                        inner,
                        footer,
                        col,
                        17,
                        Component.literal(shownSource.label),
                        button -> ConfirmLinkScreen.confirmLinkNow(this, playback.sourcePage()));
        sourceButton.setTooltip(
                Tooltip.create(Component.translatable("singcraft.settings.source")));
        action(
                inner + col + gap,
                footer,
                col,
                17,
                Component.translatable(
                        "singcraft.settings.controls", menu.getTranslatedKeyMessage()),
                button -> minecraft.gui.setScreen(new KeyBindsScreen(this, minecraft.options)));
        action(
                inner + 2 * (col + gap),
                footer,
                col,
                17,
                Component.translatable("singcraft.hud.title"),
                button -> minecraft.gui.setScreen(new HudSettingsScreen(this, settings)));
        action(
                                inner + 3 * (col + gap),
                                footer,
                                col,
                                17,
                                Studio.label("world_preview"),
                                button -> {
                                    playback.startPreview();
                                    onClose();
                                })
                        .active =
                minecraft.level != null;
    }

    private void lyricsControls() {
        int col = (innerWidth - 5) / 2, right = inner + col + 5;
        int y = bodyY;
        toggle(inner, y, col, "enabled", () -> settings.enabled, v -> settings.enabled = v);
        toggle(
                right,
                y,
                col,
                "word_timing",
                () -> settings.wordTiming,
                v -> settings.wordTiming = v);
        y += rowHeight;
        slider(
                inner,
                y,
                col,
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
                col,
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
        toggle(inner, y, col, "shadow", () -> settings.shadow, v -> settings.shadow = v);
        slider(
                right,
                y,
                col,
                "glow",
                0,
                100,
                settings.glow,
                5,
                v -> Math.round(v) + "%",
                v -> settings.glow = (int) v);
        y += rowHeight;
        action(
                inner,
                y,
                col,
                rowHeight - 3,
                Component.translatable("singcraft.colors.title"),
                button -> minecraft.gui.setScreen(new LyricColorsScreen(this, settings, playback)));
        var light =
                slider(
                        right,
                        y,
                        col,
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

    private void motionControls() {
        int col = (innerWidth - 5) / 2, right = inner + col + 5;
        int y = bodyY;
        slider(
                inner,
                y,
                col,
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
                col,
                "offset",
                -2000,
                2000,
                settings.offsetMs,
                25,
                v -> String.format(Locale.ROOT, "%+d ms", Math.round(v)),
                v -> settings.offsetMs = (int) v);
        y += rowHeight;
        slider(
                inner,
                y,
                col,
                "height",
                .6,
                5,
                settings.height,
                .1,
                v -> String.format(Locale.ROOT, "%.1f", v),
                v -> settings.height = v);
        slider(
                right,
                y,
                col,
                "distance",
                5,
                24,
                settings.distance,
                .5,
                v -> String.format(Locale.ROOT, "%.1f", v),
                v -> settings.distance = v);
        y += rowHeight;
        toggle(inner, y, col, "sky", () -> settings.sky, v -> settings.sky = v);
        toggle(
                right,
                y,
                col,
                "see_through",
                () -> settings.seeThrough,
                v -> settings.seeThrough = v);
        y += rowHeight;
        action(
                inner,
                y,
                innerWidth,
                rowHeight - 3,
                positionLabel(),
                button -> {
                    settings.repositionPerGroup = !settings.repositionPerGroup;
                    button.setMessage(positionLabel());
                });
    }

    private void skyControls() {
        int cardW = (innerWidth - 8) / 3, cardH = (bodyHeight - 4) / 2;
        for (var theme : SkyTheme.values()) {
            int n = theme.ordinal(),
                    x = inner + n % 3 * (cardW + 4),
                    y = bodyY + n / 3 * (cardH + 4);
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
                                GuiGraphicsExtractor g, int mx, int my, float ticks) {
                            boolean selected = settings.skyTheme == theme;
                            g.fill(
                                    x,
                                    y,
                                    x + cardW,
                                    y + cardH,
                                    selected
                                            ? Studio.ACCENT
                                            : isHoveredOrFocused() ? 0xff988ba8 : Studio.CONTROL);
                            Studio.sky(g, theme, x + 2, y + 2, cardW - 4, cardH - 4);
                            g.fillGradient(
                                    x + 2,
                                    y + 2,
                                    x + cardW - 2,
                                    y + cardH - 2,
                                    0x000c0814,
                                    0xed100b1a);
                            Studio.caption(
                                    g,
                                    font,
                                    getMessage(),
                                    x + 3,
                                    y + cardH - 14,
                                    cardW - 14,
                                    13,
                                    .88f,
                                    HudStyle.TEXT,
                                    false);
                            if (selected)
                                HudStyle.circle(
                                        g, x + cardW - 12, y + cardH - 10, 5, Studio.ACCENT);
                        }
                    });
        }
    }

    private Button action(int x, int y, int w, int h, Component label, Button.OnPress click) {
        return addRenderableWidget(Studio.button(font, x, y, w, h, label, () -> false, click));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float tick) {
        Studio.background(g, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float tick) {
        HudStyle.panel(g, left, top, panelWidth, panelHeight, Studio.PANEL);
        int logoY = top + 7;
        HudStyle.panel(g, inner, logoY, 17, 17, Studio.ACCENT);
        for (int bar = 0; bar < 4; bar++) {
            int h =
                    switch (bar) {
                        case 1 -> 10;
                        case 2 -> 7;
                        default -> 4;
                    };
            int x = inner + 3 + bar * 3, y = logoY + (17 - h) / 2;
            g.fill(x, y, x + 2, y + h, Studio.INK);
        }
        HudStyle.label(g, font, title, inner + 23, top + 6, HudStyle.TEXT, 1.55f);
        Playback current = spotify.playback();
        Component status =
                current == null
                        ? Component.translatable(playback.status())
                        : Component.literal(
                                current.track().artist() + " · " + current.track().title());
        Studio.caption(
                g,
                font,
                status,
                inner + 103,
                top + 6,
                innerWidth - 135,
                16,
                .86f,
                HudStyle.MUTED,
                false);
        preview.draw(g, font, settings, inner, stageY, innerWidth, stageHeight);
        HudStyle.panel(g, inner + 5, stageY + 4, 53, 12, 0xb21c1727);
        Studio.caption(
                g,
                font,
                Studio.label("preview"),
                inner + 5,
                stageY + 4,
                53,
                12,
                .72f,
                HudStyle.TEXT,
                true);
        if (shownSource != playback.source()) {
            shownSource = playback.source();
            sourceButton.setMessage(Component.literal(shownSource.label));
        }
        super.extractRenderState(g, mx, my, tick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        settings.save();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(null);
    }

    private void toggle(
            int x, int y, int width, String key, BooleanSupplier get, Consumer<Boolean> set) {
        addRenderableWidget(Studio.toggle(font, x, y, width, rowHeight - 3, Studio.label(key), get, set));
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
            int width,
            String key,
            double min,
            double max,
            double initial,
            double step,
            Function<Double, String> label,
            DoubleConsumer apply) {
        var slider =
                new AbstractSliderButton(
                        x,
                        y,
                        width,
                        rowHeight - 3,
                        Component.empty(),
                        (initial - min) / (max - min)) {
                    private double settingValue() {
                        return Math.clamp(
                                min + Math.round(value * (max - min) / step) * step, min, max);
                    }

                    @Override
                    public void extractWidgetRenderState(
                            GuiGraphicsExtractor g, int mx, int my, float tick) {
                        int h = getHeight();
                        HudStyle.panel(
                                g,
                                x,
                                y,
                                width,
                                h,
                                isHoveredOrFocused() ? Studio.HOVER : Studio.CONTROL);
                        Studio.caption(
                                g,
                                font,
                                getMessage(),
                                x + 2,
                                y,
                                width - 4,
                                h - 3,
                                .90f,
                                active ? HudStyle.TEXT : HudStyle.MUTED,
                                false);
                        int from = x + 8,
                                to = x + width - 8,
                                fill = from + (int) Math.round((to - from) * value);
                        g.fill(from, y + h - 4, to, y + h - 3, 0xff61576e);
                        g.fill(from, y + h - 4, fill, y + h - 3, Studio.ACCENT);
                        HudStyle.circle(
                                g, fill - 2, y + h - 6, 5, active ? Studio.ACCENT : HudStyle.MUTED);
                    }

                    @Override
                    public boolean keyPressed(KeyEvent event) {
                        if (canChangeValue && (event.isLeft() || event.isRight())) {
                            double next = settingValue() + (event.isLeft() ? -step : step);
                            setValue((next - min) / (max - min));
                            return true;
                        }
                        return super.keyPressed(event);
                    }

                    @Override
                    protected void updateMessage() {
                        setMessage(
                                Component.translatable(
                                        "singcraft.settings." + key, label.apply(settingValue())));
                    }

                    @Override
                    protected void applyValue() {
                        apply.accept(settingValue());
                    }
                };
        slider.updateMessage();
        return addRenderableWidget(slider);
    }
}
