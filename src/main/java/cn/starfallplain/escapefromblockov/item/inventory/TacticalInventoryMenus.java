package cn.starfallplain.escapefromblockov.item.inventory;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registry entry for the authoritative tactical inventory menu. */
public final class TacticalInventoryMenus {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(Registries.MENU, EscapeFromBlockov.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<TacticalInventoryMenu>> TACTICAL_INVENTORY =
            MENU_TYPES.register("tactical_inventory", () -> IMenuTypeExtension.create(
                    (containerId, inventory, data) -> new TacticalInventoryMenu(containerId, inventory)));

    private TacticalInventoryMenus() {}

    public static void register(IEventBus bus) {
        MENU_TYPES.register(bus);
    }
}
