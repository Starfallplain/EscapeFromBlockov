package cn.starfallplain.escapefromblockov;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final String MOD_ID = "escapefromblockov";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);

    public static final DeferredItem<BlockItem> LOOT_CRATE =
            ITEMS.registerSimpleBlockItem("loot_crate", ModBlocks.LOOT_CRATE);

    // 只注册这一个物品：pc_cpu
    //单独暴露需要代码引用的物品
    public static final DeferredItem<Item> PC_CPU = ITEMS.registerSimpleItem("pc_cpu");
    static {
        ModRegistryHelper.registerMisc();
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
