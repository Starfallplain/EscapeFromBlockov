package cn.starfallplain.escapefromblockov.economy.trader;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 商人库存中的一条可交易物品。库存数量可变，补货时恢复到 {@link #getRestockAmount()}。
 */
public final class TradeOffer {
    private final Item item;
    private final long buyPrice;
    private final long sellPrice;
    private final int restockAmount;
    private int stock;

    public TradeOffer(Item item, long buyPrice, long sellPrice, int stock, int restockAmount) {
        if (item == null) {
            throw new IllegalArgumentException("item must not be null");
        }
        if (buyPrice < 0L || sellPrice < 0L) {
            throw new IllegalArgumentException("prices must be non-negative");
        }
        if (stock < 0 || restockAmount < 0) {
            throw new IllegalArgumentException("counts must be non-negative");
        }
        this.item = item;
        this.buyPrice = buyPrice;
        this.sellPrice = sellPrice;
        this.stock = stock;
        this.restockAmount = restockAmount;
    }

    public Item getItem() {
        return item;
    }

    public long getBuyPrice() {
        return buyPrice;
    }

    public long getSellPrice() {
        return sellPrice;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = Math.max(0, stock);
    }

    public int getRestockAmount() {
        return restockAmount;
    }

    public void restock() {
        this.stock = restockAmount;
    }

    public ItemStack stack(int count) {
        return new ItemStack(item, count);
    }
}