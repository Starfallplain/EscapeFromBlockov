package cn.starfallplain.escapefromblockov.economy.trader;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;

/**
 * 经济联络人定义。库存池由 {@link TradeOffer} 组成；{@code unlockLevel} 是所需的忠诚度等级门槛。
 */
public final class Trader {
    private final String id;
    private final int unlockLevel;
    private final List<TradeOffer> offers;

    public Trader(String id, int unlockLevel, List<TradeOffer> offers) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (unlockLevel < 0) {
            throw new IllegalArgumentException("unlockLevel must be non-negative");
        }
        this.id = id;
        this.unlockLevel = unlockLevel;
        this.offers = new ArrayList<>(offers);
    }

    public String id() {
        return id;
    }

    public int unlockLevel() {
        return unlockLevel;
    }

    public List<TradeOffer> offers() {
        return List.copyOf(offers);
    }

    public TradeOffer findOffer(Item item) {
        for (TradeOffer offer : offers) {
            if (offer.getItem() == item) {
                return offer;
            }
        }
        return null;
    }

    /** 把所有库存恢复到补货量。 */
    public void restock() {
        for (TradeOffer offer : offers) {
            offer.restock();
        }
    }
}