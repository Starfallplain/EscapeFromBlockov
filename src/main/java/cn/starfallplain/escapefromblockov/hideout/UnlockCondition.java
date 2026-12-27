package cn.starfallplain.escapefromblockov.hideout;

import net.minecraft.world.entity.player.Player;

/**
 * 藏身处设施的解锁条件，实现为函数式接口以便组合扩展。
 */
@FunctionalInterface
public interface UnlockCondition {
    boolean test(Player player, PlayerHideout hideout);

    static UnlockCondition always() {
        return (player, hideout) -> true;
    }

    static UnlockCondition playerLevel(int level) {
        return (player, hideout) -> player.experienceLevel >= level;
    }

    static UnlockCondition facility(String facilityId, int level) {
        return (player, hideout) -> hideout.getLevel(facilityId) >= level;
    }

    static UnlockCondition all(UnlockCondition... conditions) {
        return (player, hideout) -> {
            for (UnlockCondition condition : conditions) {
                if (!condition.test(player, hideout)) {
                    return false;
                }
            }
            return true;
        };
    }

    static UnlockCondition any(UnlockCondition... conditions) {
        return (player, hideout) -> {
            for (UnlockCondition condition : conditions) {
                if (condition.test(player, hideout)) {
                    return true;
                }
            }
            return false;
        };
    }
}