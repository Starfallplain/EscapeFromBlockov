package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;

/**
 * NeoForge 1.21.1 client game-bus integration for the tactical inventory overlay.
 *
 * <p>{@link ContainerScreenEvent.Render.Foreground} is fired on the client game bus after the
 * container foreground but before item tooltips and the cursor stack. Keeping it as an overlay
 * preserves vanilla {@link InventoryScreen} input semantics and the existing medical drag path.</p>
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class TacticalInventoryEvents {
    private TacticalInventoryEvents() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onContainerForeground(ContainerScreenEvent.Render.Foreground event) {
        if (!(event.getContainerScreen() instanceof InventoryScreen screen)) return;
        TacticalInventoryScreen.render(event.getGuiGraphics(), screen,
                event.getMouseX(), event.getMouseY());
    }
}
