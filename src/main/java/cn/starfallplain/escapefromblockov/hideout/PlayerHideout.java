package cn.starfallplain.escapefromblockov.hideout;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * 玩家藏身处状态：按设施 id 记录等级。服务端权威，随玩家持久化。
 */
public final class PlayerHideout implements INBTSerializable<CompoundTag> {
    private final Map<String, Integer> levels = new LinkedHashMap<>();

    public PlayerHideout() {}

    public int getLevel(String facilityId) {
        return levels.getOrDefault(facilityId, 0);
    }

    public void setLevel(String facilityId, int level) {
        levels.put(facilityId, Math.max(0, level));
    }

    public Map<String, Integer> snapshot() {
        return Map.copyOf(levels);
    }

    public void sanitize() {
        levels.replaceAll((id, level) -> Math.max(0, level));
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