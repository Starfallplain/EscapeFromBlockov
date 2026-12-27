package cn.starfallplain.escapefromblockov.item.inventory;

import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * Persistent authoritative storage for custom tactical equipment and container slots.
 *
 * <p>Only the server mutates this object. Client menus receive normal container slot updates.</p>
 */
public final class TacticalInventoryData implements INBTSerializable<CompoundTag> {
    public static final int MAX_CONTAINER_SLOTS = TacticalContainerLayout.Grid.MAX_SLOTS;

    private final ItemStack[] gear = new ItemStack[TacticalGearSlot.values().length];
    private final ItemStack[][] containers = new ItemStack[TacticalContainerLayout.Kind.values().length][];

    public TacticalInventoryData() {
        for (int i = 0; i < gear.length; i++) gear[i] = ItemStack.EMPTY;
        for (TacticalContainerLayout.Kind kind : TacticalContainerLayout.Kind.values()) {
            ItemStack[] slots = new ItemStack[MAX_CONTAINER_SLOTS];
            for (int i = 0; i < slots.length; i++) slots[i] = ItemStack.EMPTY;
            containers[kind.ordinal()] = slots;
        }
    }

    public ItemStack getGear(TacticalGearSlot slot) {
        return gear[slot.ordinal()];
    }

    public void setGear(TacticalGearSlot slot, ItemStack stack) {
        gear[slot.ordinal()] = stack == null ? ItemStack.EMPTY : stack;
    }

    public ItemStack getContainer(TacticalContainerLayout.Kind kind, int index) {
        if (index < 0 || index >= MAX_CONTAINER_SLOTS) return ItemStack.EMPTY;
        return containers[kind.ordinal()][index];
    }

    public void setContainer(TacticalContainerLayout.Kind kind, int index, ItemStack stack) {
        if (index < 0 || index >= MAX_CONTAINER_SLOTS) return;
        containers[kind.ordinal()][index] = stack == null ? ItemStack.EMPTY : stack;
    }

    public void clearContainers() {
        for (ItemStack[] slots : containers) {
            for (int i = 0; i < slots.length; i++) slots[i] = ItemStack.EMPTY;
        }
    }

    public void clearGear() {
        for (int i = 0; i < gear.length; i++) gear[i] = ItemStack.EMPTY;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider registries) {
        CompoundTag root = new CompoundTag();
        ListTag gearList = new ListTag();
        for (TacticalGearSlot slot : TacticalGearSlot.values()) {
            ItemStack stack = getGear(slot);
            if (stack.isEmpty()) continue;
            CompoundTag entry = new CompoundTag();
            entry.putString("slot", slot.id());
            entry.put("stack", stack.save(registries));
            gearList.add(entry);
        }
        root.put("gear", gearList);

        CompoundTag containerRoot = new CompoundTag();
        for (TacticalContainerLayout.Kind kind : TacticalContainerLayout.Kind.values()) {
            ListTag entries = new ListTag();
            for (int i = 0; i < MAX_CONTAINER_SLOTS; i++) {
                ItemStack stack = getContainer(kind, i);
                if (stack.isEmpty()) continue;
                CompoundTag entry = new CompoundTag();
                entry.putInt("index", i);
                entry.put("stack", stack.save(registries));
                entries.add(entry);
            }
            if (!entries.isEmpty()) containerRoot.put(kind.id(), entries);
        }
        root.put("containers", containerRoot);
        return root;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider registries, CompoundTag root) {
        for (int i = 0; i < gear.length; i++) gear[i] = ItemStack.EMPTY;
        for (ItemStack[] slots : containers) {
            for (int i = 0; i < slots.length; i++) slots[i] = ItemStack.EMPTY;
        }

        ListTag gearList = root.getList("gear", Tag.TAG_COMPOUND);
        for (int i = 0; i < gearList.size(); i++) {
            CompoundTag entry = gearList.getCompound(i);
            TacticalGearSlot slot = gearSlot(entry.getString("slot"));
            if (slot != null) setGear(slot, ItemStack.parseOptional(registries, entry.getCompound("stack")));
        }

        CompoundTag containerRoot = root.getCompound("containers");
        for (TacticalContainerLayout.Kind kind : TacticalContainerLayout.Kind.values()) {
            ListTag entries = containerRoot.getList(kind.id(), Tag.TAG_COMPOUND);
            for (int i = 0; i < entries.size(); i++) {
                CompoundTag entry = entries.getCompound(i);
                int index = entry.getInt("index");
                if (index >= 0 && index < MAX_CONTAINER_SLOTS) {
                    setContainer(kind, index, ItemStack.parseOptional(registries, entry.getCompound("stack")));
                }
            }
        }
    }

    private static TacticalGearSlot gearSlot(String id) {
        for (TacticalGearSlot slot : TacticalGearSlot.values()) {
            if (slot.id().equals(id)) return slot;
        }
        return null;
    }
}
