package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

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

    /**
     * Replaces only the survival inventory screen. Using a subclass preserves every
     * {@code instanceof InventoryScreen} hook, especially medical drag-and-drop targeting.
     */
    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() == null
                || event.getNewScreen().getClass() != InventoryScreen.class) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.gameMode == null
                || minecraft.gameMode.hasInfiniteItems()) return;
        event.setNewScreen(new TacticalInventoryScreen(minecraft.player));
    }

    /**
     * Background event runs after vanilla's background hook but before slot items. Drawing
     * here lets the full-screen page own the backdrop and still keep real slot items on top.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onContainerBackground(ContainerScreenEvent.Render.Background event) {
        if (!(event.getContainerScreen() instanceof TacticalInventoryScreen screen)) return;
        screen.renderTacticalBackground(event.getGuiGraphics(),
                event.getMouseX(), event.getMouseY());
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onContainerForeground(ContainerScreenEvent.Render.Foreground event) {
        if (!(event.getContainerScreen() instanceof TacticalInventoryScreen screen)) return;
        screen.renderTacticalForeground(event.getGuiGraphics(),
                event.getMouseX(), event.getMouseY());
    }
}
