package cn.starfallplain.escapefromblockov.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Registry of named loot pools resolved from a point's container/location tags.
 *
 * <p>Resolution picks the most specific matching pool, falling back to the generic pool when no
 * pool matches. Pools registered later for the same key replace earlier entries. The built-in
 * pools are illustrative defaults; other mods or data can register additional pools at runtime.</p>
 */
public final class LootPoolCatalog {
    private static final CopyOnWriteArrayList<LootPool> POOLS = new CopyOnWriteArrayList<>();
    private static final LootPool DEFAULT = LootPool.generic();

    static {
        register(LootPool.of("medical", "medical", null, 40, 40, 20));
        register(LootPool.of("warehouse", "warehouse", null, 70, 25, 5));
        register(LootPool.of("military", "military", null, 30, 40, 30));
    }

    private LootPoolCatalog() {}

    public static void register(LootPool pool) {
        if (pool == null) {
            return;
        }
        unregister(pool.key());
        POOLS.add(pool);
    }

    public static void unregister(String key) {
        POOLS.removeIf(pool -> pool.key().equals(key));
    }

    public static LootPool resolve(String containerTag, String locationTag) {
        LootPool best = DEFAULT;
        int bestScore = -1;
        for (LootPool pool : POOLS) {
            if (!pool.matches(containerTag, locationTag)) {
                continue;
            }
            int score = pool.specificity();
            if (score > bestScore) {
                best = pool;
                bestScore = score;
            }
        }
        return best;
    }

    public static LootPool defaultPool() {
        return DEFAULT;
    }

    public static List<LootPool> pools() {
        return new ArrayList<>(POOLS);
    }
}
