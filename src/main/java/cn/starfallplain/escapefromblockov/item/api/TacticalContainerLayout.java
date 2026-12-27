package cn.starfallplain.escapefromblockov.item.api;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * Dynamic grid sizes for the tactical inventory containers.
 *
 * <p>Every {@link Kind} resolves its own columns, rows and slot count. No container inherits a
 * single fixed 9x3 player-inventory grid. Resolution order is stack custom data, item
 * registration, then the configurable default for the kind.</p>
 *
 * <p>An equipped stack can carry dimensions in {@code minecraft:custom_data} using the
 * {@link #DATA_KIND}, {@link #DATA_COLUMNS}, {@link #DATA_ROWS} and optional
 * {@link #DATA_SLOTS} keys. Example usage from a screen:</p>
 * <pre>{@code
 * TacticalContainerLayout.Tracker layout = TacticalContainerLayout.tracker(player);
 * TacticalContainerLayout.Snapshot snapshot = layout.snapshot();
 * int columns = snapshot.backpack().columns();
 * int rows = snapshot.backpack().rows();
 * }</pre>
 *
 * <p>This class describes target container geometry only. It does not allocate menu slots.
 * A screen that only reskins the vanilla {@code InventoryMenu} still owns 27 main slots plus
 * 9 hotbar slots, so it must map cells to real slots (and may clamp with
 * {@link Layout#usableSlots(int)}) instead of drawing extra interactive cells without a
 * matching server-side slot layout.</p>
 */
public final class TacticalContainerLayout {
    /** Custom-data keys used by container stacks. */
    public static final String DATA_KIND = "escapefromblockov:container_kind";
    public static final String DATA_COLUMNS = "escapefromblockov:container_columns";
    public static final String DATA_ROWS = "escapefromblockov:container_rows";
    public static final String DATA_SLOTS = "escapefromblockov:container_slots";

    private static final Grid DEFAULT_CHEST_RIG = Grid.of(4, 2);
    private static final Grid DEFAULT_BACKPACK = Grid.of(5, 4);
    private static final Grid DEFAULT_POCKETS = Grid.of(4, 1);
    private static final Grid DEFAULT_SPECIAL = Grid.of(2, 1);

    private static final EquipmentSlot[] EQUIPMENT_SCAN = {
            EquipmentSlot.CHEST, EquipmentSlot.OFFHAND, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.HEAD
    };

    private static final Map<Kind, Grid> DEFAULTS = new ConcurrentHashMap<>();
    private static final Map<Item, Registration> REGISTRATIONS = new ConcurrentHashMap<>();
    private static final AtomicLong CONFIG_VERSION = new AtomicLong();

    static {
        DEFAULTS.put(Kind.CHEST_RIG, DEFAULT_CHEST_RIG);
        DEFAULTS.put(Kind.BACKPACK, DEFAULT_BACKPACK);
        DEFAULTS.put(Kind.POCKETS, DEFAULT_POCKETS);
        DEFAULTS.put(Kind.SPECIAL, DEFAULT_SPECIAL);
    }

    private TacticalContainerLayout() {}

    public enum Kind {
        CHEST_RIG("chest_rig"),
        BACKPACK("backpack"),
        POCKETS("pockets"),
        SPECIAL("special");

        private final String id;

        Kind(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        public static @Nullable Kind byId(String id) {
            for (Kind kind : values()) {
                if (kind.id.equals(id)) return kind;
            }
            return null;
        }
    }

    /** Rectangular grid of slots. {@code slots} may differ from columns * rows for irregular gear. */
    public record Grid(int columns, int rows, int slots) {
        public static final int MAX_COLUMNS = 16;
        public static final int MAX_ROWS = 16;
        public static final int MAX_SLOTS = 512;

        public Grid {
            if (columns < 1 || columns > MAX_COLUMNS) {
                throw new IllegalArgumentException("columns must be in 1.." + MAX_COLUMNS + ": " + columns);
            }
            if (rows < 1 || rows > MAX_ROWS) {
                throw new IllegalArgumentException("rows must be in 1.." + MAX_ROWS + ": " + rows);
            }
            if (slots < 1 || slots > MAX_SLOTS) {
                throw new IllegalArgumentException("slots must be in 1.." + MAX_SLOTS + ": " + slots);
            }
        }

        public static Grid of(int columns, int rows) {
            if (columns < 1 || columns > MAX_COLUMNS) {
                throw new IllegalArgumentException("columns must be in 1.." + MAX_COLUMNS + ": " + columns);
            }
            if (rows < 1 || rows > MAX_ROWS) {
                throw new IllegalArgumentException("rows must be in 1.." + MAX_ROWS + ": " + rows);
            }
            return new Grid(columns, rows, columns * rows);
        }

        public boolean rectangular() {
            return slots == columns * rows;
        }
    }

    public record Layout(Kind kind, Grid grid, boolean usingDefault) {
        public Layout {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(grid, "grid");
        }

        public int columns() {
            return grid.columns();
        }

        public int rows() {
            return grid.rows();
        }

        public int slots() {
            return grid.slots();
        }

        /** Number of grid cells that can be backed by the given count of real menu slots. */
        public int usableSlots(int availableSlots) {
            return Math.max(0, Math.min(grid.slots(), availableSlots));
        }
    }

    public record Snapshot(Layout chestRig, Layout backpack, Layout pockets, Layout special) {
        public Snapshot {
            requireKind(chestRig, Kind.CHEST_RIG);
            requireKind(backpack, Kind.BACKPACK);
            requireKind(pockets, Kind.POCKETS);
            requireKind(special, Kind.SPECIAL);
        }

        public Layout get(Kind kind) {
            return switch (Objects.requireNonNull(kind, "kind")) {
                case CHEST_RIG -> chestRig;
                case BACKPACK -> backpack;
                case POCKETS -> pockets;
                case SPECIAL -> special;
            };
        }

        public List<Layout> all() {
            return List.of(chestRig, backpack, pockets, special);
        }

        public int totalSlots() {
            return chestRig.slots() + backpack.slots() + pockets.slots() + special.slots();
        }

        private static void requireKind(Layout layout, Kind expected) {
            Objects.requireNonNull(layout, expected.id());
            if (layout.kind() != expected) {
                throw new IllegalArgumentException("Expected " + expected + " but was " + layout.kind());
            }
        }
    }

    /** Resolves the equipped stack for one container kind. May return {@link ItemStack#EMPTY}. */
    @FunctionalInterface
    public interface EquipmentSource {
        ItemStack equipmentFor(Kind kind, Player player);
    }

    /**
     * Creates a tracker that caches the layout behind the player's equipment and rebuilds it
     * whenever an equipped stack or the registered configuration changes.
     */
    public static Tracker tracker(Player player) {
        return new Tracker(player, TacticalContainerLayout::equipmentFromPlayer);
    }

    public static Tracker tracker(Player player, EquipmentSource source) {
        return new Tracker(player, source);
    }

    public static Snapshot snapshot(Player player) {
        return snapshot(player, TacticalContainerLayout::equipmentFromPlayer);
    }

    public static Snapshot snapshot(Player player, EquipmentSource source) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        Kind[] kinds = Kind.values();
        ItemStack[] equipment = new ItemStack[kinds.length];
        for (int i = 0; i < kinds.length; i++) {
            equipment[i] = safeStack(source.equipmentFor(kinds[i], player));
        }
        return buildSnapshot(equipment);
    }

    public static Layout layout(Kind kind, Player player) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(player, "player");
        return resolve(kind, equipmentFromPlayer(kind, player));
    }

    public static Layout layout(Kind kind, ItemStack equippedStack) {
        Objects.requireNonNull(kind, "kind");
        return resolve(kind, safeStack(equippedStack));
    }

    public static Grid defaultGrid(Kind kind) {
        return DEFAULTS.get(Objects.requireNonNull(kind, "kind"));
    }

    public static int defaultCapacity(Kind kind) {
        return defaultGrid(kind).slots();
    }

    /** Registers a gear item for one container kind. Re-registering replaces the previous entry. */
    public static void register(Item item, Kind kind, int columns, int rows) {
        register(item, kind, Grid.of(columns, rows));
    }

    public static void register(Item item, Kind kind, Grid grid) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(grid, "grid");
        REGISTRATIONS.put(item, new Registration(kind, grid));
        CONFIG_VERSION.incrementAndGet();
    }

    public static void unregister(Item item) {
        if (REGISTRATIONS.remove(Objects.requireNonNull(item, "item")) != null) {
            CONFIG_VERSION.incrementAndGet();
        }
    }

    public static void clearRegistrations() {
        if (!REGISTRATIONS.isEmpty()) {
            REGISTRATIONS.clear();
            CONFIG_VERSION.incrementAndGet();
        }
    }

    public static void setDefault(Kind kind, int columns, int rows) {
        setDefault(kind, Grid.of(columns, rows));
    }

    public static void setDefault(Kind kind, Grid grid) {
        DEFAULTS.put(Objects.requireNonNull(kind, "kind"), Objects.requireNonNull(grid, "grid"));
        CONFIG_VERSION.incrementAndGet();
    }

    public static void resetDefaults() {
        DEFAULTS.put(Kind.CHEST_RIG, DEFAULT_CHEST_RIG);
        DEFAULTS.put(Kind.BACKPACK, DEFAULT_BACKPACK);
        DEFAULTS.put(Kind.POCKETS, DEFAULT_POCKETS);
        DEFAULTS.put(Kind.SPECIAL, DEFAULT_SPECIAL);
        CONFIG_VERSION.incrementAndGet();
    }

    /**
     * Per-screen cache. Not thread-safe; keep one instance on the screen's render thread.
     * {@link #snapshot()} automatically re-reads equipment and recalculates after any change.
     */
    public static final class Tracker {
        private static final Kind[] KINDS = Kind.values();

        private final Player player;
        private final EquipmentSource source;
        private final ItemStack[] lastEquipment = new ItemStack[KINDS.length];
        private Snapshot cached;
        private long cachedConfigVersion = Long.MIN_VALUE;

        private Tracker(Player player, EquipmentSource source) {
            this.player = Objects.requireNonNull(player, "player");
            this.source = Objects.requireNonNull(source, "source");
            Arrays.fill(lastEquipment, ItemStack.EMPTY);
        }

        public Snapshot snapshot() {
            ItemStack[] current = new ItemStack[KINDS.length];
            boolean changed = cached == null || cachedConfigVersion != CONFIG_VERSION.get();
            for (int i = 0; i < KINDS.length; i++) {
                current[i] = copyStack(source.equipmentFor(KINDS[i], player));
                if (!changed && !sameStack(lastEquipment[i], current[i])) changed = true;
            }
            if (!changed) return cached;

            Snapshot next = buildSnapshot(current);
            cached = next;
            cachedConfigVersion = CONFIG_VERSION.get();
            System.arraycopy(current, 0, lastEquipment, 0, current.length);
            return next;
        }

        /** Forces the next {@link #snapshot()} call to resolve every container again. */
        public void invalidate() {
            cached = null;
        }
    }

    private record Registration(Kind kind, Grid grid) {}

    private static Snapshot buildSnapshot(ItemStack[] equipment) {
        Kind[] kinds = Kind.values();
        Layout[] layouts = new Layout[kinds.length];
        for (int i = 0; i < kinds.length; i++) {
            layouts[i] = resolve(kinds[i], equipment[i]);
        }
        return new Snapshot(layouts[0], layouts[1], layouts[2], layouts[3]);
    }

    private static Layout resolve(Kind kind, ItemStack equipment) {
        ItemStack stack = safeStack(equipment);
        Registration registration = stack.isEmpty() ? null : REGISTRATIONS.get(stack.getItem());
        if (registration != null && registration.kind() != kind) registration = null;

        Grid base = registration != null ? registration.grid() : defaultGrid(kind);
        boolean usingDefault = registration == null;

        CompoundTag data = containerData(stack);
        if (data != null && dataMatchesKind(data, kind)) {
            boolean hasColumns = validInt(data, DATA_COLUMNS, Grid.MAX_COLUMNS);
            boolean hasRows = validInt(data, DATA_ROWS, Grid.MAX_ROWS);
            boolean hasSlots = validInt(data, DATA_SLOTS, Grid.MAX_SLOTS);
            if (hasColumns || hasRows || hasSlots) {
                int columns = hasColumns ? data.getInt(DATA_COLUMNS) : base.columns();
                int rows = hasRows ? data.getInt(DATA_ROWS) : base.rows();
                int slots;
                if (hasSlots) {
                    slots = data.getInt(DATA_SLOTS);
                } else if (hasColumns || hasRows) {
                    slots = columns * rows;
                } else {
                    slots = base.slots();
                }
                if (slots <= Grid.MAX_SLOTS) {
                    return new Layout(kind, new Grid(columns, rows, slots), false);
                }
            }
        }
        return new Layout(kind, base, usingDefault);
    }

    private static ItemStack equipmentFromPlayer(Kind kind, Player player) {
        for (EquipmentSlot slot : EQUIPMENT_SCAN) {
            ItemStack stack = player.getItemBySlot(slot);
            if (isMarkedFor(stack, kind)) return stack;
        }
        return switch (kind) {
            case CHEST_RIG -> player.getItemBySlot(EquipmentSlot.CHEST);
            case BACKPACK -> player.getItemBySlot(EquipmentSlot.OFFHAND);
            case SPECIAL -> player.getItemBySlot(EquipmentSlot.HEAD);
            case POCKETS -> ItemStack.EMPTY;
        };
    }

    private static boolean isMarkedFor(ItemStack stack, Kind kind) {
        if (stack == null || stack.isEmpty()) return false;
        Registration registration = REGISTRATIONS.get(stack.getItem());
        if (registration != null && registration.kind() == kind) return true;
        CompoundTag data = containerData(stack);
        return data != null && data.contains(DATA_KIND, Tag.TAG_STRING)
                && kind.id().equals(data.getString(DATA_KIND));
    }

    private static boolean dataMatchesKind(CompoundTag data, Kind kind) {
        if (!data.contains(DATA_KIND, Tag.TAG_STRING)) return true;
        return kind.id().equals(data.getString(DATA_KIND));
    }

    private static boolean validInt(CompoundTag data, String key, int max) {
        if (!data.contains(key, Tag.TAG_INT)) return false;
        int value = data.getInt(key);
        return value >= 1 && value <= max;
    }

    private static @Nullable CompoundTag containerData(ItemStack stack) {
        if (stack.isEmpty()) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null || data.isEmpty() ? null : data.copyTag();
    }

    private static ItemStack safeStack(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    private static ItemStack copyStack(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
    }

    private static boolean sameStack(ItemStack first, ItemStack second) {
        if (first.isEmpty() || second.isEmpty()) return first.isEmpty() && second.isEmpty();
        return ItemStack.isSameItemSameComponents(first, second);
    }
}
