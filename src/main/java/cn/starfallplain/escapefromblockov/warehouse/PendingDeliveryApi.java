package cn.starfallplain.escapefromblockov.warehouse;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Overflow-safe delivery queue for items that could not fit into the stash after a loadout
 * change or a successful extraction. Stored in persisted player data so death/reconnect cannot
 * lose the pending stacks.
 */
public final class PendingDeliveryApi {
    private static final String KEY = EscapeFromBlockov.MODID + ":pending_delivery";

    private PendingDeliveryApi() {}

    /** Tries the stash first and queues any remainder. Returns the number of items queued. */
    public static int depositOrQueue(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        ItemStack leftover = StashApi.addItem(player, stack);
        if (leftover.isEmpty()) {
            return 0;
        }
        enqueue(player, leftover);
        return leftover.getCount();
    }

    public static void enqueue(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        ListTag list = persisted(player).getList(KEY, Tag.TAG_COMPOUND);
        list.add(stack.copy().save(player.server.registryAccess()));
        persisted(player).put(KEY, list);
    }

    public static int count(ServerPlayer player) {
        int total = 0;
        for (ItemStack stack : snapshot(player)) {
            total += stack.getCount();
        }
        return total;
    }

    public static long value(ServerPlayer player) {
        long total = 0L;
        for (ItemStack stack : snapshot(player)) {
            total += cn.starfallplain.escapefromblockov.raid.RaidItemValues.valueOf(stack);
        }
        return total;
    }

    public static List<ItemStack> snapshot(ServerPlayer player) {
        return load(player);
    }

    /** Moves as many queued items as fit into the stash, preserving the remainder in order. */
    public static int claim(ServerPlayer player) {
        int moved = 0;
        List<ItemStack> remaining = new ArrayList<>();
        for (ItemStack queued : load(player)) {
            ItemStack copy = queued.copy();
            ItemStack leftover = StashApi.addItem(player, copy);
            moved += copy.getCount() - leftover.getCount();
            if (!leftover.isEmpty()) {
                remaining.add(leftover.copy());
            }
        }
        save(player, remaining);
        return moved;
    }

    private static List<ItemStack> load(ServerPlayer player) {
        CompoundTag persisted = persisted(player);
        ListTag list = persisted.getList(KEY, Tag.TAG_COMPOUND);
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            ItemStack stack = ItemStack.parseOptional(player.server.registryAccess(), list.getCompound(i));
            if (!stack.isEmpty()) {
                items.add(stack);
            }
        }
        return items;
    }

    private static void save(ServerPlayer player, List<ItemStack> items) {
        ListTag list = new ListTag();
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                list.add(stack.copy().save(player.server.registryAccess()));
            }
        }
        CompoundTag persisted = persisted(player);
        if (list.isEmpty()) {
            persisted.remove(KEY);
        } else {
            persisted.put(KEY, list);
        }
    }

    private static CompoundTag persisted(Player player) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
        return persisted;
    }

}
