package cn.starfallplain.escapefromblockov.ui;

import net.minecraft.client.gui.GuiGraphics;

/** Shared crisp, pixel-aligned primitives for the Tarkov-inspired screens. */
public final class PixelUi {
    public static final int PANEL = 0xE6111519;
    public static final int PANEL_ALT = 0xE91B2228;
    public static final int PANEL_DEEP = 0xEE0B0F12;
    public static final int BORDER = 0xFF53616B;
    public static final int BORDER_DARK = 0xFF20282E;
    public static final int HIGHLIGHT = 0xFFB7C7C8;
    public static final int TEXT = 0xFFE4E7E6;
    public static final int TEXT_DIM = 0xFF7F8B8E;
    public static final int ACCENT = 0xFFB5C96B;
    public static final int ACCENT_DARK = 0xFF526B42;
    public static final int WARNING = 0xFFE0A34A;
    public static final int DANGER = 0xFFCE5B55;

    private PixelUi() {}

    /** Draws a sharp, two-tone panel with a one-pixel inset highlight. */
    public static void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        graphics.fill(x, y, x + width, y + height, BORDER_DARK);
        if (width > 2 && height > 2) {
            graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, PANEL);
        }
        if (width > 4 && height > 4) {
            graphics.fill(x + 2, y + 2, x + width - 2, y + 3, HIGHLIGHT);
            graphics.fill(x + 2, y + height - 3, x + width - 2, y + height - 2, BORDER);
        }
        graphics.fill(x + 1, y + 1, x + 2, y + 2, HIGHLIGHT);
        graphics.fill(x + width - 2, y + height - 2, x + width - 1, y + height - 1, BORDER);
    }

    public static void section(GuiGraphics graphics, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        graphics.fill(x, y, x + width, y + height, BORDER_DARK);
        if (width > 2 && height > 2) graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, PANEL_ALT);
        if (width > 4) graphics.fill(x + 2, y + 2, x + width - 2, y + 3, BORDER);
    }

    public static void slot(GuiGraphics graphics, int x, int y, int size, boolean active, boolean hovered) {
        slot(graphics, x, y, size, size, active, hovered);
    }

    public static void slot(GuiGraphics graphics, int x, int y, int width, int height,
                            boolean active, boolean hovered) {
        if (width <= 0 || height <= 0) return;
        int outer = hovered ? HIGHLIGHT : active ? ACCENT : BORDER_DARK;
        int inner = hovered ? 0xFF303A3D : active ? 0xFF26352B : 0xFF11171B;
        graphics.fill(x, y, x + width, y + height, outer);
        if (width > 2 && height > 2) graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, inner);
        if (width > 5 && height > 5) {
            graphics.fill(x + 2, y + 2, x + width - 2, y + 3, 0x553FFFFF);
            graphics.fill(x + 2, y + height - 3, x + width - 2, y + height - 2, 0x55000000);
        }
    }

    public static void bar(GuiGraphics graphics, int x, int y, int width, int height,
                           float ratio, int fill, int empty) {
        ratio = Math.max(0.0F, Math.min(1.0F, ratio));
        graphics.fill(x, y, x + width, y + height, BORDER_DARK);
        if (width > 2 && height > 2) {
            graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, empty);
            int filled = Math.round((width - 2) * ratio);
            if (filled > 0) graphics.fill(x + 1, y + 1, x + 1 + filled, y + height - 1, fill);
        }
    }

    public static int healthColor(float ratio, boolean disabled) {
        if (disabled || ratio <= 0.0F) return 0xFF41494D;
        if (ratio > 0.75F) return 0xFF6D9A52;
        if (ratio > 0.50F) return 0xFFB0A34F;
        if (ratio > 0.25F) return 0xFFD27B45;
        return DANGER;
    }
}
