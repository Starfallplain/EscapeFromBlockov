package cn.starfallplain.escapefromblockov;

import net.minecraft.world.item.Item;


public class ModItemsRegistryHelper {
    public static final String[] MISC_IDS = {
        "pc_cpu",
        "light_bulb",
        "bundle_of_wires",
        "power_cord",
        "electric_drill",
        "golden_smartphone",
        "radiator_helix",
        "ram_stick",
        "graphics_card",
        "game_console",
        "flash_storage_module",
        "uhf_rfid_reader",
        "usb_adapter",
        "server_ram_module",
        "gas_analyzer",
        "geiger_muller_counter",
        "electronic_components",
        "capacitor",
        "electric_motor"
    };
    public static void registerMisc() {
        for (String id : MISC_IDS) {
            ModItems.ITEMS.registerSimpleItem(id,new Item.Properties().stacksTo(1));
        }
    }
}
