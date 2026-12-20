package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.item.medical.MedicalCatalog;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final String MOD_ID = "escapefromblockov";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);

    public static final List<DeferredItem<MedicalItem>> MEDICAL = MedicalCatalog.ALL.stream()
            .map(spec -> ITEMS.registerItem(spec.id(), properties -> new MedicalItem(spec)))
            .toList();

    public static final DeferredItem<BlockItem> LOOT_CRATE =
            ITEMS.registerSimpleBlockItem("loot_crate", ModBlocks.LOOT_CRATE);

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) MEDICAL.forEach(entry -> event.accept(entry.get()));
    }

    //单独暴露需要代码引用的物品
    public static final DeferredItem<Item> PC_CPU = ITEMS.registerSimpleItem("pc_cpu");
    static {
        ModRegistryHelper.registerMisc();
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(ModItems::creative);
    }
}
