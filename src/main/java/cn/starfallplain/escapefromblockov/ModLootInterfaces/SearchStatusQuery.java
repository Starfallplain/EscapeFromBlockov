package cn.starfallplain.escapefromblockov.ModLootInterfaces;

import net.minecraft.world.entity.player.Player;

public interface SearchStatusQuery {
    /** 当前玩家是否正在搜索 */
    boolean isSearching(Player player);

    /** 剩余搜索 tick，未搜索时返回 -1 */
    int getTicksLeft(Player player);

    /** 一次搜索的总 tick */
    int getTotalTicks();

}