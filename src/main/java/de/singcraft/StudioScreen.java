package de.singcraft;

import de.singcraft.Studio.Icon;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Keep the preview, control grid and footer aligned when navigating between editors. */
abstract class StudioScreen extends Screen {
    final Settings settings;
    private final Screen parent;
    private int left, top, panelWidth, panelHeight, headerHeight;
    int inner, innerWidth, column, right, stageY, stageHeight, tabsY, tabHeight;
    int bodyY, bodyHeight, rowHeight, footer, buttonHeight;

    StudioScreen(Component title, Screen parent, Settings settings) {
        super(title);
        this.parent = parent;
        this.settings = settings;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(496, width - 12);
        panelHeight = Math.min(328, height - 10);
        top = (height - panelHeight) / 2;
        left = (width - panelWidth) / 2;
        int pad = panelWidth < 390 ? 8 : 12;
        inner = left + pad;
        innerWidth = panelWidth - 2 * pad;
        int gap = innerWidth < 350 ? 5 : 8;
        column = (innerWidth - gap) / 2;
        right = inner + innerWidth - column;

        headerHeight = Math.clamp(panelHeight / 9, 25, 36);
        stageY = top + headerHeight;
        tabHeight = Math.clamp(panelHeight / 10, 21, 31);
        rowHeight = Math.clamp(panelHeight / 10, 19, 32);
        buttonHeight = Math.clamp(panelHeight / 13, 17, 24);
        int margin = Math.clamp(panelHeight / 32, 5, 10);
        footer = top + panelHeight - margin - buttonHeight;
        bodyHeight = rowHeight * 4;
        bodyY = footer - margin - bodyHeight;
        tabsY = bodyY - margin + 2 - tabHeight;
        stageHeight = tabsY - stageY;
        if (parent != null) {
            action(
                    inner,
                    top + (headerHeight - 20) / 2,
                    20,
                    20,
                    Component.translatable("gui.back"),
                    Icon.BACK,
                    Studio.Kind.ICON,
                    b -> onClose());
        } else {
            action(
                            inner + innerWidth - 20,
                            top + (headerHeight - 20) / 2,
                            20,
                            20,
                            Component.translatable("gui.done"),
                            Icon.CLOSE,
                            Studio.Kind.ICON,
                            b -> onClose())
                    .setTooltip(Tooltip.create(Component.translatable("gui.done")));
        }
    }

    @Override
    public final void extractBackground(GuiGraphicsExtractor g, int mx, int my, float tick) {
        Studio.sky(g, settings.skyTheme, 0, 0, width, height);
        g.fillGradient(0, 0, width, height, 0xb6111022, 0xf1060710);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float tick) {
        for (int i = 3; i > 0; i--) {
            int d = i * 3;
            HudStyle.panel(
                    g, left - d, top - d + 4, panelWidth + d * 2, panelHeight + d * 2, 0x21000009);
        }
        HudStyle.panel(g, left - 1, top - 1, panelWidth + 2, panelHeight + 2, 0xff49435e);
        HudStyle.panel(g, left, top, panelWidth, panelHeight, Studio.PANEL);
        if (parent == null) Icon.BRAND.draw(g, inner, top + (headerHeight - 19) / 2, 19, -1);
        Studio.caption(
                g,
                font,
                title,
                inner + 25,
                top,
                innerWidth - 56,
                headerHeight,
                parent == null ? 1.48f : 1.26f,
                HudStyle.TEXT,
                false);
        drawStudio(g, top, headerHeight, mx, my);
        super.extractRenderState(g, mx, my, tick);
    }

    abstract void drawStudio(GuiGraphicsExtractor g, int top, int headerHeight, int mx, int my);

    boolean fitsMusicHud() {
        return top > 12 + MusicHud.HEIGHT * settings.hud.scale / 100;
    }

    void columns(GuiGraphicsExtractor g, int rows) {
        Studio.group(g, inner, bodyY, column, rowHeight, rows);
        Studio.group(g, right, bodyY, column, rowHeight, rows);
    }

    Button action(
            int x,
            int y,
            int w,
            int h,
            Component text,
            Icon icon,
            Studio.Kind kind,
            Button.OnPress click) {
        return addRenderableWidget(Studio.button(font, x, y, w, h, text, icon, kind, click));
    }

    void toggle(
            int x, int y, Icon icon, Component label, BooleanSupplier get, Consumer<Boolean> set) {
        addRenderableWidget(Studio.toggle(font, x, y, column, rowHeight, icon, label, get, set));
    }

    void done() {
        int w = innerWidth / 4;
        action(
                inner + innerWidth - w,
                footer,
                w,
                buttonHeight,
                Component.translatable("gui.done"),
                Icon.CHECK,
                Studio.Kind.PRIMARY,
                b -> onClose());
    }

    @Override
    public final void removed() {
        settings.save();
    }

    @Override
    public final boolean isPauseScreen() {
        return false;
    }

    @Override
    public final void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
