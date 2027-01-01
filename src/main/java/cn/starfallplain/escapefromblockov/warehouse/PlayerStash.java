package cn.starfallplain.escapefromblockov.warehouse;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * Per-player persistent stash (仓库). Backed by a fixed-capacity slot list, persisted with the
 * player, and kept server-authoritative. The capacity list is padded with empty stacks so slot
 * indexes stay stable for a future grid UI.
 */
public final class PlayerStash implements INBTSerializable<CompoundTag>, Container {
    public static final int DEFAULT_CAPACITY = 48;

    private final List<ItemStack> items = new ArrayList<>();
    private int capacity = DEFAULT_CAPACITY;

    public PlayerStash() {
        padToCapacity();
    }

    public int getCapacity() {
        return this.capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = Math.max(0, capacity);
        padToCapacity();
    }

    public int getSlots() {
        return this.items.size();
    }

    public ItemStack getSlot(int index) {
        return index >= 0 && index < this.items.size() ? this.items.get(index) : ItemStack.EMPTY;
    }

    @Override public int getContainerSize() { return getSlots(); }
    @Override public ItemStack getItem(int index) { return getSlot(index); }
    @Override public void setItem(int index, ItemStack stack) { items.set(index, stack); }
    @Override public void clearContent() { clear(); }
    @Override public void setChanged() {} // Saved as part of the player's attachment.
    @Override public boolean stillValid(Player player) { return StashApi.get(player) == this; }

    @Override
    public ItemStack removeItem(int index, int count) {
        return ContainerHelper.removeItem(items, index, count);
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        return ContainerHelper.takeItem(items, index);
    }

    public void setSlot(int index, ItemStack stack) {
        if (index < 0 || index >= this.items.size()) {
            return;
        }
        this.items.set(index, stack == null ? ItemStack.EMPTY : stack.copy());
    }

    /**
     * Adds a stack, first merging into compatible existing stacks and then filling empty slots.
     *
     * @return the portion that did not fit, or {@link ItemStack#EMPTY} when fully deposited.
     */
    public ItemStack addItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remaining = stack.copy();
        for (int i = 0; i < this.items.size() && !remaining.isEmpty(); i++) {
            ItemStack slot = this.items.get(i);
            if (slot.isEmpty() || !ItemStack.isSameItemSameComponents(slot, remaining)) {
                continue;
            }
            int space = slot.getMaxStackSize() - slot.getCount();
            if (space <= 0) {
                continue;
            }
            int move = Math.min(space, remaining.getCount());
            slot.grow(move);
            remaining.shrink(move);
        }
        for (int i = 0; i < this.items.size() && !remaining.isEmpty(); i++) {
            if (!this.items.get(i).isEmpty()) {
                continue;
            }
            int move = Math.min(remaining.getMaxStackSize(), remaining.getCount());
            ItemStack placed = remaining.copy();
            placed.setCount(move);
            this.items.set(i, placed);
            remaining.shrink(move);
        }
        return remaining.isEmpty() ? ItemStack.EMPTY : remaining;
    }

    /** Removes up to {@code count} of the requested item and returns the removed stack. */
    public ItemStack removeItem(Item item, int count) {
        if (item == null || count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = ItemStack.EMPTY;
        int remaining = count;
        for (int i = 0; i < this.items.size() && remaining > 0; i++) {
            ItemStack slot = this.items.get(i);
            if (slot.isEmpty() || !slot.is(item)) {
                continue;
            }
            int take = Math.min(remaining, slot.getCount());
            ItemStack piece = slot.split(take);
            if (removed.isEmpty()) {
                removed = piece;
            } else {
                removed.grow(piece.getCount());
            }
            remaining -= take;
            if (slot.isEmpty()) {
                this.items.set(i, ItemStack.EMPTY);
            }
        }
        return removed;
    }

    /** Removes up to {@code count} stacks matching both item and data components. */
    public int removeMatching(ItemStack template, int count) {
        if (template == null || template.isEmpty() || count <= 0) {
            return 0;
        }
        int remaining = count;
        int removed = 0;
        for (int i = 0; i < this.items.size() && remaining > 0; i++) {
            ItemStack slot = this.items.get(i);
            if (slot.isEmpty() || !ItemStack.isSameItemSameComponents(slot, template)) {
                continue;
            }
            int take = Math.min(remaining, slot.getCount());
            slot.shrink(take);
            remaining -= take;
            removed += take;
            if (slot.isEmpty()) {
                this.items.set(i, ItemStack.EMPTY);
            }
        }
        return removed;
    }

    public int countMatching(ItemStack template) {
        if (template == null || template.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (ItemStack slot : this.items) {
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, template)) {
                total += slot.getCount();
            }
        }
        return total;
    }

    public int countItem(Item item) {
        if (item == null) {
            return 0;
        }
        int total = 0;
        for (ItemStack slot : this.items) {
            if (!slot.isEmpty() && slot.is(item)) {
                total += slot.getCount();
            }
        }
        return total;
    }

    public boolean isEmpty() {
        for (ItemStack slot : this.items) {
            if (!slot.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public void clear() {
        for (int i = 0; i < this.items.size(); i++) {
            this.items.set(i, ItemStack.EMPTY);
        }
    }

    public void sanitize() {
        if (this.capacity < 0) {
            this.capacity = DEFAULT_CAPACITY;
        }
        padToCapacity();
        for (int i = 0; i < this.items.size(); i++) {
            if (this.items.get(i) == null) {
                this.items.set(i, ItemStack.EMPTY);
            }
        }
    }

    private void padToCapacity() {
        while (this.items.size() < this.capacity) {
            this.items.add(ItemStack.EMPTY);
        }
        while (this.items.size() > this.capacity) {
            this.items.remove(this.items.size() - 1);
        }
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("capacity", this.capacity);
        ListTag list = new ListTag();
        for (ItemStack slot : this.items) {
            list.add(slot.saveOptional(provider));
        }
        tag.put("items", list);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        this.capacity = tag.getInt("capacity");
        this.items.clear();
        ListTag list = tag.getList("items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            this.items.add(ItemStack.parseOptional(provider, list.getCompound(i)));
        }
        sanitize();
    }
}
