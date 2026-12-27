package cn.starfallplain.escapefromblockov.hideout;

import java.util.List;
import net.minecraft.world.item.Item;

/**
 * 升级消耗：卢布从钱包扣除，物品从玩家仓库扣除。
 */
public record UpgradeCost(long rubles, List<ItemCost> items) {

    public record ItemCost(Item item, int count) {
        public ItemCost {
            if (item == null) {
                throw new IllegalArgumentException("item must not be null");
            }
            if (count < 0) {
                throw new IllegalArgumentException("count must be non-negative");
            }
        }
    }

    public UpgradeCost {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static UpgradeCost rubles(long amount) {
        return new UpgradeCost(amount, List.of());
    }

    public static UpgradeCost none() {
        return new UpgradeCost(0L, List.of());
    }

    public static UpgradeCost withItem(long rubles, Item item, int count) {
        return new UpgradeCost(rubles, List.of(new ItemCost(item, count)));
    }
}