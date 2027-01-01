package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Replaces vanilla duplicate drops with the ledger's authoritative non-protected drop list. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class RaidSettlementEvents {
    private RaidSettlementEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide
                || event.isCanceled()) return;
        UUID raidId = RaidLedger.activeRaid(player);
        if (raidId == null) return;
        boolean formal = RaidLedger.activeFormal(player);
        int seconds = Math.max(0, (int) ((player.level().getGameTime() - ledgerStarted(player)) / 20L));
        RaidLedger.Settlement settlement = RaidLedger.settle(
                player, raidId, RaidLedger.Outcome.DEATH, formal, seconds);
        event.getDrops().clear();
        boolean placed = RaidCorpse.place((net.minecraft.server.level.ServerLevel) player.level(),
                player.blockPosition(), settlement.dropped());
        if (!placed) for (ItemStack stack : settlement.dropped()) {
            event.getDrops().add(new ItemEntity(player.level(), player.getX(), player.getY(),
                    player.getZ(), stack.copy()));
        }
    }

    private static long ledgerStarted(ServerPlayer player) {
        return player.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
                .getCompound(EscapeFromBlockov.MODID + ":active_raid_ledger").getLong("started");
    }
}
