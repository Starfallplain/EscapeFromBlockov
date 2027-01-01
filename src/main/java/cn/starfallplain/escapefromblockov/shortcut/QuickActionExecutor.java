package cn.starfallplain.escapefromblockov.shortcut;

import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryMenu;
import cn.starfallplain.escapefromblockov.warehouse.StashMenu;
import net.minecraft.server.level.ServerPlayer;

/**
 * Executes a validated quick action on the server. Validation always runs first so the action can
 * never be applied without the same gates the network handler enforces.
 */
public final class QuickActionExecutor {
    private QuickActionExecutor() {}

    /** Runs the action when the player passes validation. Returns false when it was rejected. */
    public static boolean execute(ServerPlayer player, QuickActionType action) {
        if (!QuickActionSecurity.validate(player, action)) return false;
        return switch (action) {
            case OPEN_TACTICAL -> TacticalInventoryMenu.open(player);
            case USE_MEDICAL -> useMedical(player);
            case OPEN_STASH -> StashMenu.open(player);
        };
    }

    private static boolean useMedical(ServerPlayer player) {
        int slot = QuickActionSecurity.resolveMedicalSlot(player);
        if (slot < 0) return false;
        return ItemUseApi.begin(player, slot, "");
    }

}
