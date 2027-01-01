package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Per-raid provenance markers stored in item custom data and cleared at settlement. */
public final class RaidItemTags {
    private static final String ROOT = EscapeFromBlockov.MODID + ":raid_origin";
    private static final String RAID = "raid";
    private static final String OWNER = "owner";
    private static final String SOURCE = "source";

    private RaidItemTags() {}

    public static void markOwned(ItemStack stack, UUID raidId, UUID owner) {
        if (stack == null || stack.isEmpty() || raidId == null || owner == null) return;
        CompoundTag origin = new CompoundTag();
        origin.putString(RAID, raidId.toString());
        origin.putString(OWNER, owner.toString());
        origin.putString(SOURCE, "entry");
        writeOrigin(stack, origin);
    }

    public static void markLoot(ItemStack stack, UUID raidId, String source) {
        if (stack == null || stack.isEmpty() || raidId == null) return;
        CompoundTag origin = new CompoundTag();
        origin.putString(RAID, raidId.toString());
        origin.putString(SOURCE, source == null || source.isBlank() ? "loot" : source);
        writeOrigin(stack, origin);
    }

    /** Turns a carried/dropped stack into loot for another participant while keeping its raid id. */
    public static ItemStack asRaidLoot(ItemStack stack, UUID raidId, String source) {
        ItemStack copy = stack.copy();
        markLoot(copy, raidId, source);
        return copy;
    }

    public static boolean isLootFrom(ItemStack stack, UUID raidId) {
        CompoundTag origin = origin(stack);
        return origin != null && raidId != null
                && raidId.toString().equals(origin.getString(RAID))
                && !origin.contains(OWNER, net.minecraft.nbt.Tag.TAG_STRING)
                && origin.contains(SOURCE, net.minecraft.nbt.Tag.TAG_STRING);
    }

    public static boolean isOwnedBy(ItemStack stack, UUID raidId, UUID owner) {
        CompoundTag origin = origin(stack);
        return origin != null && raidId != null && owner != null
                && raidId.toString().equals(origin.getString(RAID))
                && owner.toString().equals(origin.getString(OWNER));
    }

    public static UUID raidId(ItemStack stack) {
        CompoundTag origin = origin(stack);
        if (origin == null || !origin.contains(RAID, net.minecraft.nbt.Tag.TAG_STRING)) return null;
        try {
            return UUID.fromString(origin.getString(RAID));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static void clear(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || data.isEmpty()) return;
        CompoundTag root = data.copyTag();
        if (!root.contains(ROOT)) return;
        root.remove(ROOT);
        if (root.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
    }

    private static CompoundTag origin(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || data.isEmpty()) return null;
        CompoundTag root = data.copyTag();
        return root.contains(ROOT, net.minecraft.nbt.Tag.TAG_COMPOUND)
                ? root.getCompound(ROOT) : null;
    }

    private static void writeOrigin(ItemStack stack, CompoundTag origin) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag root = data.copyTag();
        root.put(ROOT, origin);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
    }
}
