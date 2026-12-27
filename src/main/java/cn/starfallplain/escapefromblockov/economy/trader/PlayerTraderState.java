package cn.starfallplain.escapefromblockov.economy.trader;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * 玩家与各商人的忠诚度等级，服务端权威并随玩家持久化。
 */
public final class PlayerTraderState implements INBTSerializable<CompoundTag> {
    public static final int MAX_LEVEL = 10;

    private final Map<String, Integer> levels = new LinkedHashMap<>();

    public PlayerTraderState() {}

    public int getLevel(String traderId) {
        return levels.getOrDefault(traderId, 0);
    }

    public void setLevel(String traderId, int level) {
        levels.put(traderId, Math.max(0, Math.min(MAX_LEVEL, level)));
    }

    /** 完成一次交易后提升 1 级，封顶 {@link #MAX_LEVEL}。 */
    public int gainLevel(String traderId) {
        int next = Math.min(MAX_LEVEL, getLevel(traderId) + 1);
        levels.put(traderId, next);
        return next;
    }

    public Map<String, Integer> snapshot() {
        return Map.copyOf(levels);
    }

    public void sanitize() {
        levels.replaceAll((id, level) -> Math.max(0, Math.min(MAX_LEVEL, level)));
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag root = new CompoundTag();
        CompoundTag map = new CompoundTag();
        for (Map.Entry<String, Integer> entry : levels.entrySet()) {
            map.putInt(entry.getKey(), entry.getValue());
        }
        root.put("levels", map);
        return root;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        levels.clear();
        CompoundTag map = tag.getCompound("levels");
        for (String key : map.getAllKeys()) {
            levels.put(key, map.getInt(key));
        }
        sanitize();
    }
}