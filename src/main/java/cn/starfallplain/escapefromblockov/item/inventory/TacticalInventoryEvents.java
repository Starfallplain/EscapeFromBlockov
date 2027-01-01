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

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || player.level().isClientSide
                || event.isCanceled()) return;
        TacticalInventoryData data = TacticalInventoryAttachments.getExistingOrNull(player);
        if (data == null) return;

        for (TacticalGearSlot gear : TacticalGearSlot.values()) {
            if (gear == TacticalGearSlot.SPECIAL) continue;
            drop(event, player, data.getGear(gear));
        }
        for (var kind : cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout.Kind.values()) {
            if (kind == cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout.Kind.SPECIAL) continue;
            for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
                drop(event, player, data.getContainer(kind, i));
            }
        }
        for (TacticalGearSlot gear : TacticalGearSlot.values()) {
            if (gear != TacticalGearSlot.SPECIAL) data.setGear(gear, ItemStack.EMPTY);
        }
        for (var kind : cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout.Kind.values()) {
            if (kind == cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout.Kind.SPECIAL) continue;
            for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
                data.setContainer(kind, i, ItemStack.EMPTY);
            }
        }
    }

    private static void drop(LivingDropsEvent event, Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        event.getDrops().add(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(),
                stack.copy()));
    }
}
