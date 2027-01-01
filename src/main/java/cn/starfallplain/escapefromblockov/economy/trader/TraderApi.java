package cn.starfallplain.escapefromblockov.economy.trader;

import cn.starfallplain.escapefromblockov.economy.EconomyApi;
import cn.starfallplain.escapefromblockov.warehouse.StashApi;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/**
 * 经济联络人公共 API。买入/卖出均先校验后结算；买入放入仓库失败时全额退款并回滚。
 */
public final class TraderApi {
    private TraderApi() {}

    public static PlayerTraderState getState(Player player) {
        return player.getData(TraderAttachments.PLAYER_TRADER_STATE.get());
    }

    public static int getLevel(Player player, String traderId) {
        return getState(player).getLevel(traderId);
    }

    public static boolean isUnlocked(Player player, String traderId) {
        Trader trader = TraderRegistry.get(traderId);
        return trader != null && getLevel(player, traderId) >= trader.unlockLevel();
    }

    public static TradeResult buy(ServerPlayer player, String traderId, Item item, int count) {
        if (cn.starfallplain.escapefromblockov.raid.RaidManager.inRaid(player)) return TradeResult.LOCKED;
        Trader trader = TraderRegistry.get(traderId);
        if (trader == null) {
            return TradeResult.UNKNOWN_TRADER;
        }
        if (!isUnlocked(player, traderId)) {
            return TradeResult.LOCKED;
        }
        TradeOffer offer = trader.findOffer(item);
        if (offer == null) {
            return TradeResult.UNKNOWN_OFFER;
        }
        if (count <= 0) {
            return TradeResult.INVALID_COUNT;
        }
        TraderStock stock = TraderStock.get(player.server);
        int available = stock.available(trader, offer);
        if (count > available) {
            return TradeResult.INSUFFICIENT_STOCK;
        }

        long total = safeMultiply(offer.getBuyPrice(), count);
        if (total < 0L || !EconomyApi.spend(player, total)) {
            return TradeResult.INSUFFICIENT_FUNDS;
        }

        ItemStack leftover = StashApi.addItem(player, offer.stack(count));
        if (!leftover.isEmpty()) {
            // 仓库放不下，全额退款并移除已放入的部分，保证交易原子性。
            EconomyApi.add(player, total);
            StashApi.removeItem(player, item, count - leftover.getCount());
            return TradeResult.STASH_FULL;
        }

        stock.update(trader, offer, available - count);
        getState(player).gainLevel(traderId);
        NeoForge.EVENT_BUS.post(new TraderTradeEvent(player, trader, offer, item, count,
                TraderTradeEvent.Kind.BUY));
        return TradeResult.SUCCESS;
    }

    public static TradeResult sell(ServerPlayer player, String traderId, Item item, int count) {
        if (cn.starfallplain.escapefromblockov.raid.RaidManager.inRaid(player)) return TradeResult.LOCKED;
        Trader trader = TraderRegistry.get(traderId);
        if (trader == null) {
            return TradeResult.UNKNOWN_TRADER;
        }
        if (!isUnlocked(player, traderId)) {
            return TradeResult.LOCKED;
        }
        TradeOffer offer = trader.findOffer(item);
        if (offer == null) {
            return TradeResult.UNKNOWN_OFFER;
        }
        if (count <= 0) {
            return TradeResult.INVALID_COUNT;
        }

        if (StashApi.countItem(player, item) < count) {
            return TradeResult.INSUFFICIENT_ITEMS;
        }
        long credit = safeMultiply(offer.getSellPrice(), count);
        if (credit < 0L) {
            return TradeResult.INVALID_COUNT;
        }

        ItemStack removed = StashApi.removeItem(player, item, count);
        if (removed.getCount() != count) {
            // 防御性回滚（正常流程不会走到这里）。
            StashApi.addItem(player, removed);
            return TradeResult.INSUFFICIENT_ITEMS;
        }

        EconomyApi.add(player, credit);
        getState(player).gainLevel(traderId);
        NeoForge.EVENT_BUS.post(new TraderTradeEvent(player, trader, offer, item, count,
                TraderTradeEvent.Kind.SELL));
        return TradeResult.SUCCESS;
    }

    public static void restock(String traderId) {
        Trader trader = TraderRegistry.get(traderId);
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (trader != null && server != null) {
            var stock = TraderStock.get(server);
            for (var offer : trader.offers()) stock.update(trader, offer, offer.getRestockAmount());
        }
    }

    private static long safeMultiply(long a, long b) {
        if (a == 0L || b == 0L) {
            return 0L;
        }
        if (a > 0L && b > 0L && a > Long.MAX_VALUE / b) {
            return -1L;
        }
        return a * b;
    }

    public enum TradeResult {
        SUCCESS, UNKNOWN_TRADER, LOCKED, UNKNOWN_OFFER, INVALID_COUNT,
        INSUFFICIENT_STOCK, INSUFFICIENT_FUNDS, STASH_FULL, INSUFFICIENT_ITEMS
    }
}
