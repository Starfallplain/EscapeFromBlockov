package cn.starfallplain.escapefromblockov.item.inventory;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Keeps tactical attachment contents from disappearing when a player dies.
 * Items are added to the normal death-drop collection before the old player data is discarded.
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class TacticalInventoryEvents {
    private TacticalInventoryEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || player.level().isClientSide
                || event.isCanceled()) return;
        TacticalInventoryData data = TacticalInventoryAttachments.getExistingOrNull(player);
        if (data == null) return;

        for (TacticalGearSlot gear : TacticalGearSlot.values()) {
            drop(event, player, data.getGear(gear));
        }
        for (var kind : cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout.Kind.values()) {
            for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
                drop(event, player, data.getContainer(kind, i));
            }
        }
        data.clearGear();
        data.clearContainers();
    }

    private static void drop(LivingDropsEvent event, Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        event.getDrops().add(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(),
                stack.copy()));
    }
}
