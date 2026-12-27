package cn.starfallplain.escapefromblockov.economy.trader;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.Event;

/** 交易成功结算后广播。 */
public final class TraderTradeEvent extends Event {
    public enum Kind { BUY, SELL }

    private final ServerPlayer player;
    private final Trader trader;
    private final TradeOffer offer;
    private final Item item;
    private final int count;
    private final Kind kind;

    public TraderTradeEvent(ServerPlayer player, Trader trader, TradeOffer offer,
                            Item item, int count, Kind kind) {
        this.player = player;
        this.trader = trader;
        this.offer = offer;
        this.item = item;
        this.count = count;
        this.kind = kind;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    public Trader getTrader() {
        return trader;
    }

    public TradeOffer getOffer() {
        return offer;
    }

    public Item getItem() {
        return item;
    }

    public int getCount() {
        return count;
    }

    public Kind getKind() {
        return kind;
    }
}