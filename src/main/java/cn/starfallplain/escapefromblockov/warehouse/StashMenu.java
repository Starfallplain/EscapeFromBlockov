package cn.starfallplain.escapefromblockov.warehouse;

import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryMenu;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryMenus;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionSecurity;
import cn.starfallplain.escapefromblockov.raid.RaidReport;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Shares the exact tactical slot rules and appends a live view of the owner's stored stacks. */
public final class StashMenu extends TacticalInventoryMenu {
    public static final int START = TacticalInventoryMenu.SLOT_COUNT;

    public StashMenu(int id, Inventory inventory, int size) {
        super(TacticalInventoryMenus.STASH.get(), id, inventory);
        Container stash = inventory.player.level().isClientSide
                ? new SimpleContainer(size) : StashApi.get(inventory.player);
        for (int i = 0; i < stash.getContainerSize(); i++) addSlot(new Slot(stash, i, 0, 0));
    }

    public static boolean open(ServerPlayer player) {
        if (!QuickActionSecurity.canOpenStash(player)) return false;
        if (player.containerMenu instanceof StashMenu) return true;
        int size = StashApi.getSlots(player);
        return player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new StashMenu(id, inventory, size),
                Component.literal(RaidReport.latest(player))), buf -> buf.writeVarInt(size)).isPresent();
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && (!(player instanceof ServerPlayer serverPlayer)
                || (QuickActionSecurity.canOpenStash(serverPlayer) && StashApi.getSlots(player) == slots.size() - START));
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (!isBaseSlot(slot) && stillValid(player)) super.clicked(slot, button, type, player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !isBaseSlot(slot.index) && slot.isActive();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < EQUIPMENT_COUNT || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack source = slot.getItem();
        ItemStack before = source.copy();
        boolean moved = index < START
                ? moveItemStackTo(source, START, slots.size(), false)
                : moveItemStackTo(source, MAIN_INVENTORY_START, HOTBAR_END, false);
        if (!moved) return ItemStack.EMPTY;
        if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, source);
        return before;
    }

    /** Move only what fits, preserving each source's components even for a partial withdrawal. */
    static int withdraw(ServerPlayer player, Item item, int count) {
        PlayerStash stash = StashApi.get(player);
        Inventory inventory = player.getInventory();
        int taken = 0;
        for (int i = 0; i < stash.getSlots() && taken < count; i++) {
            ItemStack source = stash.getSlot(i);
            if (!source.is(item)) continue;
            while (!source.isEmpty() && taken < count) {
                int slot = inventory.getSlotWithRemainingSpace(source);
                if (slot == -1) slot = inventory.getFreeSlot();
                if (slot == -1) break;
                ItemStack target = inventory.getItem(slot);
                int move = Math.min(count - taken, Math.min(source.getCount(), source.getMaxStackSize() - target.getCount()));
                if (move <= 0) break;
                if (target.isEmpty()) inventory.setItem(slot, source.split(move));
                else {
                    target.grow(move);
                    source.shrink(move);
                }
                taken += move;
            }
        }
        inventory.setChanged();
        return taken;
    }
}
