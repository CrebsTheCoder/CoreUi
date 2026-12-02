package org.crebs.coreui.menu.style;

import java.util.Objects;

/** pick the light or dark skin and set the two default text colors as 0xRRGGBB */
public record MenuTheme(ThemeColour skin, int foreground, int secondary) {
    public MenuTheme {
        Objects.requireNonNull(skin);
        validateColor(foreground);
        validateColor(secondary);
    }

    public static MenuTheme of(ThemeColour skin) {
        return switch (skin) {
            case DARK -> new MenuTheme(skin, 0xF0F0F0, 0xB5B9B6);
            case LIGHT -> new MenuTheme(skin, 0x252826, 0x575D59);
        };
    }

    private static void validateColor(int color) {
        if (color < 0 || color > 0xFFFFFF) {
            throw new IllegalArgumentException("Expected a 24-bit theme color, got " + color);
        }
    }
}
