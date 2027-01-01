package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.economy.trader.TradeOffer;
import cn.starfallplain.escapefromblockov.economy.trader.Trader;
import cn.starfallplain.escapefromblockov.economy.trader.TraderRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Stable server-side ruble estimates used by raid reports and pending deliveries. */
public final class RaidItemValues {
    private static final Map<Item, Long> PRICES = new HashMap<>();
    private static final Map<String, Long> MEDICAL_PRICES = new ConcurrentHashMap<>();

    static {
        PRICES.put(Items.EMERALD, 150L);
        PRICES.put(Items.DIAMOND, 1000L);
        PRICES.put(Items.GOLD_INGOT, 200L);
        PRICES.put(Items.IRON_INGOT, 50L);
        PRICES.put(Items.APPLE, 20L);
        PRICES.put(Items.BREAD, 10L);
        PRICES.put(Items.STONE, 1L);
        for (Trader trader : TraderRegistry.all()) {
            for (TradeOffer offer : trader.offers()) {
                PRICES.putIfAbsent(offer.getItem(), offer.getSellPrice());
            }
        }
        for (var spec : cn.starfallplain.escapefromblockov.item.medical.MedicalCatalog.ALL) {
            MEDICAL_PRICES.put(spec.id(), (long) spec.price());
        }
    }

    private RaidItemValues() {}

    public static long valueOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0L;
        var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        long unit = key != null && "escapefromblockov".equals(key.getNamespace())
                ? MEDICAL_PRICES.getOrDefault(key.getPath(), 100L)
                : PRICES.getOrDefault(stack.getItem(), 100L);
        return unit * stack.getCount();
    }

    public static long valueOf(Item item, int count) {
        return PRICES.getOrDefault(item, 100L) * Math.max(0, count);
    }
}
