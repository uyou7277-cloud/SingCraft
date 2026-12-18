package de.singcraft;

import de.singcraft.Studio.Icon;
import de.singcraft.Studio.Kind;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

import java.util.EnumMap;

final class LyricColorsScreen extends StudioScreen {
    private static final LyricPalette.Role[] ROLES = LyricPalette.Role.values();
    private static final int[] COLORS = {
        0xfff9ef, 0xffd580, 0xff9473, 0xff78ad, 0xc3a3ff, 0x70baff, 0x64ecc9, 0x25203b
    };
    private final Studio.Preview preview = new Studio.Preview();
    private final LyricsPlayback playback;
    private final EnumMap<LyricPalette.Role, ColorField> fields =
            new EnumMap<>(LyricPalette.Role.class);
    private int labelWidth;

    LyricColorsScreen(Screen parent, Settings settings, LyricsPlayback playback) {
        super(Component.translatable("singcraft.colors.title"), parent, settings);
        this.playback = playback;
    }

    @Override
    protected void init() {
        super.init();
        stageHeight = bodyY - stageY - 8;
        fields.clear();
        int end = inner + innerWidth;
        int cell = Math.clamp((innerWidth - 205) / COLORS.length, 11, 26);
        int start = end - 124 - cell * COLORS.length;
        labelWidth = start - inner - 14;
        for (int i = 0; i < ROLES.length; i++) {
            var role = ROLES[i];
            var title = Component.translatable(role.label);
            int center = bodyY + i * rowHeight + rowHeight / 2;
            var input =
                    new ColorField(
                            font,
                            end - 32,
                            center,
                            60,
                            title,
                            settings.colors.get(role),
                            () -> swatch(role),
                            v -> {
                                if (v == null) settings.colors.reset(role);
                                else settings.colors.set(role, v);
                            },
                            role == LyricPalette.Role.SHADOW);
            fields.put(role, input);
            for (int j = 0; j < COLORS.length; j++) {
                addSwatch(role, input, start + j * cell, center, cell, COLORS[j]);
            }
            addRenderableWidget(input);
            var reset = Component.translatable("singcraft.colors.reset_one", title);
            action(
                            end - 27,
                            center - 10,
                            22,
                            20,
                            reset,
                            Icon.RESET,
                            Kind.ICON,
                            b -> {
                                settings.colors.reset(role);
                                input.showColor(settings.colors.get(role));
                            })
                    .setTooltip(Tooltip.create(reset));
        }
        action(
                inner,
                footer,
                innerWidth / 3,
                buttonHeight,
                Component.translatable("singcraft.colors.reset_all"),
                Icon.RESET,
                Kind.QUIET,
                b -> {
                    settings.colors.resetAll();
                    fields.forEach((role, field) -> field.showColor(settings.colors.get(role)));
                });
        action(
                                inner + innerWidth / 3 + 4,
                                footer,
                                innerWidth * 3 / 4 - innerWidth / 3 - 9,
                                buttonHeight,
                                Studio.label("world_preview"),
                                Icon.PLAY,
                                Kind.SECONDARY,
                                b -> {
                                    playback.startPreview();
                                    minecraft.gui.setScreen(null);
                                })
                        .active =
                minecraft.level != null;
        done();
    }

    private int swatch(LyricPalette.Role role) {
        Integer rgb = settings.colors.get(role);
        return rgb == null ? ARGB.scaleRGB(0xff000000 | settings.colors.text, .25f) : rgb;
    }

    private void addSwatch(
            LyricPalette.Role role, ColorField input, int x, int center, int cell, int rgb) {
        int diameter = Math.min(14, cell - 3);
        var name =
                Component.translatable(
                        "singcraft.hud.toggle",
                        Component.translatable(role.label),
                        ColorField.hex(rgb));
        var swatch =
                addRenderableWidget(
                        new Button(
                                x,
                                center - rowHeight / 2,
                                cell,
                                rowHeight,
                                name,
                                b -> input.showColor(rgb),
                                msg -> msg.get()) {
                            @Override
                            protected void extractContents(
                                    GuiGraphicsExtractor g, int mx, int my, float tick) {
                                int left = x + (cell - diameter) / 2, top = center - diameter / 2;
                                boolean selected =
                                        Integer.valueOf(rgb).equals(settings.colors.get(role));
                                if (isHoveredOrFocused() || selected) {
                                    HudStyle.circle(
                                            g,
                                            left - 2,
                                            top - 2,
                                            diameter + 4,
                                            selected ? Studio.ACCENT : HudStyle.TEXT);
                                    HudStyle.circle(
                                            g, left - 1, top - 1, diameter + 2, Studio.CONTROL);
                                }
                                if (rgb == 0x25203b && !selected && !isHoveredOrFocused())
                                    HudStyle.circle(g, left - 1, top - 1, diameter + 2, 0xff565369);
                                HudStyle.circle(g, left, top, diameter, 0xff000000 | rgb);
                                if (selected)
                                    Icon.CHECK.draw(
                                            g,
                                            left + 1,
                                            top + 1,
                                            diameter - 2,
                                            rgb == 0x25203b ? HudStyle.TEXT : Studio.INK);
                            }
                        });
        swatch.setTooltip(Tooltip.create(Component.literal(ColorField.hex(rgb))));
        swatch.setTooltipDelay(java.time.Duration.ofMillis(550));
    }

    @Override
    void drawStudio(GuiGraphicsExtractor g, int top, int headerHeight, int mx, int my) {
        preview.draw(g, font, settings, inner, stageY, innerWidth, stageHeight);
        Studio.group(g, inner, bodyY, innerWidth, rowHeight, ROLES.length);
        for (int i = 0; i < ROLES.length; i++) {
            Studio.caption(
                    g,
                    font,
                    Component.translatable(ROLES[i].label),
                    inner + 10,
                    bodyY + i * rowHeight,
                    labelWidth,
                    rowHeight,
                    .96f,
                    HudStyle.TEXT,
                    false);
        }
    }
}
