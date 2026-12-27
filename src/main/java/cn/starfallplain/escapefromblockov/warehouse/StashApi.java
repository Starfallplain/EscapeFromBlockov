package cn.starfallplain.escapefromblockov.warehouse;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Public stash API. The stash is server-authoritative and persisted with the player; there is no
 * client synchronization yet, so writes are intentionally local and cheap.
 */
public final class StashApi {
    private StashApi() {}

    public static PlayerStash get(Player player) {
        return player.getData(StashAttachments.PLAYER_STASH.get());
    }

    public static int getCapacity(Player player) {
        return get(player).getCapacity();
    }

    public static int getSlots(Player player) {
        return get(player).getSlots();
    }

    public static ItemStack getSlot(Player player, int index) {
        return get(player).getSlot(index);
    }

    public static int countItem(Player player, Item item) {
        return get(player).countItem(item);
    }

    /** Adds a stack and returns the portion that did not fit. */
    public static ItemStack addItem(Player player, ItemStack stack) {
        return get(player).addItem(stack);
    }

    /** Removes up to {@code count} of the requested item and returns the removed stack. */
    public static ItemStack removeItem(Player player, Item item, int count) {
        return get(player).removeItem(item, count);
    }

    public static boolean isEmpty(Player player) {
        return get(player).isEmpty();
    }

    public static void clear(Player player) {
        get(player).clear();
    }
}
