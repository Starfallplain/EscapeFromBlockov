package cn.starfallplain.escapefromblockov;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(EscapeFromBlockov.MODID);

    public static final DeferredBlock<LootCrateBlock> LOOT_CRATE =
            ModBlockRegistryHelper.registerCustomBlock("loot_crate",
                    () -> new LootCrateBlock(BlockBehaviour.Properties.of().strength(2.0f)));

    public static final DeferredBlock<LootCrateBlock> LOOT_CORPSE =
            ModBlockRegistryHelper.registerCustomBlock("loot_corpse",
                    () -> new LootCrateBlock(BlockBehaviour.Properties.of().strength(2.0f)));

    public static void register(IEventBus bus){
        BLOCKS.register(bus);
    }
}
