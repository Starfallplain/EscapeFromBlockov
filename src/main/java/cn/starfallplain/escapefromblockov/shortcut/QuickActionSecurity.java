package cn.starfallplain.escapefromblockov.shortcut;

import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;

/**
 * Pure server-side validation for quick actions. Kept separate from networking so GameTests can
 * exercise it directly with a {@code FakePlayer}.
 */
public final class QuickActionSecurity {
    private QuickActionSecurity() {}

    /** Players who are dead, dying, missing or spectating may not trigger any quick action. */
    public static boolean alive(ServerPlayer player) {
        return player != null && !player.isDeadOrDying() && !player.isSpectator();
    }

    public static boolean canOpenTactical(ServerPlayer player) {
        return alive(player);
    }

    public static boolean canOpenStash(ServerPlayer player) {
        return alive(player) && !cn.starfallplain.escapefromblockov.raid.RaidManager.inRaid(player);
    }

    /**
     * Returns the inventory slot that currently holds a usable medical action, preferring the
     * selected hotbar slot and falling back to the offhand. Returns {@code -1} when no such item
     * is currently held.
     */
    public static int resolveMedicalSlot(ServerPlayer player) {
        if (!alive(player)) return -1;
        Inventory inventory = player.getInventory();
        if (inventory.getItem(inventory.selected).getItem() instanceof ItemUseApi.Action) {
            return inventory.selected;
        }
        if (inventory.getItem(Inventory.SLOT_OFFHAND).getItem() instanceof ItemUseApi.Action) {
            return Inventory.SLOT_OFFHAND;
        }
        return -1;
    }

    public static boolean canUseMedical(ServerPlayer player) {
        return resolveMedicalSlot(player) >= 0
                && ItemUseApi.current(player) == null
                && !player.isUsingItem();
    }

    public static boolean validate(ServerPlayer player, QuickActionType action) {
        return switch (action) {
            case OPEN_TACTICAL -> canOpenTactical(player);
            case USE_MEDICAL -> canUseMedical(player);
            case OPEN_STASH -> canOpenStash(player);
        };
    }
}
