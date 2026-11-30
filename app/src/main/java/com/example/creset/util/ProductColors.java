package com.example.creset.util;

public final class ProductColors {

    private static final int[] PALETTE = {
            0xFF7FB4C8,
            0xFFE7CF5A,
            0xFFF0A672,
            0xFFB95C93,
            0xFF6BAE7F,
            0xFF8C8FD9,
            0xFFD9726B,
            0xFF5FA9A4,
    };

    private ProductColors() {
    }

    public static int count() {
        return PALETTE.length;
    }

    public static int bottle(int index) {
        return PALETTE[Math.floorMod(index, PALETTE.length)];
    }

    public static int tile(int index) {
        return mixWithWhite(bottle(index), 0.78f);
    }

    static int mixWithWhite(int color, float amount) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        r = Math.round(r + (255 - r) * amount);
        g = Math.round(g + (255 - g) * amount);
        b = Math.round(b + (255 - b) * amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
