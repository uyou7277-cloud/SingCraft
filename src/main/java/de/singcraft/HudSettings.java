package de.singcraft;

import net.minecraft.network.chat.Component;

import java.util.Locale;

final class HudSettings {
    static final int DEFAULT_ACCENT = 0xd7b8ff;
    static final int DEFAULT_BACKGROUND = 0x15121e;
    boolean enabled = true;
    boolean lyrics = true;
    boolean showInMenus = false;
    boolean waveform = true;
    boolean progress = true;
    Position position = Position.TOP_CENTER;
    int scale = 100;
    int opacity = 92;
    int accent = DEFAULT_ACCENT;
    int background = DEFAULT_BACKGROUND;

    void validate() {
        if (position == null) {
            position = Position.TOP_CENTER;
        }
        scale = Math.clamp(scale, 70, 140);
        opacity = Math.clamp(opacity, 25, 100);
        if (accent < 0 || accent > 0xffffff) {
            accent = DEFAULT_ACCENT;
        }
        if (background < 0 || background > 0xffffff) {
            background = DEFAULT_BACKGROUND;
        }
    }

    enum Position {
        TOP_CENTER(0.5f, false), TOP_RIGHT(1, false), BOTTOM_RIGHT(1, true),
        BOTTOM_CENTER(0.5f, true), BOTTOM_LEFT(0, true), TOP_LEFT(0, false);

        final float alignment;
        final boolean bottom;

        Position(float alignment, boolean bottom) {
            this.alignment = alignment;
            this.bottom = bottom;
        }

        Component label() {
            return Component.translatable("singcraft.hud." + name().toLowerCase(Locale.ROOT));
        }
    }
}
