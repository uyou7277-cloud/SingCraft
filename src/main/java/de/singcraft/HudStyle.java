package de.singcraft;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

final class HudStyle {
    static final Style FACE = Style.EMPTY.withFont(new FontDescription.Resource(SingCraftClient.id("hud")));
    static final int TEXT = 0xfff7f1ff;
    static final int MUTED = 0xffbeb4cc;
    private static final Identifier ROUNDED = SingCraftClient.id("textures/gui/hud/rounded.png");
    private static final Identifier CIRCLE = SingCraftClient.id("textures/gui/hud/circle.png");

    private HudStyle() {}

    static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        panel(graphics, x, y, width, height, color, 10);
    }

    static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color, int maxRadius) {
        int radius = Math.min(maxRadius, Math.min(width, height) / 2);
        int right = x + width;
        int bottom = y + height;
        corner(graphics, x, y, 0, 0, radius, color);
        corner(graphics, right - radius, y, 24, 0, radius, color);
        corner(graphics, x, bottom - radius, 0, 24, radius, color);
        corner(graphics, right - radius, bottom - radius, 24, 24, radius, color);
        graphics.fill(x + radius, y, right - radius, bottom, color);
        graphics.fill(x, y + radius, x + radius, bottom - radius, color);
        graphics.fill(right - radius, y + radius, right, bottom - radius, color);
    }

    private static void corner(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int radius, int color) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, ROUNDED, x, y, u, v, radius, radius, 20, 20, 44, 44, color);
    }

    static void circle(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, CIRCLE, x, y, 0f, 0f, size, size, 64, 64, 64, 64, color);
    }

    static void text(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color, float scale) {
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale);
        graphics.text(font, text, 0, 0, color, false);
        pose.popMatrix();
    }

    static void label(GuiGraphicsExtractor graphics, Font font, Component label, int x, int y, int color, float scale) {
        text(graphics, font, label.copy().setStyle(FACE), x, y, color, scale);
    }
}
