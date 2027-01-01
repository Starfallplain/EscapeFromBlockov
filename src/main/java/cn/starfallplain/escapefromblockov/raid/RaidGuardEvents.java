package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class RaidGuardEvents {
    private RaidGuardEvents() {}

    @SubscribeEvent
    public static void onGuardDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof RaidGuardEntity guard)) return;
        if (event.getSource().getEntity() instanceof ServerPlayer killer) {
            RaidLedger.addKill(killer, guard.raidId());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGuardDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof RaidGuardEntity guard) || event.isCanceled()) return;
        event.getDrops().clear();
        boolean placed = RaidCorpse.place((net.minecraft.server.level.ServerLevel) guard.level(),
                guard.blockPosition(), guard.guardLoot());
        if (!placed) {
            for (ItemStack stack : guard.guardLoot()) {
                event.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(
                        guard.level(), guard.getX(), guard.getY(), guard.getZ(), stack.copy()));
            }
        }
    }
}
