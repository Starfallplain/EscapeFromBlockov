package cn.starfallplain.escapefromblockov.hideout;

import cn.starfallplain.escapefromblockov.economy.EconomyApi;
import cn.starfallplain.escapefromblockov.warehouse.StashApi;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;

/**
 * 藏身处公共 API。升级结算顺序：校验解锁与等级，再校验钱包与仓库，最后扣款、扣物并升级。
 */
public final class HideoutApi {
    private HideoutApi() {}

    public static PlayerHideout get(Player player) {
        return player.getData(HideoutAttachments.PLAYER_HIDEOUT.get());
    }

    public static int getLevel(Player player, String facilityId) {
        return get(player).getLevel(facilityId);
    }

    public static boolean isUnlocked(Player player, String facilityId) {
        HideoutFacility facility = HideoutFacilityRegistry.get(facilityId);
        return facility != null && facility.unlockCondition().test(player, get(player));
    }

    public static UpgradeResult upgrade(ServerPlayer player, String facilityId) {
        HideoutFacility facility = HideoutFacilityRegistry.get(facilityId);
        if (facility == null) {
            return UpgradeResult.UNKNOWN_FACILITY;
        }
        PlayerHideout hideout = get(player);
        int current = hideout.getLevel(facilityId);
        if (current >= facility.maxLevel()) {
            return UpgradeResult.MAX_LEVEL;
        }
        if (!facility.unlockCondition().test(player, hideout)) {
            return UpgradeResult.LOCKED;
        }

        UpgradeCost cost = facility.costToUpgrade(current);
        if (!EconomyApi.get(player).canAfford(cost.rubles())) {
            return UpgradeResult.INSUFFICIENT_FUNDS;
        }
        for (UpgradeCost.ItemCost item : cost.items()) {
            if (StashApi.countItem(player, item.item()) < item.count()) {
                return UpgradeResult.INSUFFICIENT_ITEMS;
            }
        }

        EconomyApi.spend(player, cost.rubles());
        for (UpgradeCost.ItemCost item : cost.items()) {
            StashApi.removeItem(player, item.item(), item.count());
        }
        hideout.setLevel(facilityId, current + 1);
        NeoForge.EVENT_BUS.post(new HideoutUpgradeEvent(player, facility, current, current + 1));
        return UpgradeResult.SUCCESS;
    }

    public enum UpgradeResult {
        SUCCESS, UNKNOWN_FACILITY, MAX_LEVEL, LOCKED, INSUFFICIENT_FUNDS, INSUFFICIENT_ITEMS
    }
}