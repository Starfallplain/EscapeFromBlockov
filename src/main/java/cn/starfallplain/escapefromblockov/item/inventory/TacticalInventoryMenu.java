package cn.starfallplain.escapefromblockov.item.inventory;

import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Authoritative survival inventory with real tactical equipment and container slots.
 *
 * <p>Slot indexes are stable for the lifetime of a session. Every grid reserves the maximum
 * supported number of slot objects so equipping gear never changes menu indexes. Slots beyond
 * the equipped capacity are inactive, cannot accept an item, and must not be drawn by a screen.
 * Shift-click, drag splitting, merging, number-key swaps, and right-click splitting all execute
 * through vanilla {@link AbstractContainerMenu} click handling and the predicates installed by
 * this menu.</p>
 */
public class TacticalInventoryMenu extends AbstractContainerMenu {
    public static final int EQUIPMENT_START = 0;
    public static final int EQUIPMENT_COUNT = 11;

    public static final int HEAD_SLOT = 0;
    public static final int CHEST_ARMOR_SLOT = 1;
    public static final int LEGS_SLOT = 2;
    public static final int FEET_SLOT = 3;
    public static final int CHEST_RIG_GEAR_SLOT = 4;
    public static final int BACKPACK_GEAR_SLOT = 5;
    public static final int SPECIAL_GEAR_SLOT = 6;
    public static final int FACE_MASK_SLOT = 7;
    public static final int HEADSET_SLOT = 8;
    public static final int PRIMARY_WEAPON_SLOT = 9;
    public static final int SECONDARY_WEAPON_SLOT = 10;

    public static final int CONTAINER_MAX_SLOTS = TacticalInventoryData.MAX_CONTAINER_SLOTS;
    public static final int CHEST_RIG_START = EQUIPMENT_START + EQUIPMENT_COUNT;
    public static final int POCKETS_START = CHEST_RIG_START + CONTAINER_MAX_SLOTS;
    public static final int BACKPACK_START = POCKETS_START + CONTAINER_MAX_SLOTS;
    public static final int SPECIAL_START = BACKPACK_START + CONTAINER_MAX_SLOTS;
    public static final int CONTAINER_SLOT_END = SPECIAL_START + CONTAINER_MAX_SLOTS;

    /** Vanilla player main-inventory indexes 9..35. */
    public static final int MAIN_INVENTORY_START = CONTAINER_SLOT_END;
    public static final int MAIN_INVENTORY_COUNT = 27;
    public static final int MAIN_INVENTORY_END = MAIN_INVENTORY_START + MAIN_INVENTORY_COUNT;

    /** Vanilla hotbar inventory indexes 0..8. */
    public static final int HOTBAR_START = MAIN_INVENTORY_END;
    public static final int HOTBAR_COUNT = 9;
    public static final int HOTBAR_END = HOTBAR_START + HOTBAR_COUNT;
    public static final int SLOT_COUNT = HOTBAR_END;

    private static final int LAYOUT_VALUE_COUNT = 3;
    private static final int CAPACITY_OFFSET = 0;
    private static final int COLUMNS_OFFSET = 1;
    private static final int ROWS_OFFSET = 2;
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private final Inventory playerInventory;
    private final boolean clientSide;
    @Nullable
    private final TacticalInventoryData data;
    private final int[] layoutData = new int[TacticalContainerLayout.Kind.values().length * LAYOUT_VALUE_COUNT];
    private final ContainerData synchronizedLayoutData = new ContainerData() {
        @Override
        public int get(int index) {
            return layoutData[index];
        }

        @Override
        public void set(int index, int value) {
            layoutData[index] = value;
        }

        @Override
        public int getCount() {
            return layoutData.length;
        }
    };

    public TacticalInventoryMenu(int containerId, Inventory playerInventory) {
        this(TacticalInventoryMenus.TACTICAL_INVENTORY.get(), containerId, playerInventory);
    }

    protected TacticalInventoryMenu(MenuType<?> type, int containerId, Inventory playerInventory) {
        super(type, containerId);
        this.playerInventory = playerInventory;
        Player player = playerInventory.player;
        this.clientSide = player.level().isClientSide;
        this.data = clientSide ? null : TacticalInventoryAttachments.get(player);

        addArmorSlots(player);
        addGearSlot(TacticalGearSlot.CHEST_RIG, CHEST_RIG_GEAR_SLOT);
        addGearSlot(TacticalGearSlot.BACKPACK, BACKPACK_GEAR_SLOT);
        addGearSlot(TacticalGearSlot.SPECIAL, SPECIAL_GEAR_SLOT);
        addGearSlot(TacticalGearSlot.FACE_MASK, FACE_MASK_SLOT);
        addGearSlot(TacticalGearSlot.HEADSET, HEADSET_SLOT);
        addGearSlot(TacticalGearSlot.PRIMARY_WEAPON, PRIMARY_WEAPON_SLOT);
        addGearSlot(TacticalGearSlot.SECONDARY_WEAPON, SECONDARY_WEAPON_SLOT);

        addStorageSlots(TacticalContainerLayout.Kind.CHEST_RIG, CHEST_RIG_START);
        addStorageSlots(TacticalContainerLayout.Kind.POCKETS, POCKETS_START);
        addStorageSlots(TacticalContainerLayout.Kind.BACKPACK, BACKPACK_START);
        addStorageSlots(TacticalContainerLayout.Kind.SPECIAL, SPECIAL_START);
        addPlayerInventorySlots();

        refreshLayoutData();
        addDataSlots(synchronizedLayoutData);
        if (slots.size() != SLOT_COUNT) {
            throw new IllegalStateException("Tactical menu slot contract mismatch: " + slots.size());
        }
    }

    /**
     * Opens the authoritative menu on the server. Repeated requests while this menu is already
     * active are treated as a no-op so a client cannot force repeated re-synchronisation.
     */
    public static boolean open(ServerPlayer player) {
        if (player.isDeadOrDying() || player.isSpectator()) return false;
        if (player.containerMenu.getClass() == TacticalInventoryMenu.class) return true;
        return player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, ignored) -> new TacticalInventoryMenu(containerId, inventory),
                Component.translatable("container.crafting"))).isPresent();
    }

    /** Returns the authoritative menu index for one cell in a container. */
    public static int slotIndex(TacticalContainerLayout.Kind kind, int cell) {
        if (cell < 0 || cell >= CONTAINER_MAX_SLOTS) return -1;
        return firstSlot(kind) + cell;
    }

    public static int firstSlot(TacticalContainerLayout.Kind kind) {
        return switch (kind) {
            case CHEST_RIG -> CHEST_RIG_START;
            case POCKETS -> POCKETS_START;
            case BACKPACK -> BACKPACK_START;
            case SPECIAL -> SPECIAL_START;
        };
    }

    public static int gearSlot(TacticalGearSlot gear) {
        return switch (gear) {
            case CHEST_RIG -> CHEST_RIG_GEAR_SLOT;
            case BACKPACK -> BACKPACK_GEAR_SLOT;
            case SPECIAL -> SPECIAL_GEAR_SLOT;
            case FACE_MASK -> FACE_MASK_SLOT;
            case HEADSET -> HEADSET_SLOT;
            case PRIMARY_WEAPON -> PRIMARY_WEAPON_SLOT;
            case SECONDARY_WEAPON -> SECONDARY_WEAPON_SLOT;
        };
    }

    public int getContainerCapacity(TacticalContainerLayout.Kind kind) {
        return layoutValue(kind, CAPACITY_OFFSET);
    }

    public int getContainerColumns(TacticalContainerLayout.Kind kind) {
        return layoutValue(kind, COLUMNS_OFFSET);
    }

    public int getContainerRows(TacticalContainerLayout.Kind kind) {
        return layoutValue(kind, ROWS_OFFSET);
    }

    public boolean isContainerCellActive(TacticalContainerLayout.Kind kind, int cell) {
        return cell >= 0 && cell < getContainerCapacity(kind);
    }

    public int activeContainerEnd(TacticalContainerLayout.Kind kind) {
        return firstSlot(kind) + getContainerCapacity(kind);
    }

    public boolean isBaseSlot(int index) {
        return index >= EQUIPMENT_START && index < EQUIPMENT_START + EQUIPMENT_COUNT;
    }

    public boolean isContainerSlot(int index) {
        return index >= CHEST_RIG_START && index < MAIN_INVENTORY_START;
    }

    public boolean isPlayerStorageSlot(int index) {
        return index >= MAIN_INVENTORY_START && index < HOTBAR_END;
    }

    @Override
    public boolean stillValid(Player player) {
        return player == this.playerInventory.player && player.isAlive() && !player.isRemoved();
    }

    @Override
    public void broadcastChanges() {
        if (!clientSide) {
            refreshLayoutData();
        }
        super.broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;

        ItemStack original = slot.getItem();
        ItemStack report = original.copy();
        ItemStack moving = original.copy();
        if (index < MAIN_INVENTORY_START) {
            if (!moveToPlayerStorage(moving)) return ItemStack.EMPTY;
        } else {
            if (!moveToEquipment(moving) && !moveToContainers(moving)
                    && !moveBetweenPlayerSections(moving, index)) {
                return ItemStack.EMPTY;
            }
        }

        if (moving.getCount() == original.getCount()) return ItemStack.EMPTY;
        if (moving.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY, original);
        } else {
            slot.setByPlayer(moving.copy(), original);
        }
        slot.onTake(player, moving);
        return report;
    }

    private void addArmorSlots(Player player) {
        for (int i = 0; i < ARMOR_SLOTS.length; i++) {
            EquipmentSlot equipmentSlot = ARMOR_SLOTS[i];
            addSlot(new VanillaArmorSlot(new PlayerEquipmentContainer(player, equipmentSlot), equipmentSlot, i, 0, 0));
        }
    }

    private void addGearSlot(TacticalGearSlot gear, int menuIndex) {
        Container container = clientSide ? new ClientGearContainer() : new DataGearContainer(data, gear);
        addSlot(new GearSlot(container, gear, menuIndex, 0, 0));
    }

    private void addStorageSlots(TacticalContainerLayout.Kind kind, int startIndex) {
        Container container = clientSide
                ? new ClientStorageContainer(CONTAINER_MAX_SLOTS)
                : new DataStorageContainer(data, kind, this::markPlayerChanged);
        for (int i = 0; i < CONTAINER_MAX_SLOTS; i++) {
            addSlot(new StorageSlot(container, kind, i, startIndex + i, 0, 0));
        }
    }

    private void addPlayerInventorySlots() {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                int inventoryIndex = 9 + column + row * 9;
                addSlot(new Slot(playerInventory, inventoryIndex, column, row));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(playerInventory, column, column, 0));
        }
    }

    private boolean moveToPlayerStorage(ItemStack stack) {
        return moveItemStackTo(stack, MAIN_INVENTORY_START, HOTBAR_END, false);
    }

    private boolean moveToEquipment(ItemStack stack) {
        int armorTarget = armorTargetFor(stack);
        if (armorTarget >= 0 && slots.get(armorTarget).mayPlace(stack)) {
            return moveItemStackTo(stack, armorTarget, armorTarget + 1, false);
        }
        for (TacticalGearSlot gear : TacticalGearSlot.values()) {
            int target = gearSlot(gear);
            if (slots.get(target).mayPlace(stack)
                    && moveItemStackTo(stack, target, target + 1, false)) return true;
        }
        return false;
    }

    private int armorTargetFor(ItemStack stack) {
        for (int i = 0; i < ARMOR_SLOTS.length; i++) {
            if (stack.canEquip(ARMOR_SLOTS[i], playerInventory.player)) return i;
        }
        return -1;
    }

    private boolean moveToContainers(ItemStack stack) {
        TacticalContainerLayout.Kind[] order = {
                TacticalContainerLayout.Kind.POCKETS,
                TacticalContainerLayout.Kind.CHEST_RIG,
                TacticalContainerLayout.Kind.BACKPACK,
                TacticalContainerLayout.Kind.SPECIAL
        };
        for (TacticalContainerLayout.Kind kind : order) {
            int start = firstSlot(kind);
            int end = activeContainerEnd(kind);
            if (start < end && moveItemStackTo(stack, start, end, false)) return true;
        }
        return false;
    }

    private boolean moveBetweenPlayerSections(ItemStack stack, int sourceIndex) {
        if (sourceIndex < MAIN_INVENTORY_END) {
            return moveItemStackTo(stack, HOTBAR_START, HOTBAR_END, false);
        }
        return moveItemStackTo(stack, MAIN_INVENTORY_START, MAIN_INVENTORY_END, false);
    }

    private void refreshLayoutData() {
        if (clientSide) return;
        evacuateOverflow();
        for (TacticalContainerLayout.Kind kind : TacticalContainerLayout.Kind.values()) {
            TacticalContainerLayout.Layout layout = resolveLayout(kind);
            int capacity = layout == null ? 0 : layout.slots();
            int columns = layout == null ? 0 : layout.columns();
            int rows = layout == null ? 0 : layout.rows();
            int base = kind.ordinal() * LAYOUT_VALUE_COUNT;
            layoutData[base + CAPACITY_OFFSET] = capacity;
            layoutData[base + COLUMNS_OFFSET] = columns;
            layoutData[base + ROWS_OFFSET] = rows;
        }
    }

    @Nullable
    private TacticalContainerLayout.Layout resolveLayout(TacticalContainerLayout.Kind kind) {
        if (kind == TacticalContainerLayout.Kind.POCKETS) {
            return TacticalContainerLayout.layout(kind, ItemStack.EMPTY);
        }
        if (data == null) return null;
        TacticalGearSlot gear = gearFor(kind);
        ItemStack equipped = data.getGear(gear);
        if (!TacticalEquipmentRules.accepts(gear, equipped)) return null;
        return TacticalContainerLayout.layout(kind, equipped);
    }

    private static TacticalGearSlot gearFor(TacticalContainerLayout.Kind kind) {
        return switch (kind) {
            case CHEST_RIG -> TacticalGearSlot.CHEST_RIG;
            case BACKPACK -> TacticalGearSlot.BACKPACK;
            case POCKETS -> throw new IllegalArgumentException("Pockets have no equipment slot");
            case SPECIAL -> TacticalGearSlot.SPECIAL;
        };
    }

    private void evacuateOverflow() {
        if (data == null) return;
        for (TacticalContainerLayout.Kind kind : TacticalContainerLayout.Kind.values()) {
            TacticalContainerLayout.Layout layout = resolveLayout(kind);
            int capacity = layout == null ? 0 : layout.slots();
            for (int i = capacity; i < CONTAINER_MAX_SLOTS; i++) {
                ItemStack overflow = data.getContainer(kind, i);
                if (overflow.isEmpty()) continue;
                data.setContainer(kind, i, ItemStack.EMPTY);
                playerInventory.placeItemBackInInventory(overflow.copy(), false);
            }
        }
    }

    private void evacuateContainer(TacticalGearSlot gear) {
        if (data == null || gear == TacticalGearSlot.PRIMARY_WEAPON
                || gear == TacticalGearSlot.SECONDARY_WEAPON) return;
        TacticalContainerLayout.Kind kind = switch (gear) {
            case CHEST_RIG -> TacticalContainerLayout.Kind.CHEST_RIG;
            case BACKPACK -> TacticalContainerLayout.Kind.BACKPACK;
            case SPECIAL -> TacticalContainerLayout.Kind.SPECIAL;
            default -> throw new IllegalStateException("Unexpected container gear: " + gear);
        };
        for (int i = 0; i < CONTAINER_MAX_SLOTS; i++) {
            ItemStack stack = data.getContainer(kind, i);
            if (stack.isEmpty()) continue;
            data.setContainer(kind, i, ItemStack.EMPTY);
            playerInventory.placeItemBackInInventory(stack.copy(), false);
        }
    }

    private boolean sameAsOtherWeaponSlot(TacticalGearSlot gear, ItemStack stack) {
        if (data == null) return false;
        TacticalGearSlot other = switch (gear) {
            case PRIMARY_WEAPON -> TacticalGearSlot.SECONDARY_WEAPON;
            case SECONDARY_WEAPON -> TacticalGearSlot.PRIMARY_WEAPON;
            default -> null;
        };
        if (other == null) return false;
        ItemStack existing = data.getGear(other);
        return !existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, stack);
    }

    private int layoutValue(TacticalContainerLayout.Kind kind, int offset) {
        int index = kind.ordinal() * LAYOUT_VALUE_COUNT + offset;
        return index >= 0 && index < layoutData.length ? layoutData[index] : 0;
    }

    private void markPlayerChanged() {
        playerInventory.setChanged();
    }

    private final class VanillaArmorSlot extends Slot {
        private final EquipmentSlot equipmentSlot;

        private VanillaArmorSlot(Container container, EquipmentSlot equipmentSlot, int slot, int x, int y) {
            super(container, 0, x, y);
            this.equipmentSlot = equipmentSlot;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.canEquip(equipmentSlot, playerInventory.player);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    private final class GearSlot extends Slot {
        private final TacticalGearSlot gear;

        private GearSlot(Container container, TacticalGearSlot gear, int slot, int x, int y) {
            super(container, 0, x, y);
            this.gear = gear;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return TacticalEquipmentRules.accepts(gear, stack) && !sameAsOtherWeaponSlot(gear, stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            super.onTake(player, stack);
            if (!clientSide) evacuateContainer(gear);
        }
    }

    private final class StorageSlot extends Slot {
        private final TacticalContainerLayout.Kind kind;
        private final int cell;

        private StorageSlot(Container container, TacticalContainerLayout.Kind kind, int cell,
                            int menuIndex, int x, int y) {
            super(container, cell, x, y);
            this.kind = kind;
            this.cell = cell;
        }

        @Override
        public boolean isActive() {
            return isContainerCellActive(kind, cell);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isContainerCellActive(kind, cell) && !stack.isEmpty();
        }

        @Override
        public boolean mayPickup(Player player) {
            return isContainerCellActive(kind, cell) && super.mayPickup(player);
        }
    }

    private static final class PlayerEquipmentContainer implements Container {
        private final Player player;
        private final EquipmentSlot equipmentSlot;

        private PlayerEquipmentContainer(Player player, EquipmentSlot equipmentSlot) {
            this.player = player;
            this.equipmentSlot = equipmentSlot;
        }

        @Override
        public int getContainerSize() {
            return 1;
        }

        @Override
        public boolean isEmpty() {
            return player.getItemBySlot(equipmentSlot).isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return player.getItemBySlot(equipmentSlot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack current = getItem(slot);
            if (current.isEmpty()) return ItemStack.EMPTY;
            ItemStack removed = current.split(amount);
            if (current.isEmpty()) setItem(slot, ItemStack.EMPTY);
            setChanged();
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack current = getItem(slot);
            setItem(slot, ItemStack.EMPTY);
            return current;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            player.setItemSlot(equipmentSlot, stack);
        }

        @Override
        public void setChanged() {
            player.getInventory().setChanged();
        }

        @Override
        public void clearContent() {
            setItem(0, ItemStack.EMPTY);
        }

        @Override
        public boolean stillValid(Player player) {
            return player == this.player;
        }
    }

    private final class DataGearContainer implements Container {
        private final TacticalInventoryData data;
        private final TacticalGearSlot gear;

        private DataGearContainer(TacticalInventoryData data, TacticalGearSlot gear) {
            this.data = data;
            this.gear = gear;
        }

        @Override
        public int getContainerSize() {
            return 1;
        }

        @Override
        public boolean isEmpty() {
            return data.getGear(gear).isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return data.getGear(gear);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack current = data.getGear(gear);
            if (current.isEmpty()) return ItemStack.EMPTY;
            ItemStack removed = current.split(amount);
            if (current.isEmpty()) data.setGear(gear, ItemStack.EMPTY);
            markPlayerChanged();
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack current = data.getGear(gear);
            data.setGear(gear, ItemStack.EMPTY);
            return current;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            data.setGear(gear, stack);
        }

        @Override
        public void setChanged() {
            markPlayerChanged();
        }

        @Override
        public void clearContent() {
            data.setGear(gear, ItemStack.EMPTY);
            markPlayerChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return player == playerInventory.player;
        }
    }

    private final class DataStorageContainer implements Container {
        private final TacticalInventoryData data;
        private final TacticalContainerLayout.Kind kind;
        private final Runnable changed;

        private DataStorageContainer(TacticalInventoryData data, TacticalContainerLayout.Kind kind,
                                     Runnable changed) {
            this.data = data;
            this.kind = kind;
            this.changed = changed;
        }

        @Override
        public int getContainerSize() {
            return CONTAINER_MAX_SLOTS;
        }

        @Override
        public boolean isEmpty() {
            for (int i = 0; i < CONTAINER_MAX_SLOTS; i++) {
                if (!data.getContainer(kind, i).isEmpty()) return false;
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return data.getContainer(kind, slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack current = data.getContainer(kind, slot);
            if (current.isEmpty()) return ItemStack.EMPTY;
            ItemStack removed = current.split(amount);
            if (current.isEmpty()) data.setContainer(kind, slot, ItemStack.EMPTY);
            changed.run();
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack current = data.getContainer(kind, slot);
            data.setContainer(kind, slot, ItemStack.EMPTY);
            return current;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            data.setContainer(kind, slot, stack);
        }

        @Override
        public void setChanged() {
            changed.run();
        }

        @Override
        public void clearContent() {
            for (int i = 0; i < CONTAINER_MAX_SLOTS; i++) {
                data.setContainer(kind, i, ItemStack.EMPTY);
            }
            changed.run();
        }

        @Override
        public boolean stillValid(Player player) {
            return player == playerInventory.player;
        }
    }

    private static final class ClientGearContainer extends net.minecraft.world.SimpleContainer {
        private ClientGearContainer() {
            super(1);
        }
    }

    private static final class ClientStorageContainer extends net.minecraft.world.SimpleContainer {
        private ClientStorageContainer(int size) {
            super(size);
        }
    }
}
