package cn.starfallplain.escapefromblockov.ui;

import net.minecraft.client.gui.GuiGraphics;

/** Shared crisp, pixel-aligned primitives for the Tarkov-inspired screens. */
public final class PixelUi {
    public static final int PANEL = 0xE80A1218;
    public static final int PANEL_ALT = 0xEC111C24;
    public static final int PANEL_DEEP = 0xF0060B0F;
    public static final int BORDER = 0xFF41515A;
    public static final int BORDER_DARK = 0xFF1B262D;
    public static final int HIGHLIGHT = 0xFFB9C5C8;
    public static final int TEXT = 0xFFDCE2E2;
    public static final int TEXT_DIM = 0xFF8A999F;
    public static final int TEXT_FAINT = 0xFF59676E;
    public static final int ACCENT = 0xFFD4A24A;
    public static final int ACCENT_DARK = 0xFF6A4C25;
    public static final int WARNING = 0xFFE0A34A;
    public static final int DANGER = 0xFFC95A52;
    public static final int INFO = 0xFF6F9FB2;
    public static final int SLOT_BG = 0xFF0B1217;
    public static final int SLOT_BG_HOVER = 0xFF16232B;
    public static final int HATCH = 0xFF1B282F;
    public static final int NAV_DARK = 0xFF101B23;
    public static final int NAV_LIGHT = 0xFF23343F;
    public static final int TAB_ACTIVE = 0xFFC3CCD0;
    public static final int TAB_ACTIVE_EDGE = 0xFFF0F3F3;
    public static final int TAB_TEXT = 0xFFC9D3D5;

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
        int inner = hovered ? 0xFF1D2C35 : active ? 0xFF132029 : SLOT_BG;
        graphics.fill(x, y, x + width, y + height, outer);
        if (width > 2 && height > 2) graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, inner);
        if (width > 5 && height > 5) {
            graphics.fill(x + 2, y + 2, x + width - 2, y + 3, 0x33455A66);
            graphics.fill(x + 2, y + height - 3, x + width - 2, y + height - 2, 0x66000000);
        }
    }

    /** Dense Tarkov-like slot: a cold steel frame, recessed interior and diagonal empty hatch. */
    public static void tacticalSlot(GuiGraphics graphics, int x, int y, int width, int height,
                                    boolean occupied, boolean hovered) {
        if (width <= 0 || height <= 0) return;
        int border = hovered ? HIGHLIGHT : occupied ? 0xFF61717A : 0xFF33424A;
        int fill = hovered ? SLOT_BG_HOVER : occupied ? 0xFF111D25 : SLOT_BG;
        graphics.fill(x, y, x + width, y + height, border);
        if (width > 2 && height > 2) {
            graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, fill);
            graphics.fill(x + 1, y + 1, x + width - 1, y + 2, 0x262B3D46);
            graphics.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, 0x70000000);
        }
        if (!occupied && width >= 8 && height >= 8) {
            // Three restrained diagonal marks echo the EFT empty-slot hatching without
            // producing visual noise in a 16 px cell.
            int bottom = y + height - 2;
            for (int i = 0; i < 3; i++) {
                int sx = x + 3 + i * 5;
                for (int step = 0; step < 4; step++) {
                    int px = sx + step;
                    int py = bottom - step;
                    if (px > x && px < x + width - 2 && py > y + 1 && py < y + height - 1) {
                        graphics.fill(px, py, px + 1, py + 1, HATCH);
                    }
                }
            }
        }
    }

    /**
     * Wide primary/secondary weapon slot. The entire recessed rectangle is a real slot hit
     * target; the left steel rule and restrained hatching keep empty cards readable without
     * overpowering item icons or labels.
     */
    public static void weaponSlot(GuiGraphics graphics, int x, int y, int width, int height,
                                  boolean occupied, boolean hovered) {
        if (width <= 0 || height <= 0) return;
        int border = hovered ? HIGHLIGHT : occupied ? 0xFF6A7C85 : 0xFF394A53;
        int fillTop = hovered ? 0xFF192A34 : occupied ? 0xFF12212A : 0xFF0B151B;
        int fillBottom = hovered ? 0xFF0D181F : occupied ? 0xFF0C171E : 0xFF070D12;

        graphics.fill(x, y, x + width, y + height, border);
        if (width > 2 && height > 2) {
            graphics.fillGradient(x + 1, y + 1, x + width - 1, y + height - 1,
                    fillTop, fillBottom);
            graphics.fill(x + 1, y + 1, x + width - 1, y + 2, 0x3C61757F);
            graphics.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, 0xA0000000);
        }
        if (!occupied && width > 20 && height > 8) {
            int bottom = y + height - 3;
            for (int start = x + 7; start < x + width - 4; start += 13) {
                for (int step = 0; step < 5; step++) {
                    int px = start + step;
                    int py = bottom - step;
                    if (px <= x + 1 || px >= x + width - 2
                            || py <= y + 2 || py >= y + height - 2) continue;
                    graphics.fill(px, py, px + 1, py + 1, HATCH);
                }
            }
        }
        int rule = hovered ? HIGHLIGHT : occupied ? ACCENT : ACCENT_DARK;
        if (height > 6) {
            graphics.fill(x + 2, y + 4, x + 4, y + height - 4, rule);
            graphics.fill(x + 4, y + 5, x + 5, y + height - 5, 0x66000000);
        }
    }

    /** Full-screen blue-black backdrop with restrained scanlines and low-contrast light falloff. */
    public static void screenBackdrop(GuiGraphics graphics, int width, int height) {
        graphics.fill(0, 0, width, height, 0xF0060B0F);
        graphics.fillGradient(0, 0, width, height, 0xF0081118, 0xF00B1217);
        // Broad diagonal veil mirrors the cold light sweep in the reference equipment page.
        for (int i = 0; i < 7; i++) {
            int x = width * 42 / 100 + i * 38;
            graphics.fill(x, 0, x + 2, height, 0x061A3440);
        }
        for (int y = 18; y < height; y += 4) {
            graphics.fill(0, y, width, y + 1, 0x09000000);
        }
    }

    /** Unified dark equipment surface. Columns sit on this surface and remain visually connected. */
    public static void equipmentSurface(GuiGraphics graphics, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        graphics.fillGradient(x, y, x + width, y + height, 0xE50B141B, 0xE90A1117);
        graphics.fill(x, y + height - 1, x + width, y + height, 0x8837464E);
    }

    /** Thin Tarkov section bar with clipped right edge. */
    public static void headerStrip(GuiGraphics graphics, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        graphics.fill(x, y, x + width, y + height, 0xFF090F14);
        graphics.fillGradient(x + 1, y + 1, x + width - 1, y + height - 1,
                0xFF1C2A32, 0xFF111A20);
        graphics.fill(x, y, x + width, y + 1, 0xAA64747B);
        graphics.fill(x, y + height - 1, x + width, y + height, 0xCC020507);
    }

    /** A slanted navigation tab drawn row by row to keep pixel edges crisp. */
    public static void slantedTab(GuiGraphics graphics, int x, int y, int width, int height,
                                  boolean active, boolean hovered) {
        if (width <= 0 || height <= 0) return;
        int top = active ? TAB_ACTIVE : hovered ? 0xFF31434E : NAV_DARK;
        int bottom = active ? 0xFF8E9BA0 : hovered ? 0xFF263741 : 0xFF14212A;
        for (int row = 0; row < height; row++) {
            int inset = (height - 1 - row) / 3;
            int left = x + inset;
            int right = x + width - (row / 6);
            int color = row < height / 2 ? top : bottom;
            graphics.fill(left, y + row, right, y + row + 1, color);
        }
        if (active) {
            graphics.fill(x + 4, y, x + width - 4, y + 1, TAB_ACTIVE_EDGE);
            graphics.fill(x + 2, y + height - 1, x + width - 2, y + height, 0xFF1B262D);
        } else {
            graphics.fill(x + 3, y + height - 1, x + width - 2, y + height, 0xFF283841);
        }
    }

    /** Tiny 3x5 bitmap text for HP, durability and quantities where normal font is too wide. */
    public static int tinyWidth(String text) {
        if (text == null || text.isEmpty()) return 0;
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                width += 2;
            } else {
                if (i > 0) width += 1;
                width += c == '.' || c == ':' ? 1 : 3;
            }
        }
        return width;
    }

    public static void drawTiny(GuiGraphics graphics, String text, int x, int y, int color) {
        if (text == null) return;
        int cursor = x;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                cursor += 2;
                continue;
            }
            if (i > 0) cursor += 1;
            drawTinyChar(graphics, c, cursor, y, color);
            cursor += c == '.' || c == ':' ? 1 : 3;
        }
    }

    public static void drawTinyRight(GuiGraphics graphics, String text, int right, int y, int color) {
        drawTiny(graphics, text, right - tinyWidth(text), y, color);
    }

    public static void drawTinyCentered(GuiGraphics graphics, String text, int center, int y, int color) {
        drawTiny(graphics, text, center - (tinyWidth(text) + 1) / 2, y, color);
    }

    private static void drawTinyChar(GuiGraphics graphics, char c, int x, int y, int color) {
        int[] rows = switch (c) {
            case '0' -> new int[]{0b111, 0b101, 0b101, 0b101, 0b111};
            case '1' -> new int[]{0b010, 0b110, 0b010, 0b010, 0b111};
            case '2' -> new int[]{0b111, 0b001, 0b111, 0b100, 0b111};
            case '3' -> new int[]{0b111, 0b001, 0b111, 0b001, 0b111};
            case '4' -> new int[]{0b101, 0b101, 0b111, 0b001, 0b001};
            case '5' -> new int[]{0b111, 0b100, 0b111, 0b001, 0b111};
            case '6' -> new int[]{0b111, 0b100, 0b111, 0b101, 0b111};
            case '7' -> new int[]{0b111, 0b001, 0b010, 0b010, 0b010};
            case '8' -> new int[]{0b111, 0b101, 0b111, 0b101, 0b111};
            case '9' -> new int[]{0b111, 0b101, 0b111, 0b001, 0b111};
            case '/' -> new int[]{0b001, 0b001, 0b010, 0b100, 0b100};
            case '%' -> new int[]{0b101, 0b001, 0b010, 0b100, 0b101};
            case '-' -> new int[]{0b000, 0b000, 0b111, 0b000, 0b000};
            case '+' -> new int[]{0b000, 0b010, 0b111, 0b010, 0b000};
            case ':' -> new int[]{0b000, 0b010, 0b000, 0b010, 0b000};
            case '.' -> new int[]{0b000, 0b000, 0b000, 0b000, 0b010};
            default -> new int[]{0b111, 0b001, 0b010, 0b000, 0b010};
        };
        for (int row = 0; row < rows.length; row++) {
            int bits = rows[row];
            if ((bits & 0b100) != 0) graphics.fill(x + 2, y + row, x + 3, y + row + 1, color);
            if ((bits & 0b010) != 0) graphics.fill(x + 1, y + row, x + 2, y + row + 1, color);
            if ((bits & 0b001) != 0) graphics.fill(x, y + row, x + 1, y + row + 1, color);
        }
    }

    public static int mixColor(int a, int b, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >>> 16) & 0xFF;
        int ag = (a >>> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int br = (b >>> 16) & 0xFF;
        int bg = (b >>> 8) & 0xFF;
        int bb = b & 0xFF;
        return ((int) (aa + (ba - aa) * t) << 24)
                | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8)
                | (int) (ab + (bb - ab) * t);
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
