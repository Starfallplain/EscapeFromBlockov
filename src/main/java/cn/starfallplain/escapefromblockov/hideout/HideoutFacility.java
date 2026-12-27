package cn.starfallplain.escapefromblockov.hideout;

import java.util.function.IntFunction;

/**
 * 藏身处的一间房间 / 设施定义。等级从 0 开始，直到 {@link #maxLevel()}。
 */
public record HideoutFacility(
        String id,
        int maxLevel,
        UnlockCondition unlockCondition,
        IntFunction<UpgradeCost> upgradeCost) {

    public HideoutFacility {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (maxLevel < 0) {
            throw new IllegalArgumentException("maxLevel must be non-negative");
        }
        if (unlockCondition == null) {
            throw new IllegalArgumentException("unlockCondition must not be null");
        }
        if (upgradeCost == null) {
            throw new IllegalArgumentException("upgradeCost must not be null");
        }
    }

    /** 从 {@code currentLevel} 升到 {@code currentLevel + 1} 的消耗。 */
    public UpgradeCost costToUpgrade(int currentLevel) {
        return upgradeCost.apply(currentLevel);
    }
}