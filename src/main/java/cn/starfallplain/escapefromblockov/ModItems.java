package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.item.medical.MedicalCatalog;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final String MOD_ID = "escapefromblockov";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final List<DeferredItem<MedicalItem>> MEDICAL = MedicalCatalog.ALL.stream()
            .map(spec -> ITEMS.registerItem(spec.id(), properties -> new MedicalItem(spec)))
            .toList();

    public static final DeferredItem<BlockItem> LOOT_CRATE =
            ITEMS.registerSimpleBlockItem("loot_crate", ModBlocks.LOOT_CRATE);

    public static final DeferredItem<BlockItem> LOOT_CORPSE =
            ITEMS.registerSimpleBlockItem("loot_corpse", ModBlocks.LOOT_CORPSE);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CREATIVE_TAB = CREATIVE_TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.escapefromblockov"))
                    .icon(() -> new ItemStack(MEDICAL.get(0).get()))
                    .displayItems((parameters, output) ->
                            ITEMS.getEntries().forEach(entry -> output.accept(entry.get())))
                    .build());

    //单独暴露需要代码引用的物品
    public static final DeferredItem<Item> PC_CPU = ITEMS.registerSimpleItem("pc_cpu",new Item.Properties().stacksTo(1));
    static {
        ModItemsRegistryHelper.registerMisc();
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        CREATIVE_TABS.register(bus);
    }
}
