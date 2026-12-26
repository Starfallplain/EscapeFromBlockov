package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.item.api.ItemInspectApi;
import cn.starfallplain.escapefromblockov.ui.PixelUi;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Tactical foreground skin for the vanilla player inventory.
 *
 * <p>The vanilla {@link InventoryScreen} remains the active screen so every slot keeps its
 * original click, shift-click and drag behaviour. This class only draws panel chrome around the
 * vanilla slot layout, leaving the existing medical drag-to-body-part handler untouched.</p>
 */
public final class TacticalInventoryScreen {
    private static final int PANEL_GAP = 8;
    private static final int PANEL_MIN_WIDTH = 116;
    private static final int PANEL_MAX_WIDTH = 190;
    private static final int PANEL_IDEAL_HEIGHT = 194;
    private static final int PADDING = 8;
    private static final int LINE_HEIGHT = 10;

    private TacticalInventoryScreen() {}

    public static void render(GuiGraphics graphics, InventoryScreen screen, int mouseX, int mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.player.isSpectator()) return;

        renderSlotGroups(graphics, minecraft, screen, mouseX, mouseY);
        renderDetailPanel(graphics, minecraft, screen, mouseX, mouseY);
    }

    /**
     * Frames the three fixed regions of the vanilla inventory without covering any slot item.
     * The coordinates are relative to the 176x166 vanilla inventory plate.
     */
    private static void renderSlotGroups(GuiGraphics graphics, Minecraft minecraft,
                                         InventoryScreen screen, int mouseX, int mouseY) {
        Font font = minecraft.font;
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        int equipmentCount = nonEmptySlots(minecraft.player, 36, 40);
        int backpackCount = nonEmptySlots(minecraft.player, 9, 36);
        int hotbarCount = nonEmptySlots(minecraft.player, 0, 9);

        drawRegion(graphics, left + 4, top + 3, 30, 85,
                isInside(mouseX, mouseY, left + 4, top + 3, 30, 85));
        drawRegion(graphics, left + 75, top + 60, 24, 22,
                isInside(mouseX, mouseY, left + 75, top + 60, 24, 22));
        drawRegion(graphics, left + 5, top + 81, 165, 58,
                isInside(mouseX, mouseY, left + 5, top + 81, 165, 58));
        drawRegion(graphics, left + 5, top + 139, 165, 24,
                isInside(mouseX, mouseY, left + 5, top + 139, 165, 24));

        drawRegionTag(graphics, font, left + 4, top - 11, 46, 11,
                Component.translatable("tactical.escapefromblockov.loadout"));
        drawRegionTag(graphics, font, left + 55, top - 11, 82, 11,
                Component.translatable("tactical.escapefromblockov.backpack", backpackCount));
        drawRegionTag(graphics, font, left + 142, top - 11, 28, 11,
                Component.translatable("tactical.escapefromblockov.quickbar", hotbarCount));

        if (equipmentCount > 0) {
            graphics.fill(left + 2, top + 3, left + 4, top + 4 + equipmentCount * 20,
                    PixelUi.ACCENT_DARK);
        }
    }

    private static void renderDetailPanel(GuiGraphics graphics, Minecraft minecraft,
                                          InventoryScreen screen, int mouseX, int mouseY) {
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        int availableWidth = screen.width - (left + screen.getXSize() + PANEL_GAP) - PANEL_GAP;
        if (availableWidth < PANEL_MIN_WIDTH) return;

        int width = Math.min(PANEL_MAX_WIDTH, availableWidth);
        int x = left + screen.getXSize() + PANEL_GAP;
        if (width > PANEL_MIN_WIDTH) {
            x += Math.min((width - PANEL_MIN_WIDTH) / 2, 12);
        }
        int availableHeight = screen.height - top - PANEL_GAP;
        int height = Math.min(Math.max(screen.getYSize(), PANEL_IDEAL_HEIGHT), availableHeight);
        if (height < 108) return;

        PixelUi.panel(graphics, x, top, width, height);
        PixelUi.section(graphics, x + 5, top + 5, width - 10, 17);
        graphics.fill(x + 8, top + 8, x + 10, top + 19, PixelUi.ACCENT);
        Font font = minecraft.font;
        graphics.drawString(font, Component.translatable("tactical.escapefromblockov.details"),
                x + 14, top + 9, PixelUi.TEXT, true);
        if (width >= 158) {
            String tag = "INTEL // 01";
            graphics.drawString(font, tag, x + width - 7 - font.width(tag), top + 9,
                    PixelUi.TEXT_DIM, false);
        }

        ItemStack inspected = inspectedStack(screen);
        int contentTop = top + 27;
        if (inspected.isEmpty()) {
            renderEmptyState(graphics, font, minecraft, x, contentTop, width, top + height);
            return;
        }

        ItemInspectApi.Details details = ItemInspectApi.inspect(inspected, minecraft.player);
        int slotSize = 34;
        PixelUi.slot(graphics, x + PADDING, contentTop + 2, slotSize, true, true);
        graphics.renderItem(inspected, x + PADDING + 9, contentTop + 10);
        graphics.renderItemDecorations(font, inspected, x + PADDING + 9, contentTop + 10);

        int textX = x + PADDING + slotSize + 7;
        int textWidth = Math.max(24, width - PADDING - slotSize - 7 - PADDING);
        int cursorY = contentTop + 3;
        cursorY = drawWrapped(graphics, font, details.title(), textX, cursorY,
                textWidth, PixelUi.TEXT, true, top + height - 45);

        if (inspected.getCount() > 1) {
            graphics.drawString(font,
                    Component.translatable("tactical.escapefromblockov.stack", inspected.getCount()),
                    textX, contentTop + 26, PixelUi.WARNING, false);
        }

        int dividerY = contentTop + 41;
        graphics.fill(x + PADDING, dividerY, x + width - PADDING, dividerY + 1,
                PixelUi.BORDER_DARK);
        cursorY = dividerY + 6;
        int detailsBottom = top + height - 45;
        if (details.lines().isEmpty()) {
            graphics.drawString(font,
                    Component.translatable("tactical.escapefromblockov.empty")
                            .withStyle(ChatFormatting.GRAY),
                    x + PADDING, cursorY, PixelUi.TEXT_DIM, false);
        } else {
            for (Component line : details.lines()) {
                cursorY = drawWrapped(graphics, font, line, x + PADDING, cursorY,
                        width - PADDING * 2, componentColor(line), false, detailsBottom);
                if (cursorY >= detailsBottom) break;
            }
        }

        renderInventoryCounts(graphics, font, minecraft, x, top + height - 34, width);
    }

    private static void renderEmptyState(GuiGraphics graphics, Font font, Minecraft minecraft,
                                         int x, int contentTop, int width, int panelBottom) {
        int iconSize = 34;
        int iconX = x + (width - iconSize) / 2;
        PixelUi.slot(graphics, iconX, contentTop + 8, iconSize, false, false);
        drawBackpackGlyph(graphics, iconX + 6, contentTop + 13);

        graphics.drawCenteredString(font,
                Component.translatable("tactical.escapefromblockov.hint"),
                x + width / 2, contentTop + 50, PixelUi.TEXT_DIM);
        int dividerY = Math.max(contentTop + 65, panelBottom - 43);
        graphics.fill(x + PADDING, dividerY, x + width - PADDING, dividerY + 1,
                PixelUi.BORDER_DARK);
        renderInventoryCounts(graphics, font, minecraft, x, panelBottom - 34, width);
    }

    /** Pure-pixel backpack mark, avoiding any dependency on a texture pack. */
    private static void drawBackpackGlyph(GuiGraphics graphics, int x, int y) {
        int dark = 0xFF0B0F12;
        int body = 0xFF69767A;
        int light = 0xFF8D9B9C;
        int strap = 0xFF3D4A4F;
        graphics.fill(x + 5, y, x + 15, y + 3, strap);
        graphics.fill(x + 6, y + 1, x + 14, y + 3, dark);
        graphics.fill(x + 3, y + 4, x + 17, y + 20, dark);
        graphics.fill(x + 4, y + 5, x + 16, y + 19, body);
        graphics.fill(x + 4, y + 5, x + 16, y + 7, light);
        graphics.fill(x + 6, y + 9, x + 14, y + 14, dark);
        graphics.fill(x + 7, y + 10, x + 13, y + 13, strap);
        graphics.fill(x + 9, y + 11, x + 11, y + 12, PixelUi.ACCENT);
        graphics.fill(x + 3, y + 12, x + 5, y + 17, strap);
        graphics.fill(x + 15, y + 12, x + 17, y + 17, strap);
    }

    private static void renderInventoryCounts(GuiGraphics graphics, Font font, Minecraft minecraft,
                                              int x, int y, int width) {
        graphics.fill(x + PADDING, y - 5, x + width - PADDING, y - 4, PixelUi.BORDER_DARK);
        LocalPlayer player = minecraft.player;
        if (player == null) return;
        int equipment = nonEmptySlots(player, 36, 40);
        int backpack = nonEmptySlots(player, 9, 36);
        int hotbar = nonEmptySlots(player, 0, 9);
        int columnWidth = (width - PADDING * 2) / 3;
        graphics.drawString(font,
                Component.translatable("tactical.escapefromblockov.equipment_count", equipment),
                x + PADDING, y, PixelUi.TEXT_DIM, false);
        graphics.drawString(font,
                Component.translatable("tactical.escapefromblockov.backpack_count", backpack),
                x + PADDING + columnWidth, y, PixelUi.TEXT_DIM, false);
        graphics.drawString(font,
                Component.translatable("tactical.escapefromblockov.hotbar_count", hotbar),
                x + PADDING + columnWidth * 2, y, PixelUi.TEXT_DIM, false);
    }

    private static ItemStack inspectedStack(InventoryScreen screen) {
        Slot hovered = screen.getSlotUnderMouse();
        if (hovered != null && hovered.hasItem()) return hovered.getItem();
        ItemStack carried = screen.getMenu().getCarried();
        return carried.isEmpty() ? ItemStack.EMPTY : carried;
    }

    private static int nonEmptySlots(LocalPlayer player, int fromInclusive, int toExclusive) {
        int count = 0;
        var inventory = player.getInventory();
        for (int slot = fromInclusive; slot < toExclusive; slot++) {
            if (!inventory.getItem(slot).isEmpty()) count++;
        }
        return count;
    }

    private static void drawRegion(GuiGraphics graphics, int x, int y, int width, int height,
                                   boolean hovered) {
        int line = hovered ? PixelUi.ACCENT : PixelUi.BORDER;
        int corner = hovered ? PixelUi.TEXT : PixelUi.HIGHLIGHT;
        // Sparse corner brackets read clearly without tinting or hiding vanilla slots.
        graphics.fill(x, y, x + 5, y + 1, corner);
        graphics.fill(x, y, x + 1, y + 5, corner);
        graphics.fill(x + width - 5, y, x + width, y + 1, corner);
        graphics.fill(x + width - 1, y, x + width, y + 5, corner);
        graphics.fill(x, y + height - 1, x + 5, y + height, corner);
        graphics.fill(x, y + height - 5, x + 1, y + height, corner);
        graphics.fill(x + width - 5, y + height - 1, x + width, y + height, corner);
        graphics.fill(x + width - 1, y + height - 5, x + width, y + height, corner);
        graphics.fill(x, y + height / 2, x + 1, y + height / 2 + 4, line);
        graphics.fill(x + width - 1, y + height / 2, x + width, y + height / 2 + 4, line);
        graphics.fill(x + width / 2, y, x + width / 2 + 4, y + 1, line);
        graphics.fill(x + width / 2, y + height - 1, x + width / 2 + 4, y + height, line);
    }

    private static void drawRegionTag(GuiGraphics graphics, Font font, int x, int y,
                                      int width, int height, Component text) {
        PixelUi.section(graphics, x, y, width, height);
        graphics.drawString(font, text, x + 4, y + 2, PixelUi.TEXT, false);
    }

    private static int drawWrapped(GuiGraphics graphics, Font font, Component text,
                                   int x, int y, int width, int color, boolean shadow,
                                   int bottomLimit) {
        for (var line : font.split(text, width)) {
            if (y + font.lineHeight > bottomLimit) break;
            graphics.drawString(font, line, x, y, color, shadow);
            y += LINE_HEIGHT;
        }
        return y;
    }

    private static int componentColor(Component component) {
        var color = component.getStyle().getColor();
        return color == null ? PixelUi.TEXT : 0xFF000000 | color.getValue();
    }

    private static boolean isInside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
