package de.singcraft;

import java.util.Locale;

final class LyricPalette {
    int text = Role.TEXT.standard;
    int highlight = Role.HIGHLIGHT.standard;
    int upcoming = Role.UPCOMING.standard;
    Integer shadow;

    Integer get(Role role) {
        return switch (role) {
            case TEXT -> text;
            case HIGHLIGHT -> highlight;
            case UPCOMING -> upcoming;
            case SHADOW -> shadow;
        };
    }

    void set(Role role, int rgb) {
        switch (role) {
            case TEXT -> text = rgb;
            case HIGHLIGHT -> highlight = rgb;
            case UPCOMING -> upcoming = rgb;
            case SHADOW -> shadow = rgb;
        }
    }

    void reset(Role role) {
        if (role == Role.SHADOW) {
            shadow = null;
        } else {
            set(role, role.standard);
        }
    }

    void resetAll() {
        for (Role role : Role.values()) {
            reset(role);
        }
    }

    void validate() {
        for (Role role : Role.values()) {
            Integer color = get(role);
            if (color != null && (color < 0 || color > 0xffffff)) {
                reset(role);
            }
        }
    }

    enum Role {
        HIGHLIGHT(0xffd580), TEXT(0xfff9ef), UPCOMING(0xaca69e), SHADOW(0x403e3c);

        final int standard;
        final String label = "singcraft.colors." + name().toLowerCase(Locale.ROOT);

        Role(int standard) {
            this.standard = standard;
        }
    }
}
