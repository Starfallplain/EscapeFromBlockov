package cn.starfallplain.escapefromblockov.item.inventory;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
import cn.starfallplain.escapefromblockov.raid.RaidManager;
import cn.starfallplain.escapefromblockov.warehouse.PendingDeliveryApi;
import cn.starfallplain.escapefromblockov.warehouse.PlayerStash;
import cn.starfallplain.escapefromblockov.warehouse.StashApi;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Named wear-slot presets stored with the player. A preset stores armor and tactical gear only;
 * applying it withdraws exact component matches from the stash and never duplicates items.
 */
public final class LoadoutPresets {
    public static final int MAX_PRESETS = 16;
    public static final int MAX_NAME_LENGTH = 24;
    private static final String KEY = EscapeFromBlockov.MODID + ":loadout_presets";
    private static final String ARMOR_PREFIX = "armor:";
    private static final String GEAR_PREFIX = "gear:";
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private LoadoutPresets() {}

    public enum Status {
        SUCCESS,
        ALREADY_EQUIPPED,
        MISSING_ITEMS,
        UNKNOWN_PRESET,
        INVALID_NAME,
        LIMIT_REACHED,
        LOCKED
    }

    public record ApplyResult(Status status, String preset, List<ItemStack> missing) {
        public boolean success() {
            return status == Status.SUCCESS || status == Status.ALREADY_EQUIPPED;
        }

        public String message() {
            return switch (status) {
                case SUCCESS -> "已从仓库装配配装「" + preset + "」";
                case ALREADY_EQUIPPED -> "配装「" + preset + "」已经穿戴完成";
                case MISSING_ITEMS -> "缺少：" + missingSummary(missing);
                case UNKNOWN_PRESET -> "找不到配装「" + preset + "」";
                case INVALID_NAME -> "配装名称需为 1–" + MAX_NAME_LENGTH + " 个字符";
                case LIMIT_REACHED -> "配装数量已达上限 " + MAX_PRESETS;
                case LOCKED -> "对局中不能更改配装";
            };
        }
    }

    public static List<String> names(Player player) {
        CompoundTag root = root(player);
        return root.getCompound("presets").getAllKeys().stream().sorted().toList();
    }

    public static Status save(ServerPlayer player, String rawName) {
        String name = normalize(rawName);
        if (name == null) return Status.INVALID_NAME;
        CompoundTag presets = root(player).getCompound("presets");
        if (!presets.contains(name) && presets.getAllKeys().size() >= MAX_PRESETS) {
            return Status.LIMIT_REACHED;
        }
        ListTag entries = new ListTag();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            addEntry(entries, ARMOR_PREFIX + slot.getName(), player.getItemBySlot(slot), player.server.registryAccess());
        }
        TacticalInventoryData data = TacticalInventoryAttachments.get(player);
        for (TacticalGearSlot slot : TacticalGearSlot.values()) {
            addEntry(entries, GEAR_PREFIX + slot.id(), data.getGear(slot), player.server.registryAccess());
        }
        CompoundTag preset = new CompoundTag();
        preset.put("entries", entries);
        presets.put(name, preset);
        CompoundTag root = root(player);
        root.put("presets", presets);
        return Status.SUCCESS;
    }

    public static boolean delete(Player player, String rawName) {
        String name = normalize(rawName);
        if (name == null) return false;
        CompoundTag root = root(player);
        CompoundTag presets = root.getCompound("presets");
        if (!presets.contains(name)) return false;
        presets.remove(name);
        root.put("presets", presets);
        return true;
    }

    public static ApplyResult apply(ServerPlayer player, String rawName) {
        String name = normalize(rawName);
        if (name == null) return new ApplyResult(Status.INVALID_NAME, rawName == null ? "" : rawName, List.of());
        if (RaidManager.inRaid(player)) {
            return new ApplyResult(Status.LOCKED, name, List.of());
        }
        CompoundTag presets = root(player).getCompound("presets");
        if (!presets.contains(name)) {
            return new ApplyResult(Status.UNKNOWN_PRESET, name, List.of());
        }

        Map<String, ItemStack> targets = readEntries(presets.getCompound(name), player);
        if (targets.isEmpty()) {
            return new ApplyResult(Status.ALREADY_EQUIPPED, name, List.of());
        }

        TacticalInventoryData data = TacticalInventoryAttachments.get(player);
        List<ItemStack> missing = findMissing(player, data, targets);
        if (!missing.isEmpty()) {
            return new ApplyResult(Status.MISSING_ITEMS, name, missing);
        }

        boolean changed = false;
        PlayerStash stash = StashApi.get(player);
        for (Map.Entry<String, ItemStack> entry : targets.entrySet()) {
            String key = entry.getKey();
            ItemStack desired = entry.getValue().copy();
            desired.setCount(1);
            if (sameAsEquipped(player, data, key, desired)) continue;

            if (stash.removeMatching(desired, 1) != 1) {
                return new ApplyResult(Status.MISSING_ITEMS, name, List.of(desired));
            }
            changed = true;
            ItemStack old = current(player, data, key);
            evacuateOldContainer(player, data, key);
            if (!old.isEmpty()) {
                PendingDeliveryApi.depositOrQueue(player, old.copy());
            }
            equip(player, data, key, desired);
        }
        evacuateOverflow(player, data);
        return new ApplyResult(changed ? Status.SUCCESS : Status.ALREADY_EQUIPPED, name, List.of());
    }

    private static List<ItemStack> findMissing(ServerPlayer player, TacticalInventoryData data,
                                               Map<String, ItemStack> targets) {
        PlayerStash stash = StashApi.get(player);
        List<ItemStack> temp = new ArrayList<>();
        for (int i = 0; i < stash.getSlots(); i++) {
            temp.add(stash.getSlot(i).copy());
        }
        List<ItemStack> missing = new ArrayList<>();
        Set<String> reported = new HashSet<>();
        for (Map.Entry<String, ItemStack> entry : targets.entrySet()) {
            ItemStack desired = entry.getValue().copy();
            desired.setCount(1);
            if (sameAsEquipped(player, data, entry.getKey(), desired)) continue;
            boolean found = false;
            for (int i = 0; i < temp.size(); i++) {
                ItemStack slot = temp.get(i);
                if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, desired) && slot.getCount() > 0) {
                    slot.shrink(1);
                    found = true;
                    break;
                }
            }
            if (!found && reported.add(desired.getDescriptionId())) {
                missing.add(desired);
            }
        }
        return missing;
    }

    private static boolean sameAsEquipped(ServerPlayer player, TacticalInventoryData data,
                                          String key, ItemStack desired) {
        ItemStack current = current(player, data, key);
        return !current.isEmpty() && ItemStack.isSameItemSameComponents(current, desired);
    }

    private static ItemStack current(ServerPlayer player, TacticalInventoryData data, String key) {
        if (key.startsWith(ARMOR_PREFIX)) {
            EquipmentSlot slot = armorSlot(key.substring(ARMOR_PREFIX.length()));
            return slot == null ? ItemStack.EMPTY : player.getItemBySlot(slot);
        }
        if (key.startsWith(GEAR_PREFIX)) {
            TacticalGearSlot slot = gearSlot(key.substring(GEAR_PREFIX.length()));
            return slot == null ? ItemStack.EMPTY : data.getGear(slot);
        }
        return ItemStack.EMPTY;
    }

    private static void equip(ServerPlayer player, TacticalInventoryData data, String key, ItemStack stack) {
        if (key.startsWith(ARMOR_PREFIX)) {
            EquipmentSlot slot = armorSlot(key.substring(ARMOR_PREFIX.length()));
            if (slot != null) player.setItemSlot(slot, stack.copy());
            return;
        }
        if (key.startsWith(GEAR_PREFIX)) {
            TacticalGearSlot slot = gearSlot(key.substring(GEAR_PREFIX.length()));
            if (slot != null) data.setGear(slot, stack.copy());
        }
    }

    private static void evacuateOldContainer(ServerPlayer player, TacticalInventoryData data, String key) {
        if (!key.startsWith(GEAR_PREFIX)) return;
        TacticalGearSlot gear = gearSlot(key.substring(GEAR_PREFIX.length()));
        if (gear == null) return;
        TacticalContainerLayout.Kind kind = switch (gear) {
            case CHEST_RIG -> TacticalContainerLayout.Kind.CHEST_RIG;
            case BACKPACK -> TacticalContainerLayout.Kind.BACKPACK;
            case SPECIAL -> TacticalContainerLayout.Kind.SPECIAL;
            default -> null;
        };
        if (kind == null) return;
        for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
            ItemStack stack = data.getContainer(kind, i);
            if (stack.isEmpty()) continue;
            data.setContainer(kind, i, ItemStack.EMPTY);
            PendingDeliveryApi.depositOrQueue(player, stack.copy());
        }
    }

    private static void evacuateOverflow(ServerPlayer player, TacticalInventoryData data) {
        for (TacticalContainerLayout.Kind kind : TacticalContainerLayout.Kind.values()) {
            int capacity;
            if (kind == TacticalContainerLayout.Kind.POCKETS) {
                capacity = TacticalContainerLayout.defaultCapacity(kind);
            } else {
                TacticalGearSlot gear = switch (kind) {
                    case CHEST_RIG -> TacticalGearSlot.CHEST_RIG;
                    case BACKPACK -> TacticalGearSlot.BACKPACK;
                    case SPECIAL -> TacticalGearSlot.SPECIAL;
                    case POCKETS -> throw new IllegalStateException();
                };
                ItemStack equipped = data.getGear(gear);
                capacity = TacticalEquipmentRules.accepts(gear, equipped)
                        ? TacticalContainerLayout.layout(kind, equipped).slots() : 0;
            }
            for (int i = capacity; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
                ItemStack overflow = data.getContainer(kind, i);
                if (overflow.isEmpty()) continue;
                data.setContainer(kind, i, ItemStack.EMPTY);
                PendingDeliveryApi.depositOrQueue(player, overflow.copy());
            }
        }
    }

    private static Map<String, ItemStack> readEntries(CompoundTag preset, ServerPlayer player) {
        Map<String, ItemStack> targets = new LinkedHashMap<>();
        ListTag entries = preset.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            String key = entry.getString("slot");
            ItemStack stack = ItemStack.parseOptional(player.server.registryAccess(), entry.getCompound("stack"));
            if (!stack.isEmpty() && (key.startsWith(ARMOR_PREFIX) || key.startsWith(GEAR_PREFIX))) {
                targets.put(key, stack);
            }
        }
        return targets;
    }

    private static void addEntry(ListTag entries, String key, ItemStack stack, HolderLookup.Provider registries) {
        if (stack == null || stack.isEmpty()) return;
        CompoundTag entry = new CompoundTag();
        entry.putString("slot", key);
        // Preserve components, but wear presets always represent a single equipped item.
        ItemStack copy = stack.copy();
        copy.setCount(1);
        entry.put("stack", copy.save(registries));
        entries.add(entry);
    }

    private static String normalize(String raw) {
        if (raw == null) return null;
        String name = raw.trim();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) return null;
        for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) return null;
        }
        return name;
    }

    private static EquipmentSlot armorSlot(String name) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (slot.getName().equals(name)) return slot;
        }
        return null;
    }

    private static TacticalGearSlot gearSlot(String id) {
        for (TacticalGearSlot slot : TacticalGearSlot.values()) {
            if (slot.id().equals(id)) return slot;
        }
        return null;
    }

    private static CompoundTag root(Player player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(KEY, Tag.TAG_COMPOUND)) root.put(KEY, new CompoundTag());
        return root.getCompound(KEY);
    }

    public static String missingSummary(List<ItemStack> missing) {
        if (missing == null || missing.isEmpty()) return "无";
        List<String> names = new ArrayList<>();
        for (ItemStack stack : missing) {
            names.add(stack.getHoverName().getString() + "×" + Math.max(1, stack.getCount()));
        }
        return String.join("、", names);
    }
}
