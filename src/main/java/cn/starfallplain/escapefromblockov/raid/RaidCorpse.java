package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.LootCrateBlockEntity;
import cn.starfallplain.escapefromblockov.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Spawns a searchable corpse container for a killed participant or guard. */
public final class RaidCorpse {
    private RaidCorpse() {}

    public static boolean place(ServerLevel level, BlockPos origin, List<ItemStack> items) {
        if (level == null || origin == null || items == null || items.isEmpty()) return false;
        BlockPos target = origin;
        if (!level.getBlockState(target).canBeReplaced()) target = target.above();
        if (!level.getBlockState(target).canBeReplaced()) return false;
        level.setBlock(target, ModBlocks.LOOT_CORPSE.get().defaultBlockState(), 3);
        if (level.getBlockEntity(target) instanceof LootCrateBlockEntity corpse) {
            corpse.populate(items);
            corpse.setChanged();
            return true;
        }
        return false;
    }
}
