package cn.starfallplain.escapefromblockov.loot;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Minimal container screen that visibly locks unrevealed loot cells. */
public final class LootTransferScreen extends AbstractContainerScreen<LootTransferMenu> {
    public LootTransferScreen(LootTransferMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 180;
        imageHeight = 178;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFA111C24);
        graphics.fill(x, y, x + imageWidth, y + 17, 0xFF263842);
        graphics.fill(x, y, x + 3, y + 17, 0xFF82DAC3);
        for (Slot slot : menu.slots) {
            int sx = x + slot.x, sy = y + slot.y;
            graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17,
                    slot.index < LootTransferMenu.LOOT_SLOT_COUNT ? 0xFF30434C : 0xFF293641);
            if (slot.index < LootTransferMenu.LOOT_SLOT_COUNT && !menu.isRevealed(slot.index)) {
                graphics.fill(sx, sy, sx + 16, sy + 16, 0xCC101820);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, "搜刮容器", 7, 5, 0xFFE2E8EA, false);
        graphics.drawString(font, "已揭示 " + menu.revealedCount() + " / 27",
                112, 5, 0xFF9DD9CA, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderSlot(GuiGraphics graphics, Slot slot) {
        if (slot.index < LootTransferMenu.LOOT_SLOT_COUNT && !menu.isRevealed(slot.index)) return;
        super.renderSlot(graphics, slot);
    }
}
