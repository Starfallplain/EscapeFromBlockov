package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.Config;
import cn.starfallplain.escapefromblockov.ModEntities;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class RaidGuardManager {
    private RaidGuardManager() {}

    public static RaidGuardEntity spawnForRaid(ServerLevel level, UUID raidId, BlockPos home,
                                               BlockPos patrolA, BlockPos patrolB) {
        List<RaidGuardEntity> existing = level.getEntitiesOfClass(RaidGuardEntity.class,
                new net.minecraft.world.phys.AABB(home).inflate(64));
        int sameRaidCount = 0;
        for (RaidGuardEntity guard : existing) {
            if (!raidId.equals(guard.raidId())) continue;
            sameRaidCount++;
            if (guard.isAlive()) return guard;
        }
        if (sameRaidCount >= Config.RAID_GUARD_LIMIT.get()) return null;
        RaidGuardEntity guard = new RaidGuardEntity(ModEntities.RAID_GUARD.get(), level);
        guard.configureRaid(raidId, home, patrolA, patrolB, List.of(
                new ItemStack(Items.GOLD_INGOT, 2),
                new ItemStack(Items.IRON_INGOT, 1),
                new ItemStack(Items.BREAD, 1)));
        guard.moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 0, 0);
        level.addFreshEntity(guard);
        return guard;
    }
}
