package cn.starfallplain.escapefromblockov.economy.trader;

import cn.starfallplain.escapefromblockov.loot.LootRoller;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 商人注册表。默认注册两名经济联络人，扩展代码可继续 {@link #register(Trader)}。
 */
public final class TraderRegistry {
    private static final Map<String, Trader> TRADERS = new LinkedHashMap<>();

    static {
        register(new Trader("fence", 0, List.of(
                new TradeOffer(Items.IRON_INGOT, 100L, 50L, 32, 32),
                new TradeOffer(Items.GOLD_INGOT, 400L, 200L, 16, 16),
                new TradeOffer(Items.DIAMOND, 2000L, 1000L, 4, 4))));
        register(new Trader("blackmarket", 2, List.of(
                new TradeOffer(Items.EMERALD, 300L, 150L, 8, 8))));
    }

    private TraderRegistry() {}

    public static void register(Trader trader) {
        if (TRADERS.containsKey(trader.id())) {
            throw new IllegalArgumentException("duplicate trader id: " + trader.id());
        }
        TRADERS.put(trader.id(), trader);
    }

    public static Trader get(String id) {
        return TRADERS.get(id);
    }

    public static Collection<Trader> all() {
        return TRADERS.values();
    }

    /**
     * 复用 {@link LootRoller}：从模组战利品标签里摇出一件物品，作为动态库存条目。
     * 摇不到物品时返回 null。
     */
    public static TradeOffer rollOffer(RandomSource random, RegistryAccess registryAccess,
                                       long buyPrice, long sellPrice, int stock) {
        ItemStack rolled = LootRoller.roll(random, registryAccess);
        if (rolled.isEmpty()) {
            return null;
        }
        return new TradeOffer(rolled.getItem(), buyPrice, sellPrice, stock, stock);
    }
}