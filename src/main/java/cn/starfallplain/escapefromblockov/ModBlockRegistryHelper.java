package cn.starfallplain.escapefromblockov;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;

public class ModBlockRegistryHelper {
    public static <T extends Block> DeferredBlock<T> registerCustomBlock(
            String id, java.util.function.Supplier<T> supplier) {
        return ModBlocks.BLOCKS.register(id, supplier);
    }
    public static DeferredBlock<Block> registerSimpleBlock(String id) {
        return ModBlocks.BLOCKS.register(id, () -> new Block(
                BlockBehaviour.Properties.of().strength(2.0f)
        ));
    }
}
