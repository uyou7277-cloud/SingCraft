package de.singcraft;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.HexFormat;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.regex.Pattern;

final class ColorField extends EditBox {
    private static final Pattern RGB = Pattern.compile("#?[0-9a-fA-F]{6}");
    private static final HexFormat HEX = HexFormat.of().withUpperCase();
    private final IntSupplier swatch;
    private boolean valid = true;

    ColorField(
            Font font,
            int right,
            int center,
            int width,
            Component title,
            Integer initial,
            IntSupplier swatch,
            Consumer<Integer> update,
            boolean automatic) {
        super(font, right - width - 4, center - 4, width, 10, title);
        this.swatch = swatch;
        setBordered(false);
        setTextShadow(false);
        setMaxLength(7);
        setTooltip(Tooltip.create(Component.translatable("singcraft.colors.hex")));
        setTooltipDelay(java.time.Duration.ofMillis(450));
        if (automatic)
            setHint(Component.translatable("singcraft.colors.auto").withColor(Studio.SUBTLE));
        showColor(initial);
        setResponder(
                value -> {
                    boolean auto = automatic && value.isEmpty();
                    valid = auto || RGB.matcher(value).matches();
                    if (valid) {
                        update.accept(
                                auto
                                        ? null
                                        : HexFormat.fromHexDigits(
                                                value,
                                                value.startsWith("#") ? 1 : 0,
                                                value.length()));
                    }
                    setTextColor(valid ? HudStyle.TEXT : 0xffff969e);
                });
    }

    static String hex(int rgb) {
        return "#" + HEX.toHexDigits(rgb, 6);
    }

    void showColor(Integer rgb) {
        setValue(rgb == null ? "" : hex(rgb));
    }

    @Override
    public boolean isMouseOver(double mx, double my) {
        return visible
                && mx >= getX() - 20
                && mx < getX() + getWidth() + 4
                && my >= getY() - 4
                && my < getY() + 13;
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float tick) {
        int x = getX() - 20, y = getY() - 4, w = getWidth() + 24;
        int border =
                !valid
                        ? 0xfffc8eac
                        : isFocused() ? Studio.ACCENT : isHovered() ? Studio.SUBTLE : 0xff40405a;
        HudStyle.panel(g, x, y, w, 17, border, 5);
        HudStyle.panel(g, x + 1, y + 1, w - 2, 15, Studio.PANEL, 4);
        HudStyle.circle(g, x + 4, y + 3, 11, 0xff79748d);
        HudStyle.circle(g, x + 5, y + 4, 9, 0xff000000 | swatch.getAsInt());
        super.extractWidgetRenderState(g, mx, my, tick);
    }
}
