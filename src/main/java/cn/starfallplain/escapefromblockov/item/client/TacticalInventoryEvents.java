package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.item.inventory.OpenTacticalInventoryPayload;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryMenus;
import cn.starfallplain.escapefromblockov.loot.LootTransferScreen;
import cn.starfallplain.escapefromblockov.ui.ClientUiContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client integration for the authoritative tactical inventory menu.
 *
 * <p>The vanilla inventory-screen shortcut is intercepted before a client-only
 * {@code InventoryMenu} can open. A server request opens the real
 * {@code TacticalInventoryMenu}; NeoForge then constructs this screen through the menu-screen
 * registration below.</p>
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class TacticalInventoryEvents {
    private TacticalInventoryEvents() {}

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() == null
                || event.getNewScreen().getClass() != InventoryScreen.class) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (!ClientUiContext.isGameplaySession(minecraft) || minecraft.gameMode == null
                || minecraft.gameMode.hasInfiniteItems()) return;

        event.setCanceled(true);
        PacketDistributor.sendToServer(OpenTacticalInventoryPayload.INSTANCE);
    }

    @SubscribeEvent
    public static void onContainerForeground(ContainerScreenEvent.Render.Foreground event) {
        if (!(event.getContainerScreen() instanceof TacticalInventoryScreen screen)) return;
        if (!ClientUiContext.isGameplaySession(Minecraft.getInstance())) return;
        screen.renderTacticalForeground(event.getGuiGraphics(),
                event.getMouseX(), event.getMouseY());
    }

    /** Mod-bus bridge kept as a nested subscriber so all client wiring stays in this file. */
    @EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
    public static final class ModBusEvents {
        private ModBusEvents() {}

        @SubscribeEvent
        public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
            event.register(TacticalInventoryMenus.TACTICAL_INVENTORY.get(),
                    TacticalInventoryScreen::new);
            event.register(TacticalInventoryMenus.STASH.get(), StashScreen::new);
            event.register(TacticalInventoryMenus.LOOT_TRANSFER.get(), LootTransferScreen::new);
        }
    }
}
