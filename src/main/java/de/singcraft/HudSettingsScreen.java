package de.singcraft;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.HexFormat;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;

final class HudSettingsScreen extends Screen {
    private static final Pattern RGB = Pattern.compile("#?[0-9a-fA-F]{6}");
    private static final int CONTROL_HEIGHT = 16;
    private static final int GAP = 6;
    private static final int PANEL_HEIGHT = 216;
    private final Screen parent;
    private final Settings settings;
    private final MusicHud renderer;
    private final long openedAt = System.nanoTime();
    private int top;
    private int left;
    private int panelWidth;
    private int inner;
    private int column;

    HudSettingsScreen(Screen parent, Settings settings) {
        super(label("title"));
        this.parent = parent;
        this.settings = settings;
        this.renderer = new MusicHud(settings);
    }

    @Override
    protected void init() {
        panelWidth = Math.min(372, width - 20);
        left = (width - panelWidth) / 2;
        top = Math.max(1, (height - PANEL_HEIGHT) / 2);
        inner = left + 12;
        column = (panelWidth - 24 - GAP) / 2;
        int right = inner + column + GAP;
        HudSettings hud = settings.hud;

        toggle(inner, top + 90, "visible", () -> hud.enabled, value -> hud.enabled = value);
        toggle(right, top + 90, "lyrics", () -> hud.lyrics, value -> hud.lyrics = value);
        toggle(inner, top + 110, "waveform", () -> hud.waveform, value -> hud.waveform = value);
        toggle(right, top + 110, "progress", () -> hud.progress, value -> hud.progress = value);
        button(inner, top + 130, column, hud.position.label(), control -> {
            var positions = HudSettings.Position.values();
            hud.position = positions[(hud.position.ordinal() + 1) % positions.length];
            control.setMessage(hud.position.label());
        }).setTooltip(Tooltip.create(label("position")));
        slider(right, top + 130, "scale", 70, 140, hud.scale, value -> hud.scale = value);
        slider(inner, top + 150, "opacity", 25, 100, hud.opacity, value -> hud.opacity = value);
        colorField(right, top + 150, "accent", hud.accent, value -> hud.accent = value);
        colorField(right, top + 170, "background", hud.background, value -> hud.background = value);
        button(inner, top + 170, column, label("reset"), control -> {
            settings.hud = new HudSettings();
            rebuildWidgets();
        });
        button(inner, top + 192, panelWidth - 24, Component.translatable("gui.done"), control -> onClose());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Studio.background(graphics, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        HudStyle.panel(graphics, left, top, panelWidth, PANEL_HEIGHT, 0xf013111c);
        HudStyle.label(graphics, font, title, inner, top + 9, HudStyle.TEXT, 1.30f);
        int stageWidth = panelWidth - 24;
        int stageTop = top + 29;
        HudStyle.panel(graphics, inner, stageTop, stageWidth, 55, 0xff2a2339);
        HudSettings hud = settings.hud;
        float scale = Math.min(0.85f, (stageWidth - 12) / (MusicHud.WIDTH * 1.4f)) * hud.scale / 100f;
        int x = inner + 6 + Math.round((stageWidth - 12 - MusicHud.WIDTH * scale) * hud.position.alignment);
        int y = hud.position.bottom ? stageTop + 50 - Math.round(MusicHud.HEIGHT * scale) : stageTop + 4;
        long now = System.nanoTime();
        if (hud.enabled) {
            renderer.preview(graphics, font, x, y, scale, now, (now - openedAt) / 1_000_000);
        } else {
            Component disabled = label("disabled").setStyle(HudStyle.FACE);
            HudStyle.text(graphics, font, disabled, (width - font.width(disabled)) / 2, stageTop + 22, HudStyle.MUTED, 1);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void toggle(int x, int y, String key, BooleanSupplier read, Consumer<Boolean> write) {
        addRenderableWidget(Studio.toggle(font, x, y, column, CONTROL_HEIGHT, label(key), read, write));
    }
    private void slider(int x, int y, String key, int min, int max, int initial, IntConsumer update) {
        var slider = new AbstractSliderButton(x, y, column, CONTROL_HEIGHT, Component.literal(""), (initial - min) / (double) (max - min)) {
            @Override
            public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tick) {
                drawControl(graphics, font, getMessage(), getX(), getY(), getWidth(), isHoveredOrFocused());
                int track = getWidth() - 14;
                graphics.fill(getX() + 7, getY() + 13, getX() + 7 + track, getY() + 14, 0xff514667);
                graphics.fill(getX() + 7, getY() + 13, getX() + 7 + (int) (track * value),
                        getY() + 14, 0xff000000 | settings.hud.accent);
            }

            @Override
            public boolean keyPressed(KeyEvent event) {
                if (canChangeValue && (event.isLeft() || event.isRight())) {
                    setValue(value + (event.isLeft() ? -1 : 1) / (double) (max - min));
                    return true;
                }
                return super.keyPressed(event);
            }

            @Override
            protected void updateMessage() {
                setMessage(Component.translatable("singcraft.hud.percent", label(key), min + Math.round(value * (max - min))));
            }

            @Override
            protected void applyValue() {
                update.accept(min + (int) Math.round(value * (max - min)));
            }
        };
        slider.updateMessage();
        addRenderableWidget(slider);
    }

    private void colorField(int x, int y, String key, int color, IntConsumer update) {
        var field = new EditBox(font, x + column - 49, y + 4, 46, 10, label(key));
        field.setBordered(false);
        field.setTextShadow(false);
        addRenderableOnly((graphics, mouseX, mouseY, tick) -> {
            drawControl(graphics, font, label(key), x, y, column - 58, false);
            HudStyle.panel(graphics, x + column - 53, y, 53, CONTROL_HEIGHT,
                    field.isFocused() || field.isHovered() ? 0xff534069 : 0xff322941);
        });
        field.setMaxLength(7);
        field.setValue("#" + HexFormat.of().withUpperCase().toHexDigits(color, 6));
        field.setTooltip(Tooltip.create(label("hex")));
        field.setResponder(value -> {
            boolean valid = RGB.matcher(value).matches();
            if (valid) {
                update.accept(HexFormat.fromHexDigits(value, value.startsWith("#") ? 1 : 0, value.length()));
            }
            field.setTextColor(valid ? HudStyle.TEXT : 0xffff969e);
        });
        addRenderableWidget(field);
    }

    private Button button(int x, int y, int width, Component title, Button.OnPress action) {
        return addRenderableWidget(new ModernButton(font, x, y, width, title, action));
    }

    private static void drawControl(GuiGraphicsExtractor graphics, Font font, Component label, int x, int y,
                                    int width, boolean highlighted) {
        HudStyle.panel(graphics, x, y, width, CONTROL_HEIGHT, highlighted ? 0xff534069 : 0xff322941);
        Component styled = label.copy().setStyle(HudStyle.FACE);
        int textWidth = font.width(styled);
        float scale = Math.min(0.85f, (width - 8) / (float) Math.max(1, textWidth));
        HudStyle.text(graphics, font, styled, x + Math.round((width - textWidth * scale) / 2), y + 3, HudStyle.TEXT, scale);
    }

    private static MutableComponent label(String key) {
        return Component.translatable("singcraft.hud." + key);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        settings.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class ModernButton extends Button {
        private final Font font;

        private ModernButton(Font font, int x, int y, int width, Component label, OnPress action) {
            super(x, y, width, CONTROL_HEIGHT, label, action, DEFAULT_NARRATION);
            this.font = font;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tick) {
            drawControl(graphics, font, getMessage(), getX(), getY(), getWidth(), isHoveredOrFocused());
        }
    }
}
