package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.economy.EconomyApi;
import cn.starfallplain.escapefromblockov.client.shortcut.QuickActionKeybinds;
import cn.starfallplain.escapefromblockov.client.menu.LocalCampaign;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionRequest;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionType;
import net.neoforged.neoforge.network.PacketDistributor;
import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout.Kind;
import cn.starfallplain.escapefromblockov.ui.SlotPositionAccessor;
import cn.starfallplain.escapefromblockov.warehouse.StashMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** The carried inventory stays visible when switching rig, bag or pocket pages. */
public final class StashScreen extends AbstractContainerScreen<StashMenu> {
    private static final int STASH_PAGE = 48;
    private static final int BAG_PAGE = 27;
    private int stashPage, bagPage;
    private Kind kind = Kind.POCKETS;
    private Button stashPrev, stashNext, bagPrev, bagNext, launch, formalLaunch;
    private Button savePreset, applyPreset, deletePreset;

    public StashScreen(StashMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 318;
        imageHeight = 238;
    }

    @Override
    protected void init() {
        super.init();
        stashPrev = button("<", 6, 160, 28, () -> stashPage--);
        stashNext = button(">", 120, 160, 28, () -> stashPage++);
        bagPrev = button("<", 153, 25, 16, () -> bagPage--);
        bagNext = button(">", 298, 25, 16, () -> bagPage++);
        tab("口袋", 171, Kind.POCKETS);
        tab("胸挂", 203, Kind.CHEST_RIG);
        tab("背包", 235, Kind.BACKPACK);
        tab("特殊", 267, Kind.SPECIAL);
        if (minecraft.hasSingleplayerServer() || minecraft.player.hasPermissions(2)) {
            launch = button("货场演示", 6, 192, 68, () -> {
                if (!menu.getCarried().isEmpty()) return;
                onClose();
                minecraft.player.connection.sendCommand("efbraid start");
            });
            formalLaunch = button("正式行动", 78, 192, 70, () -> {
                if (!menu.getCarried().isEmpty()) return;
                onClose();
                minecraft.player.connection.sendCommand("efbraid startformal");
            });
        }
        savePreset = button("保存配装", 6, 214, 98, () -> sendLoadout("save"));
        applyPreset = button("应用配装", 108, 214, 98, () -> sendLoadout("apply"));
        deletePreset = button("删除配装", 210, 214, 102, () -> sendLoadout("delete"));
        arrange();
    }

    private void sendLoadout(String action) {
        if (!menu.getCarried().isEmpty()) return;
        minecraft.player.connection.sendCommand("efbloadout " + action + " 默认");
    }

    private void tab(String name, int x, Kind selected) {
        button(name, x, 25, 30, () -> {
            kind = selected;
            bagPage = 0;
        });
    }

    private Button button(String text, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(text), ignored -> {
            action.run();
            arrange();
        }).bounds(leftPos + x, topPos + y, w, 17).build());
    }

    private int stashSize() {
        return menu.slots.size() - StashMenu.START;
    }

    private void arrange() {
        int capacity = menu.getContainerCapacity(kind);
        bagPage = Math.clamp(bagPage, 0, Math.max(0, (capacity - 1) / BAG_PAGE));
        stashPrev.active = stashPage > 0;
        stashNext.active = (stashPage + 1) * STASH_PAGE < stashSize();
        bagPrev.active = bagPage > 0;
        bagNext.active = (bagPage + 1) * BAG_PAGE < capacity;
        if (launch != null) launch.active = menu.getCarried().isEmpty();
        if (formalLaunch != null) formalLaunch.active = menu.getCarried().isEmpty();
        savePreset.active = menu.getCarried().isEmpty();
        applyPreset.active = menu.getCarried().isEmpty();
        deletePreset.active = menu.getCarried().isEmpty();
        for (Slot slot : menu.slots) {
            if (slot.x != -10000) position(slot, -10000, -10000);
        }
        grid(StashMenu.START + stashPage * STASH_PAGE, Math.min(STASH_PAGE, stashSize() - stashPage * STASH_PAGE), 8, 6, 46);
        grid(StashMenu.firstSlot(kind) + bagPage * BAG_PAGE, Math.min(BAG_PAGE, capacity - bagPage * BAG_PAGE), 9, 154, 46);
        grid(StashMenu.MAIN_INVENTORY_START, 27, 9, 154, 129);
        grid(StashMenu.HOTBAR_START, 9, 9, 154, 193);
    }

    private void grid(int start, int count, int columns, int x, int y) {
        for (int i = 0; i < count; i++) position(menu.getSlot(start + i), x + 18 * (i % columns), y + 18 * (i / columns));
    }

    private static void position(Slot slot, int x, int y) {
        SlotPositionAccessor access = (SlotPositionAccessor) slot;
        access.efb$setX(x);
        access.efb$setY(y);
    }

    @Override
    protected void renderSlot(GuiGraphics g, Slot slot) {
        if (slot.x >= 0) super.renderSlot(g, slot);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFA111C24);
        g.fill(x, y, x + imageWidth, y + 21, 0xFF263842);
        g.fill(x, y, x + 3, y + 21, 0xFF82DAC3);
        for (Slot slot : menu.slots) {
            if (slot.x < 0) continue;
            int sx = x + slot.x, sy = y + slot.y;
            g.fill(sx - 1, sy - 1, sx + 16, sy + 16, slot.index >= StashMenu.START ? 0xFF30434C : 0xFF293641);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        int light = 0xFFE2E8EA;
        g.drawString(font, "整备仓库", 7, 6, light, false);
        g.drawCenteredString(font, title, 77, 180, 0xFF9DD9CA);
        g.drawString(font, "₽ " + EconomyApi.getBalance(minecraft.player), 68, 6, 0xFF92E1C4, false);
        g.drawString(font, LocalCampaign.label(minecraft), 155, 6, 0xFFBCD1D7, false);
        int used = 0;
        for (int i = StashMenu.START; i < menu.slots.size(); i++) if (menu.getSlot(i).hasItem()) used++;
        g.drawString(font, "仓库    " + used + " / " + stashSize(), 7, 29, light, false);
        g.drawCenteredString(font, (stashPage + 1) + " / " + Math.max(1, Math.ceilDiv(stashSize(), STASH_PAGE)), 77, 165, light);
        String label = switch (kind) {
            case POCKETS -> "口袋";
            case BACKPACK -> "背包";
            case SPECIAL -> "特殊";
            case CHEST_RIG -> "胸挂";
        };
        int capacity = menu.getContainerCapacity(kind);
        if (capacity == 0) g.drawCenteredString(font, "按 B 打开战术装备页", 233, 65, 0xFFACC0CB);
        g.drawString(font, label + "  " + capacity + " 格" + (capacity > BAG_PAGE ? "   第 " + (bagPage + 1) + " 页" : ""),
                154, 102, 0xFF92E1C4, false);
        g.drawString(font, "随身物品    Shift + 单击存取", 154, 116, light, false);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (QuickActionKeybinds.OPEN_STASH.matches(key, scan)) {
            onClose();
            return true;
        }
        if (QuickActionKeybinds.OPEN_TACTICAL.matches(key, scan) && menu.getCarried().isEmpty()) {
            onClose();
            PacketDistributor.sendToServer(new QuickActionRequest(QuickActionType.OPEN_TACTICAL.id()));
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        arrange();
        super.render(g, mx, my, partialTick);
        renderTooltip(g, mx, my);
    }
}
