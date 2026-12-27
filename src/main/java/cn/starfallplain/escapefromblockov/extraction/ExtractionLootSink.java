package cn.starfallplain.escapefromblockov.extraction;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Receives the loot recovered by a {@link ExtractionOutcome#RECOVER_LOOT} extraction. */
@FunctionalInterface
public interface ExtractionLootSink {
    void accept(ServerPlayer player, List<ItemStack> loot);
}
