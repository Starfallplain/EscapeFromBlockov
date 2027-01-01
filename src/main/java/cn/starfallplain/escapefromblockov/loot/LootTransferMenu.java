package cn.starfallplain.escapefromblockov.loot;

import cn.starfallplain.escapefromblockov.LootCrateBlockEntity;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative per-item loot transfer menu. Items remain hidden until the shared reveal
 * mask marks them, and only a revealed slot can be removed from the container.
 */
public final class LootTransferMenu extends AbstractContainerMenu {
    public static final int LOOT_COLUMNS = 9;
    public static final int LOOT_ROWS = 3;
    public static final int LOOT_SLOT_COUNT = LOOT_COLUMNS * LOOT_ROWS;
    public static final int PLAYER_INVENTORY_START = LOOT_SLOT_COUNT;
    public static final int HOTBAR_START = PLAYER_INVENTORY_START + 27;

    private final BlockPos pos;
    private final boolean clientSide;
    private final LootCrateBlockEntity crate;
    private final int[] reveal = new int[LOOT_SLOT_COUNT];
    private final ContainerData revealData = new ContainerData() {
        @Override
        public int get(int index) {
            return clientSide ? reveal[index] : (crate != null && crate.isRevealed(index) ? 1 : 0);
        }

        @Override
        public void set(int index, int value) {
            reveal[index] = value;
        }

        @Override
        public int getCount() {
            return LOOT_SLOT_COUNT;
        }
    };

    public LootTransferMenu(int id, Inventory inventory, BlockPos pos) {
        super(TacticalInventoryMenus.LOOT_TRANSFER.get(), id);
        this.pos = pos;
        this.clientSide = inventory.player.level().isClientSide;
        this.crate = clientSide ? null
                : inventory.player.level().getBlockEntity(pos) instanceof LootCrateBlockEntity found
                ? found : null;
        Container loot = clientSide
                ? new SimpleContainer(LOOT_SLOT_COUNT)
                : new RevealContainer(crate, inventory.player instanceof ServerPlayer serverPlayer
                ? serverPlayer : null);
        for (int i = 0; i < LOOT_SLOT_COUNT; i++) {
            addSlot(new RevealSlot(loot, i, 9 + (i % LOOT_COLUMNS) * 18,
                    18 + (i / LOOT_COLUMNS) * 18, this));
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + column + row * 9,
                        9 + column * 18, 94 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 9 + column * 18, 152));
        }
        addDataSlots(revealData);
    }

    public static boolean open(ServerPlayer player, LootCrateBlockEntity crate) {
        if (crate == null || crate.getLevel() == null || crate.getLevel().isClientSide) return false;
        if (player.containerMenu instanceof LootTransferMenu menu && menu.pos.equals(crate.getBlockPos())) return true;
        return player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new LootTransferMenu(id, inventory, crate.getBlockPos()),
                Component.literal("搜刮"))).isPresent();
    }

    public boolean isRevealed(int slot) {
        if (slot < 0 || slot >= LOOT_SLOT_COUNT) return false;
        return clientSide ? reveal[slot] != 0 : crate != null && crate.isRevealed(slot);
    }

    public int revealedCount() {
        int count = 0;
        for (int i = 0; i < LOOT_SLOT_COUNT; i++) if (isRevealed(i)) count++;
        return count;
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot >= 0 && slot < LOOT_SLOT_COUNT && !isRevealed(slot)) return;
        super.clicked(slot, button, type, player);
    }

    @Override
    public boolean stillValid(Player player) {
        if (clientSide) return true;
        return crate != null && player instanceof ServerPlayer serverPlayer
                && crate.getLevel() == serverPlayer.level()
                && crate.getLevel().getBlockEntity(pos) == crate;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack before = slot.getItem().copy();
        ItemStack moving = before.copy();
        boolean moved;
        if (index < LOOT_SLOT_COUNT) {
            moved = moveItemStackTo(moving, PLAYER_INVENTORY_START, HOTBAR_START + 9, false);
        } else {
            moved = false;
        }
        if (!moved) return ItemStack.EMPTY;
        if (moving.isEmpty()) slot.setByPlayer(ItemStack.EMPTY, before);
        else slot.setByPlayer(moving.copy(), before);
        slot.onTake(player, moving);
        return before;
    }

    private static final class RevealSlot extends Slot {
        private final LootTransferMenu menu;
        private final int lootIndex;

        private RevealSlot(Container container, int index, int x, int y, LootTransferMenu menu) {
            super(container, index, x, y);
            this.menu = menu;
            this.lootIndex = index;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return menu.isRevealed(lootIndex);
        }

        @Override
        public ItemStack getItem() {
            if (menu.clientSide && !menu.isRevealed(lootIndex)) return ItemStack.EMPTY;
            return super.getItem();
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            super.onTake(player, stack);
            menu.broadcastChanges();
        }
    }

    private static final class RevealContainer implements Container {
        private final LootCrateBlockEntity crate;
        private final ServerPlayer looter;
        private final SimpleContainer fallback = new SimpleContainer(LOOT_SLOT_COUNT);

        private RevealContainer(LootCrateBlockEntity crate, ServerPlayer looter) {
            this.crate = crate;
            this.looter = looter;
        }

        @Override public int getContainerSize() { return LOOT_SLOT_COUNT; }
        @Override public boolean isEmpty() { return crate == null ? fallback.isEmpty() : crate.isEmpty(); }
        @Override public ItemStack getItem(int slot) {
            return crate == null ? fallback.getItem(slot) : crate.inventory.getStackInSlot(slot);
        }
        @Override public ItemStack removeItem(int slot, int amount) {
            return crate == null ? fallback.removeItem(slot, amount) : crate.extractRevealed(looter, slot, amount);
        }
        @Override public ItemStack removeItemNoUpdate(int slot) {
            return crate == null ? fallback.removeItemNoUpdate(slot) : crate.extractRevealed(looter, slot, 64);
        }
        @Override public void setItem(int slot, ItemStack stack) {
            if (crate == null) fallback.setItem(slot, stack);
            else {
                crate.inventory.setStackInSlot(slot, stack);
                crate.setChanged();
            }
        }
        @Override public void setChanged() {
            if (crate == null) fallback.setChanged();
            else crate.setChanged();
        }
        @Override public boolean stillValid(Player player) { return crate != null || fallback.stillValid(player); }
        @Override public void clearContent() {
            if (crate == null) fallback.clearContent();
            else crate.clearInventory();
        }
    }
}
