package cn.starfallplain.escapefromblockov;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, EscapeFromBlockov.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LootCrateBlockEntity>> LOOT_CRATE =
            BLOCK_ENTITIES.register("loot_crate", () -> BlockEntityType.Builder
                    .of(LootCrateBlockEntity::new, ModBlocks.LOOT_CRATE.get(), ModBlocks.LOOT_CORPSE.get())
                    .build(null));

    public static void register(IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
    }
}
