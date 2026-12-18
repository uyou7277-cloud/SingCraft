package de.singcraft;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

final class Studio {
    static final int PANEL = 0xff11111e;
    static final int CONTROL = 0xff1d1d30;
    static final int HOVER = 0xff302c49;
    static final int LINE = 0xff323145;
    static final int ACCENT = 0xffc7acff;
    static final int INK = 0xff1a1033;
    static final int SUBTLE = 0xffadaac6;
    static final int MINT = 0xff73e9c2;
    private static final Identifier SHEET = SingCraftClient.id("textures/gui/studio.png");

    // 32px cells, in row order in studio.png.
    enum Icon {
        CLOSE,
        BACK,
        NEXT,
        CHECK,
        PLAY,
        LINK,
        KEYS,
        HUD,
        LYRICS,
        MOTION,
        MOON,
        RESET,
        TEXT,
        CLOCK,
        LINES,
        SHADOW,
        SPARK,
        LIGHT,
        TARGET,
        HEIGHT,
        DISTANCE,
        EYE,
        SIZE,
        OPACITY,
        PROGRESS,
        WAVE,
        SHUFFLE,
        PALETTE,
        CORNER,
        BRAND,
        GRADIENT,
        PAUSE;

        void draw(GuiGraphicsExtractor g, int x, int y, int size, int tint) {
            draw(g, x, y, size, size, tint);
        }

        void draw(GuiGraphicsExtractor g, int x, int y, int width, int height, int tint) {
            g.blit(
                    RenderPipelines.GUI_TEXTURED,
                    SHEET,
                    x,
                    y,
                    ordinal() % 8 * 32f,
                    ordinal() / 8 * 32f,
                    width,
                    height,
                    32,
                    32,
                    256,
                    128,
                    tint);
        }
    }

    static Component label(String key) {
        return Component.translatable("singcraft.studio." + key);
    }

    static void group(GuiGraphicsExtractor g, int x, int y, int width, int row, int count) {
        HudStyle.panel(g, x, y, width, row * count, CONTROL);
        for (int i = 1; i < count; i++) {
            g.fill(x + 9, y + i * row, x + width - 9, y + i * row + 1, LINE);
        }
    }

    // Cover the corners of rectangular sky textures with the surrounding surface.
    static void corners(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        for (int i = 0; i < 4; i++) {
            Icon.CORNER.draw(g, 0, 0, radius, color);
            pose.translate(i % 2 == 0 ? w : h, 0);
            pose.rotate((float) Math.PI / 2);
        }
        pose.popMatrix();
    }

    static int measure(Font font, Component text, float size) {
        return Math.round(font.width(text.copy().setStyle(HudStyle.FACE)) * size);
    }

    static void caption(
            GuiGraphicsExtractor g,
            Font font,
            Component text,
            int x,
            int y,
            int w,
            int h,
            float size,
            int color,
            boolean centered) {
        Component styled = text.copy().setStyle(HudStyle.FACE);
        int length = font.width(styled);
        float scale = Math.min(size, w / (float) Math.max(1, length));
        int left = centered ? x + Math.round((w - length * scale) / 2) : x;
        HudStyle.text(g, font, styled, left, y + Math.round((h - 8 * scale) / 2), color, scale);
    }

    static void iconLabel(
            GuiGraphicsExtractor g,
            Font font,
            Icon icon,
            Component text,
            int x,
            int y,
            int w,
            int h,
            float scale,
            int color) {
        int size = h < 20 ? 10 : 12;
        int gap = w < 90 ? 3 : 5;
        int length = Math.min(w - size - gap, measure(font, text, scale));
        int start = x + (w - size - gap - length) / 2;
        icon.draw(g, start, y + (h - size) / 2, size, color);
        caption(g, font, text, start + size + gap, y, length + 1, h, scale, color, false);
    }

    static void rowLabel(
            GuiGraphicsExtractor g,
            Font font,
            Icon icon,
            Component text,
            int x,
            int y,
            int w,
            int h,
            boolean active) {
        int left = 8;
        if (h >= 16 && (w >= 100 || measure(font, text, .75f) <= w - 24)) {
            icon.draw(g, x + left, y + (h - 11) / 2, 11, active ? ACCENT : SUBTLE);
            left += 16;
        }
        caption(
                g,
                font,
                text,
                x + left,
                y,
                w - left,
                h,
                .94f,
                active ? HudStyle.TEXT : SUBTLE,
                false);
    }

    enum Kind {
        ICON,
        SECONDARY,
        PRIMARY,
        QUIET
    }

    static Button button(
            Font font,
            int x,
            int y,
            int w,
            int h,
            Component label,
            Icon icon,
            Kind kind,
            Button.OnPress action) {
        return new Button(x, y, w, h, label, action, message -> message.get()) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
                boolean hover = active && isHoveredOrFocused();
                boolean primary = active && kind == Kind.PRIMARY;
                if (primary) {
                    HudStyle.panel(g, x, y + 1, w, h, 0xff8167cb, 6);
                    Icon.GRADIENT.draw(g, x, y, w, h, -1);
                    if (hover) g.fill(x, y, x + w, y + h, 0x55ffffff);
                    corners(g, x, y, w, h, 6, PANEL);
                } else if (hover || kind == Kind.SECONDARY || kind == Kind.PRIMARY) {
                    HudStyle.panel(g, x, y, w, h, hover ? HOVER : CONTROL, 6);
                }
                int color =
                        !active
                                ? 0xff87829e
                                : primary
                                        ? INK
                                        : hover || kind == Kind.SECONDARY ? HudStyle.TEXT : SUBTLE;
                if (kind == Kind.ICON) {
                    icon.draw(g, x + (w - 12) / 2, y + (h - 12) / 2, 12, color);
                } else {
                    iconLabel(
                            g,
                            font,
                            icon,
                            getMessage(),
                            x + 4,
                            y,
                            w - 8,
                            h,
                            primary ? .96f : .89f,
                            color);
                }
            }
        };
    }

    static Button toggle(
            Font font,
            int x,
            int y,
            int w,
            int h,
            Icon icon,
            Component label,
            BooleanSupplier read,
            Consumer<Boolean> write) {
        Supplier<Component> accessible =
                () ->
                        Component.translatable(
                                "singcraft.hud.toggle",
                                label,
                                Component.translatable(
                                        read.getAsBoolean() ? "options.on" : "options.off"));
        return new Button(
                x,
                y,
                w,
                h,
                accessible.get(),
                b -> {
                    write.accept(!read.getAsBoolean());
                    b.setMessage(accessible.get());
                },
                message -> message.get()) {
            private boolean last = read.getAsBoolean();
            private long changed;

            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
                boolean on = read.getAsBoolean();
                long now = System.nanoTime();
                if (on != last) {
                    changed = now;
                    last = on;
                }
                float t = (float) LyricAnimation.smoothstep((now - changed) / 140_000_000.0);
                if (!on) t = 1 - t;
                if (isHoveredOrFocused()) HudStyle.panel(g, x, y, w, h, HOVER, 7);
                rowLabel(g, font, icon, label, x, y, w - 36, h, true);
                int sx = x + w - 30, sy = y + (h - 12) / 2;
                HudStyle.panel(g, sx, sy, 22, 12, ARGB.srgbLerp(t, 0xff53526a, ACCENT));
                HudStyle.circle(
                        g,
                        sx + 2 + Math.round(10 * t),
                        sy + 2,
                        8,
                        ARGB.srgbLerp(t, HudStyle.TEXT, INK));
            }
        };
    }

    static AbstractSliderButton slider(
            Font font,
            int x,
            int y,
            int w,
            int h,
            Icon icon,
            Component label,
            double min,
            double max,
            double initial,
            double step,
            Function<Double, String> format,
            DoubleConsumer apply) {
        var slider =
                new AbstractSliderButton(
                        x, y, w, h, Component.empty(), (initial - min) / (max - min)) {
                    private Component display;

                    private double settingValue() {
                        return Math.clamp(
                                min + Math.round(value * (max - min) / step) * step, min, max);
                    }

                    @Override
                    public void extractWidgetRenderState(
                            GuiGraphicsExtractor g, int mx, int my, float tick) {
                        boolean hover = active && isHoveredOrFocused();
                        if (hover) HudStyle.panel(g, x, y, w, h, HOVER, 7);
                        int color = active ? ACCENT : 0xff88859e;
                        int valueWidth = measure(font, display, .9f);
                        int textH = h - (h >= 27 ? 9 : 6);
                        rowLabel(g, font, icon, label, x, y, w - valueWidth - 14, textH, active);
                        caption(
                                g,
                                font,
                                display,
                                x + w - 9 - valueWidth,
                                y,
                                valueWidth + 1,
                                textH,
                                .90f,
                                color,
                                false);
                        int from = x + 10, to = x + w - 10, baseline = y + textH;
                        int thumb =
                                from
                                        + (int)
                                                Math.round(
                                                        (to - from)
                                                                * (settingValue() - min)
                                                                / (max - min));
                        g.fill(from, baseline, to, baseline + 2, 0xff47445e);
                        if (thumb > from) g.fill(from, baseline, thumb, baseline + 2, color);
                        if (hover) HudStyle.circle(g, thumb - 5, baseline - 4, 10, 0x45c7acff);
                        HudStyle.circle(g, thumb - 3, baseline - 2, 6, active ? 0xffeee6ff : color);
                    }

                    @Override
                    public void onClick(MouseButtonEvent event, boolean doubleClick) {
                        setValue((event.x() - x - 10) / (w - 20));
                    }

                    @Override
                    protected void onDrag(MouseButtonEvent event, double dx, double dy) {
                        onClick(event, false);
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
                        display = Component.literal(format.apply(settingValue()));
                        setMessage(Component.translatable("singcraft.hud.toggle", label, display));
                    }

                    @Override
                    protected void applyValue() {
                        apply.accept(settingValue());
                    }
                };
        slider.updateMessage();
        return slider;
    }

    static void sky(GuiGraphicsExtractor g, SkyTheme theme, int x, int y, int width, int height) {
        // Crop the photograph to fill the panel without distorting the sun or the horizon.
        int cropW = Math.min(512, Math.max(1, 216 * width / height));
        int cropH = Math.min(216, Math.max(1, 512 * height / width));
        g.blit(
                RenderPipelines.GUI_TEXTURED,
                theme.thumbnail,
                x,
                y,
                (512 - cropW) / 2f,
                (216 - cropH) / 2f,
                width,
                height,
                cropW,
                cropH,
                512,
                216);
    }

    static final class Preview {
        private final long start = System.nanoTime();
        private final LyricSequence sequence = new LyricSequence();

        void draw(
                GuiGraphicsExtractor g, Font font, Settings settings, int x, int y, int w, int h) {
            sky(g, settings.skyTheme, x, y, w, h);
            g.fillGradient(x, y, x + w, y + h, 0x73100d1b, 0x88100d1b);
            g.enableScissor(x, y, x + w, y + h);
            long time =
                    Math.floorMod(
                            (System.nanoTime() - start) / 1_000_000 + settings.offsetMs, 9400);
            var lyrics = LyricsPlayback.sampleFrame(time).lyrics();
            int index = lyrics.activeLine(time);
            if (index >= 0 && settings.enabled) {
                sequence.update(lyrics, index, settings.wordsPerGroup, time);
                float size =
                        (float)
                                Math.clamp(
                                        1.8
                                                * (settings.size / .10)
                                                * (10 / settings.distance)
                                                * (settings.sky ? .78 : 1),
                                        .62,
                                        Math.min(3.2, h / 15.0));
                if (sequence.previous() != null && settings.motion > 0) {
                    drawCue(g, font, settings, x, y, w, h, size, sequence.previous(), time);
                }
                drawCue(g, font, settings, x, y, w, h, size, sequence.current(), time);
            } else {
                sequence.clear();
            }
            g.disableScissor();
            corners(g, x, y, w, h, 8, PANEL);
            if (!settings.enabled) {
                caption(
                        g,
                        font,
                        Component.translatable("singcraft.status.disabled"),
                        x + 5,
                        y,
                        w - 10,
                        h,
                        1,
                        HudStyle.TEXT,
                        true);
            }
            if (h >= 52) {
                Component preview = label("preview");
                int tag = measure(font, preview, .78f) + 20;
                HudStyle.panel(g, x + 7, y + 6, tag, 13, 0xc4121122);
                HudStyle.circle(g, x + 12, y + 10, 5, settings.enabled ? MINT : SUBTLE);
                caption(g, font, preview, x + 21, y + 6, tag - 16, 13, .78f, HudStyle.TEXT, false);
                Component theme = settings.skyTheme.title();
                int titleWidth = measure(font, theme, .8f);
                Icon.MOON.draw(g, x + w - titleWidth - 23, y + 8, 10, HudStyle.TEXT);
                caption(
                        g,
                        font,
                        theme,
                        x + w - titleWidth - 9,
                        y + 6,
                        titleWidth + 1,
                        13,
                        .8f,
                        HudStyle.TEXT,
                        false);
            }
            int progress = x + 10 + (int) ((w - 20) * time / 9400);
            g.fill(x + 10, y + h - 7, x + w - 10, y + h - 6, 0x68ffffff);
            if (settings.enabled) {
                g.fill(x + 10, y + h - 7, progress, y + h - 6, ACCENT);
                HudStyle.circle(g, progress - 2, y + h - 9, 5, HudStyle.TEXT);
            }
        }

        private void drawCue(
                GuiGraphicsExtractor g,
                Font font,
                Settings settings,
                int x,
                int y,
                int w,
                int h,
                float size,
                LyricSequence.Cue cue,
                long time) {
            var motion = sequence.motion(cue, time, settings.motion);
            var frame =
                    cue.animation()
                            .layout(
                                    font,
                                    settings,
                                    time,
                                    Math.max(25, (int) (w * .76 / size)),
                                    motion);
            if (frame.alpha() < 5) return;
            var p = g.pose();
            p.pushMatrix();
            int placement = cue.line() + (settings.repositionPerGroup ? cue.group() : 0);
            p.translate(
                    x + w * (.5f + .075f * (float) Math.sin(placement * 2.1)),
                    y + h * (float) (.54 - .034 * (settings.height - 2.3)));
            p.scale(size * frame.scale());
            p.translate(0, frame.slide());
            int alpha = WorldLyrics.glowAlpha(frame.alpha(), settings.glow);
            for (var piece : frame.pieces()) {
                p.pushMatrix();
                p.translate(piece.x(), piece.y());
                if (alpha >= 26) {
                    var glow = WorldLyrics.tint(piece.text(), settings.colors.highlight);
                    for (float[] dir : WorldLyrics.GLOW_OFFSETS) {
                        p.pushMatrix();
                        float r = WorldLyrics.glowRadius(settings.glow);
                        p.translate(dir[0] * r, dir[1] * r);
                        g.text(font, glow, 0, 0, alpha << 24 | 0xffffff, false);
                        p.popMatrix();
                    }
                }
                g.text(font, piece.text(), 0, 0, frame.alpha() << 24 | 0xffffff, settings.shadow);
                p.popMatrix();
            }
            p.popMatrix();
        }
    }
}
