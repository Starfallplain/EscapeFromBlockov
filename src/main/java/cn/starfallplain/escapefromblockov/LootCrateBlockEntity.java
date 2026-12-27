package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.loot.LootPool;
import cn.starfallplain.escapefromblockov.loot.LootPoolCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

public class LootCrateBlockEntity extends BlockEntity {

    public final ItemStackHandler inventory = new ItemStackHandler(27);
    private boolean lootGenerated = false;
    private String containerTag = "generic";
    private String locationTag = "";

    public LootCrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LOOT_CRATE.get(), pos, state);
    }

    /** Lazily fills the crate with weighted random loot on the first server-side access. */
    private void generateLoot() {
        if (lootGenerated || level == null || level.isClientSide) {
            return;
        }
        lootGenerated = true;
        RandomSource random = level.random;
        int min = Math.max(0, Config.LOOT_CRATE_MIN_ITEMS.get());
        int max = Math.max(min, Config.LOOT_CRATE_MAX_ITEMS.get());
        int count = min >= max ? min : min + random.nextInt(max - min + 1);
        LootPool pool = LootPoolCatalog.resolve(this.containerTag, this.locationTag);
        int placed = 0;
        for (int slot = 0; slot < inventory.getSlots() && placed < count; slot++) {
            ItemStack rolled = pool.roll(random, level.registryAccess());
            if (rolled.isEmpty()) {
                continue;
            }
            inventory.setStackInSlot(slot, rolled);
            placed++;
        }
        setChanged();
    }

    /** Assigns the container/location tags used to select this crate's loot pool. */
    public void setPoolTags(String containerTag, String locationTag) {
        this.containerTag = containerTag == null || containerTag.isBlank() ? "generic" : containerTag;
        this.locationTag = locationTag == null ? "" : locationTag;
        setChanged();
    }

    public String containerTag() {
        return this.containerTag;
    }

    public String locationTag() {
        return this.locationTag;
    }

    public ItemStack extractOne() {
        generateLoot();
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                inventory.setStackInSlot(i, ItemStack.EMPTY);
                setChanged();
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("lootGenerated", lootGenerated);
        tag.putString("containerTag", containerTag);
        tag.putString("locationTag", locationTag);
        tag.put("inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        lootGenerated = tag.getBoolean("lootGenerated");
        containerTag = tag.contains("containerTag") ? tag.getString("containerTag") : "generic";
        locationTag = tag.contains("locationTag") ? tag.getString("locationTag") : "";
        if (tag.contains("inventory")) {
            inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        }
    }
}
