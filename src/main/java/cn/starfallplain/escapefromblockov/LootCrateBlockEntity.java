package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.loot.LootPool;
import cn.starfallplain.escapefromblockov.loot.LootPoolCatalog;
import cn.starfallplain.escapefromblockov.raid.RaidItemTags;
import cn.starfallplain.escapefromblockov.raid.RaidLedger;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

public class LootCrateBlockEntity extends BlockEntity {
    public static final int SEARCH_TICKS = 60;
    public static final int REVEAL_INTERVAL_TICKS = 8;

    private boolean searched;
    public final ItemStackHandler inventory = new ItemStackHandler(27);
    private final boolean[] revealed = new boolean[27];
    private boolean lootGenerated;
    private long searchStartedAt = Long.MIN_VALUE;
    private String containerTag = "generic";
    private String locationTag = "";

    public LootCrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LOOT_CRATE.get(), pos, state);
    }

    /** Lazily fills the crate with the configured weighted pool on the first server-side access. */
    public void generateLoot() {
        if (lootGenerated || searched || level == null || level.isClientSide) return;
        lootGenerated = true;
        RandomSource random = level.random;
        int min = Math.max(0, Config.LOOT_CRATE_MIN_ITEMS.get());
        int max = Math.max(min, Config.LOOT_CRATE_MAX_ITEMS.get());
        int count = min >= max ? min : min + random.nextInt(max - min + 1);
        LootPool pool = LootPoolCatalog.resolve(containerTag, locationTag);
        int placed = 0;
        for (int slot = 0; slot < inventory.getSlots() && placed < count; slot++) {
            ItemStack rolled = pool.roll(random, level.registryAccess());
            if (rolled.isEmpty()) continue;
            inventory.setStackInSlot(slot, rolled);
            placed++;
        }
        setChanged();
    }

    /** Replaces the contents with an already prepared loot list (used for corpses/tests). */
    public void populate(List<ItemStack> items) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            inventory.setStackInSlot(i, ItemStack.EMPTY);
            revealed[i] = false;
        }
        int slot = 0;
        if (items != null) {
            for (ItemStack stack : items) {
                if (stack == null || stack.isEmpty() || slot >= inventory.getSlots()) continue;
                inventory.setStackInSlot(slot++, stack.copy());
            }
        }
        lootGenerated = true;
        searched = false;
        searchStartedAt = Long.MIN_VALUE;
        setChanged();
    }

    /** Starts a shared search timer and returns how many ticks remain until reveal begins. */
    public int beginSearch(long gameTime) {
        generateLoot();
        if (searchStartedAt == Long.MIN_VALUE) {
            searchStartedAt = gameTime;
        }
        return ticksUntilReady(gameTime);
    }

    public int ticksUntilReady(long gameTime) {
        if (searchStartedAt == Long.MIN_VALUE) return SEARCH_TICKS;
        return (int) Math.max(0L, SEARCH_TICKS - (gameTime - searchStartedAt));
    }

    public boolean isSearchReady(long gameTime) {
        return searchStartedAt != Long.MIN_VALUE && ticksUntilReady(gameTime) == 0;
    }

    public boolean isSearchStarted() {
        return searchStartedAt != Long.MIN_VALUE;
    }

    public boolean isRevealed(int slot) {
        return slot >= 0 && slot < revealed.length && revealed[slot];
    }

    public boolean isFullyRevealed() {
        for (int i = 0; i < inventory.getSlots(); i++) {
            if (!inventory.getStackInSlot(i).isEmpty() && !revealed[i]) return false;
        }
        return true;
    }

    public int revealedCount() {
        int count = 0;
        for (boolean value : revealed) if (value) count++;
        return count;
    }

    public void serverTick() {
        if (level == null || level.isClientSide || searchStartedAt == Long.MIN_VALUE) return;
        advanceReveal(level.getGameTime());
    }

    /** Advances shared reveal state; public so tests can deterministically drive the timer. */
    public void advanceReveal(long gameTime) {
        if (searchStartedAt == Long.MIN_VALUE) return;
        long elapsed = gameTime - searchStartedAt;
        if (elapsed < SEARCH_TICKS) return;
        int target = 1 + (int) ((elapsed - SEARCH_TICKS) / REVEAL_INTERVAL_TICKS);
        int nonEmpty = 0;
        for (int i = 0; i < inventory.getSlots(); i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) nonEmpty++;
        }
        target = Math.min(target, nonEmpty);
        int changed = 0;
        while (revealedCount() < target) {
            int next = -1;
            for (int i = 0; i < inventory.getSlots(); i++) {
                if (!inventory.getStackInSlot(i).isEmpty() && !revealed[i]) {
                    next = i;
                    break;
                }
            }
            if (next < 0) break;
            revealed[next] = true;
            changed++;
        }
        if (changed > 0) {
            if (isFullyRevealed()) searched = true;
            setChanged();
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    /**
     * Atomically removes a revealed stack. The extraction step tags the resulting stack with the
     * active raid id so it can later be counted as acquired loot rather than brought-in gear.
     */
    public ItemStack extractRevealed(ServerPlayer looter, int slot, int count) {
        if (slot < 0 || slot >= inventory.getSlots() || !revealed[slot] || count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack extracted = inventory.extractItem(slot, count, false);
        if (extracted.isEmpty()) return ItemStack.EMPTY;
        if (looter != null) {
            java.util.UUID raidId = RaidLedger.activeRaid(looter);
            if (raidId != null) {
                RaidItemTags.markLoot(extracted, raidId, "loot:" + worldPosition.asLong());
            }
        }
        setChanged();
        return extracted;
    }

    /** Assigns the container/location tags used to select this crate's loot pool. */
    public void setPoolTags(String containerTag, String locationTag) {
        this.containerTag = containerTag == null || containerTag.isBlank() ? "generic" : containerTag;
        this.locationTag = locationTag == null ? "" : locationTag;
        setChanged();
    }

    public String containerTag() {
        return containerTag;
    }

    public String locationTag() {
        return locationTag;
    }

    public boolean isEmpty() {
        for (int i = 0; i < inventory.getSlots(); i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) return false;
        }
        return true;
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

    public boolean isSearched() {
        return searched;
    }

    public void markSearched() {
        searched = true;
        lootGenerated = true;
        java.util.Arrays.fill(revealed, true);
        setChanged();
    }

    public void clearInventory() {
        for (int i = 0; i < inventory.getSlots(); i++) {
            inventory.setStackInSlot(i, ItemStack.EMPTY);
            revealed[i] = false;
        }
        searched = true;
        lootGenerated = true;
        searchStartedAt = Long.MIN_VALUE;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("lootGenerated", lootGenerated);
        tag.putBoolean("searched", searched);
        int mask = 0;
        for (int i = 0; i < revealed.length; i++) if (revealed[i]) mask |= 1 << i;
        tag.putInt("revealedMask", mask);
        tag.putLong("searchStartedAt", searchStartedAt);
        tag.putString("containerTag", containerTag);
        tag.putString("locationTag", locationTag);
        tag.put("inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        searched = tag.getBoolean("searched") || tag.getBoolean("Searched");
        lootGenerated = tag.getBoolean("lootGenerated") || searched;
        searchStartedAt = tag.contains("searchStartedAt") ? tag.getLong("searchStartedAt") : Long.MIN_VALUE;
        int mask = tag.getInt("revealedMask");
        for (int i = 0; i < revealed.length; i++) revealed[i] = (mask & (1 << i)) != 0;
        containerTag = tag.contains("containerTag") ? tag.getString("containerTag") : "generic";
        locationTag = tag.contains("locationTag") ? tag.getString("locationTag") : "";
        if (tag.contains("inventory")) {
            inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        } else if (tag.contains("Inventory")) {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
    }
}
