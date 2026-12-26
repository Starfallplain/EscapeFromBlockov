package cn.starfallplain.escapefromblockov;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

public class LootCrateBlockEntity extends BlockEntity {

    public final ItemStackHandler inventory = new ItemStackHandler(27);

    public LootCrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LOOT_CRATE.get(), pos, state);
        // 第一版先塞一个测试物品
        inventory.setStackInSlot(0, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ModItems.MOD_ID, "pc_cpu"))));
    }

    public ItemStack extractOne() {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemStack copy = stack.copy();
                inventory.setStackInSlot(i, ItemStack.EMPTY);
                return copy;
            }
        }
        return ItemStack.EMPTY;
    }
}
