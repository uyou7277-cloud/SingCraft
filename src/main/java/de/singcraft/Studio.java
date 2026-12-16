package de.singcraft;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class Studio {
    static final int PANEL = 0xff171622;
    static final int CONTROL = 0xff2b293b;
    static final int HOVER = 0xff443d5b;
    static final int ACCENT = 0xffcfb0ff;
    static final int INK = 0xff231633;

    static Component label(String key) {
        return Component.translatable("singcraft.studio." + key);
    }

    static void background(GuiGraphicsExtractor g, int width, int height) {
        g.fillGradient(0, 0, width, height, 0xef242036, 0xf20c1019);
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
        float scale = Math.min(size, Math.max(1, w - 8) / (float) Math.max(1, length));
        int left = centered ? x + Math.round((w - length * scale) / 2) : x + 4;
        HudStyle.text(g, font, styled, left, y + Math.round((h - 10 * scale) / 2), color, scale);
    }

    static Button button(
            Font font,
            int x,
            int y,
            int w,
            int h,
            Component label,
            BooleanSupplier selected,
            Button.OnPress action) {
        return new Button(x, y, w, h, label, action, message -> message.get()) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
                boolean on = selected.getAsBoolean();
                int fill = on ? ACCENT : isHoveredOrFocused() ? HOVER : CONTROL;
                HudStyle.panel(g, x, y, w, h, fill);
                caption(
                        g,
                        font,
                        getMessage(),
                        x,
                        y,
                        w,
                        h,
                        .96f,
                        !active ? HudStyle.MUTED : on ? INK : HudStyle.TEXT,
                        true);
            }
        };
    }

    static Button toggle(Font font, int x, int y, int w, int h, Component label,
                         BooleanSupplier read, Consumer<Boolean> write) {
        var accessible = (java.util.function.Supplier<Component>) () -> Component.translatable(
                "singcraft.hud.toggle", label, Component.translatable(read.getAsBoolean() ? "options.on" : "options.off"));
        return new Button(x, y, w, h, accessible.get(), button -> {
            write.accept(!read.getAsBoolean());
            button.setMessage(accessible.get());
        }, message -> message.get()) {
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float tick) {
                boolean on = read.getAsBoolean();
                HudStyle.panel(g, x, y, w, h, isHoveredOrFocused() ? HOVER : CONTROL);
                caption(g, font, label, x+2, y, w-29, h, .94f, HudStyle.TEXT, false);
                int sx=x+w-25, sy=y+(h-10)/2;
                HudStyle.panel(g,sx,sy,19,10,on ? ACCENT : 0xff5e566a);
                HudStyle.circle(g,sx+(on ? 10 : 2),sy+2,6,on ? INK : HudStyle.TEXT);
            }
        };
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
        private Lyrics.Line lastLine;
        private int lastLimit;
        private java.util.List<LyricGroups.Group> groups;
        private LyricGroups.Group lastGroup;
        private LyricAnimation animation;

        void draw(
                GuiGraphicsExtractor g, Font font, Settings settings, int x, int y, int w, int h) {
            sky(g, settings.skyTheme, x, y, w, h);
            g.fillGradient(x, y, x + w, y + h, 0x320c0a16, 0x95100d1b);
            g.enableScissor(x, y, x + w, y + h);
            long time =
                    Math.floorMod(
                            (System.nanoTime() - start) / 1_000_000 + settings.offsetMs, 9400);
            var lyrics = LyricsPlayback.sampleFrame(time).lyrics();
            int index = lyrics.activeLine(time);
            if (index >= 0 && settings.enabled) {
                var line = lyrics.lines().get(index);
                if (line != lastLine || lastLimit != settings.wordsPerGroup) {
                    lastLine = line;
                    lastLimit = settings.wordsPerGroup;
                    groups = LyricGroups.split(line, lastLimit);
                }
                var group = LyricGroups.at(groups, time);
                int n = groups.indexOf(group);
                if (group != lastGroup) {
                    lastGroup = group;
                    animation =
                            new LyricAnimation(
                                    group,
                                    n + 1 < groups.size()
                                            ? groups.get(n + 1).startMs()
                                            : line.endMs());
                }
                float size =
                        (float)
                                Math.clamp(
                                        1.8
                                                * (settings.size / .10)
                                                * (10 / settings.distance)
                                                * (settings.sky ? .78 : 1),
                                        .62,
                                        Math.min(3.2, h / 15.0));
                var frame =
                        animation.layout(
                                font, settings, time, Math.max(25, (int) (w * .76 / size)));
                var p = g.pose();
                p.pushMatrix();
                int placement = settings.repositionPerGroup ? n + index : index;
                p.translate(
                        x + w * (.5f + .075f * (float) Math.sin(placement * 2.1)),
                        y + h * (float) (.54 - .034 * (settings.height - 2.3)));
                p.scale(size * frame.scale());
                p.translate(0, frame.slide());
                int alpha = WorldLyrics.glowAlpha(frame.alpha(), settings.glow);
                for (var piece : frame.pieces()) {
                    if (frame.alpha() < 5) break;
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
                    g.text(
                            font,
                            piece.text(),
                            0,
                            0,
                            frame.alpha() << 24 | 0xffffff,
                            settings.shadow);
                    p.popMatrix();
                }
                p.popMatrix();
            }
            g.disableScissor();
            int progress = x + (int) (w * time / 9400);
            g.fill(x, y + h - 1, x + w, y + h, 0xff4c4555);
            g.fill(x, y + h - 1, progress, y + h, ACCENT);
        }
    }
}
