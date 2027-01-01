package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.HealthManager;
import cn.starfallplain.escapefromblockov.health.PlayerHealth;
import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalGearSlot;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryAttachments;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryData;
import cn.starfallplain.escapefromblockov.warehouse.PendingDeliveryApi;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Persistent per-player raid ledger. Entry items are tagged in place, settlement is recorded
 * once per raid UUID, and a repeated request returns the stored receipt without moving items.
 */
public final class RaidLedger {
    public enum Outcome { SUCCESS, DEATH, TIMEOUT, LEAVE, DISCONNECT }

    public record Receipt(UUID raidId, int numericId, Outcome outcome, boolean formal, int seconds,
                          int entryCount, int exitCount, int droppedCount, int missingCount,
                          int protectedCount, int kills, int injuredParts, long netValue,
                          int pendingDelivered, CompoundTag entry, CompoundTag exit,
                          CompoundTag dropped, CompoundTag missing, CompoundTag protectedItems) {
        public boolean alive() {
            return outcome != Outcome.DEATH;
        }
    }

    public record Settlement(Receipt receipt, List<ItemStack> dropped, List<ItemStack> protectedItems,
                             List<ItemStack> extracted) {}

    private static final String ACTIVE = EscapeFromBlockov.MODID + ":active_raid_ledger";
    private static final String RECEIPTS = EscapeFromBlockov.MODID + ":raid_receipts";
    private static final String LAST_RECEIPT = EscapeFromBlockov.MODID + ":last_raid_receipt";

    private RaidLedger() {}

    public static void begin(ServerPlayer player, UUID raidId, int numericId, boolean formal,
                             String spawnGroup, long gameTime) {
        CompoundTag persisted = persisted(player);
        CompoundTag active = new CompoundTag();
        active.putString("raid", raidId.toString());
        active.putInt("numericId", numericId);
        active.putBoolean("formal", formal);
        active.putString("spawnGroup", spawnGroup == null || spawnGroup.isBlank() ? "default" : spawnGroup);
        active.putLong("started", gameTime);
        active.putInt("kills", 0);
        ListTag entry = new ListTag();
        for (ItemStack stack : carried(player)) {
            ItemStack clean = stack.copy();
            RaidItemTags.clear(clean);
            entry.add(clean.save(player.server.registryAccess()));
        }
        active.put("entry", entry);
        persisted.put(ACTIVE, active);

        markCarriedOwned(player, raidId);
    }

    public static UUID activeRaid(ServerPlayer player) {
        CompoundTag active = persisted(player).getCompound(ACTIVE);
        if (!active.contains("raid", Tag.TAG_STRING)) return null;
        try {
            return UUID.fromString(active.getString("raid"));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static boolean activeFormal(ServerPlayer player) {
        return persisted(player).getCompound(ACTIVE).getBoolean("formal");
    }

    public static String spawnGroup(ServerPlayer player) {
        CompoundTag active = persisted(player).getCompound(ACTIVE);
        String group = active.getString("spawnGroup");
        return group.isBlank() ? "default" : group;
    }

    public static int kills(ServerPlayer player) {
        return persisted(player).getCompound(ACTIVE).getInt("kills");
    }

    /** Clears an aborted entry before the player was actually moved into the raid. */
    public static void cancel(ServerPlayer player) {
        CompoundTag persisted = persisted(player);
        CompoundTag active = persisted.getCompound(ACTIVE);
        if (active.isEmpty()) return;
        clearRaidTags(player);
        persisted.remove(ACTIVE);
    }

    public static void addKill(ServerPlayer player, UUID raidId) {
        CompoundTag active = persisted(player).getCompound(ACTIVE);
        if (active.isEmpty() || !active.getString("raid").equals(String.valueOf(raidId))) return;
        active.putInt("kills", active.getInt("kills") + 1);
        persisted(player).put(ACTIVE, active);
    }

    public static Receipt receipt(ServerPlayer player, UUID raidId) {
        CompoundTag receipt = receipts(player).getCompound(raidId.toString());
        return receipt.isEmpty() ? null : readReceipt(receipt);
    }

    public static Settlement settle(ServerPlayer player, UUID raidId, Outcome outcome,
                                    boolean formal, int seconds) {
        Receipt existing = receipt(player, raidId);
        if (existing != null) {
            return new Settlement(existing, List.of(), List.of(), List.of());
        }
        CompoundTag persisted = persisted(player);
        CompoundTag active = persisted.getCompound(ACTIVE);
        if (!active.isEmpty() && !active.getString("raid").equals(String.valueOf(raidId))) {
            active = new CompoundTag();
        }

        List<ItemStack> entryItems = readStacks(player, active.getList("entry", Tag.TAG_COMPOUND));
        List<ItemStack> current = carried(player);
        List<ItemStack> protectedItems = protectedCarried(player);
        List<ItemStack> nonProtected = nonProtectedCarried(player);
        int kills = active.getInt("kills");
        int injured = injuredParts(player);

        CompoundTag entryManifest = manifest(entryItems);
        CompoundTag exitManifest = manifest(current);
        CompoundTag protectedManifest = manifest(protectedItems);
        CompoundTag droppedManifest = new CompoundTag();
        CompoundTag missingManifest = manifestMissing(entryManifest, exitManifest);
        List<ItemStack> dropped = new ArrayList<>();
        List<ItemStack> extracted = new ArrayList<>();
        boolean extractedRun = outcome == Outcome.SUCCESS;
        long netValue = 0L;
        int pending = 0;

        if (extractedRun) {
            for (ItemStack stack : current) {
                if (RaidItemTags.isLootFrom(stack, raidId)
                        && !RaidItemTags.isOwnedBy(stack, raidId, player.getUUID())) {
                    netValue += RaidItemValues.valueOf(stack);
                }
                extracted.add(stack.copy());
            }
            if (formal) {
                pending = depositAndClear(player, raidId);
            } else {
                clearRaidTags(player);
            }
        } else {
            for (ItemStack stack : protectedItems) {
                if (RaidItemTags.isLootFrom(stack, raidId)
                        && !RaidItemTags.isOwnedBy(stack, raidId, player.getUUID())) {
                    netValue += RaidItemValues.valueOf(stack);
                }
            }
            if (outcome == Outcome.DEATH) {
                for (ItemStack stack : nonProtected) {
                    dropped.add(RaidItemTags.asRaidLoot(stack, raidId, "corpse"));
                }
                droppedManifest = manifest(nonProtected);
            } else if (formal) {
                for (ItemStack stack : nonProtected) {
                    addManifest(missingManifest, stack);
                }
            }
            if (formal || outcome == Outcome.DEATH) {
                removeNonProtected(player);
                clearRaidTagsInPlace(player);
            } else {
                // Practice timeout/leave/disconnect keeps the carried loadout; only formal runs
                // apply missing/lost penalties.
                clearRaidTags(player);
            }
        }

        int entryCount = total(entryManifest);
        int exitCount = total(exitManifest);
        Receipt receipt = new Receipt(raidId, active.getInt("numericId"), outcome, formal, seconds,
                entryCount, exitCount, total(droppedManifest), total(missingManifest),
                total(protectedManifest), kills, injured, netValue, pending,
                entryManifest, exitManifest, droppedManifest, missingManifest, protectedManifest);
        storeReceipt(player, receipt);
        if (!active.isEmpty() && active.getString("raid").equals(String.valueOf(raidId))) {
            persisted.remove(ACTIVE);
        }
        if (outcome == Outcome.DEATH || outcome == Outcome.TIMEOUT || outcome == Outcome.LEAVE
                || outcome == Outcome.DISCONNECT) {
            // Nothing else to do: protected slots stay with the player and the failed run had no
            // extracted stash delivery.
        }
        return new Settlement(receipt, dropped, protectedItems, extracted);
    }

    private static int depositAndClear(ServerPlayer player, UUID raidId) {
        int pending = 0;
        for (ItemStack stack : carried(player)) {
            ItemStack copy = stack.copy();
            RaidItemTags.clear(copy);
            pending += PendingDeliveryApi.depositOrQueue(player, copy);
        }
        clearAllCarried(player);
        return pending;
    }

    private static void removeNonProtected(ServerPlayer player) {
        player.getInventory().clearContent();
        player.getInventory().setChanged();
        TacticalInventoryData data = TacticalInventoryAttachments.getExistingOrNull(player);
        if (data == null) return;
        for (TacticalGearSlot gear : TacticalGearSlot.values()) {
            if (gear != TacticalGearSlot.SPECIAL) data.setGear(gear, ItemStack.EMPTY);
        }
        for (TacticalContainerLayout.Kind kind : TacticalContainerLayout.Kind.values()) {
            if (kind == TacticalContainerLayout.Kind.SPECIAL) continue;
            for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
                data.setContainer(kind, i, ItemStack.EMPTY);
            }
        }
    }

    private static void clearAllCarried(ServerPlayer player) {
        player.getInventory().clearContent();
        player.getInventory().setChanged();
        TacticalInventoryData data = TacticalInventoryAttachments.getExistingOrNull(player);
        if (data != null) {
            data.clearGear();
            data.clearContainers();
        }
    }

    private static void clearRaidTags(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            RaidItemTags.clear(player.getInventory().getItem(i));
        }
        TacticalInventoryData data = TacticalInventoryAttachments.getExistingOrNull(player);
        if (data == null) return;
        for (TacticalGearSlot gear : TacticalGearSlot.values()) RaidItemTags.clear(data.getGear(gear));
        for (TacticalContainerLayout.Kind kind : TacticalContainerLayout.Kind.values()) {
            for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
                RaidItemTags.clear(data.getContainer(kind, i));
            }
        }
    }

    private static void clearRaidTagsInPlace(ServerPlayer player) {
        TacticalInventoryData data = TacticalInventoryAttachments.getExistingOrNull(player);
        if (data == null) return;
        RaidItemTags.clear(data.getGear(TacticalGearSlot.SPECIAL));
        for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
            RaidItemTags.clear(data.getContainer(TacticalContainerLayout.Kind.SPECIAL, i));
        }
    }

    private static void markCarriedOwned(ServerPlayer player, UUID raidId) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            RaidItemTags.markOwned(player.getInventory().getItem(i), raidId, player.getUUID());
        }
        TacticalInventoryData data = TacticalInventoryAttachments.getExistingOrNull(player);
        if (data == null) return;
        for (TacticalGearSlot gear : TacticalGearSlot.values()) {
            RaidItemTags.markOwned(data.getGear(gear), raidId, player.getUUID());
        }
        for (TacticalContainerLayout.Kind kind : TacticalContainerLayout.Kind.values()) {
            for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
                RaidItemTags.markOwned(data.getContainer(kind, i), raidId, player.getUUID());
            }
        }
    }

    private static List<ItemStack> carried(ServerPlayer player) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty()) items.add(stack.copy());
        }
        TacticalInventoryData data = TacticalInventoryAttachments.getExistingOrNull(player);
        if (data == null) return items;
        for (TacticalGearSlot gear : TacticalGearSlot.values()) {
            ItemStack stack = data.getGear(gear);
            if (!stack.isEmpty()) items.add(stack.copy());
        }
        for (TacticalContainerLayout.Kind kind : TacticalContainerLayout.Kind.values()) {
            for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
                ItemStack stack = data.getContainer(kind, i);
                if (!stack.isEmpty()) items.add(stack.copy());
            }
        }
        return items;
    }

    private static List<ItemStack> protectedCarried(ServerPlayer player) {
        List<ItemStack> items = new ArrayList<>();
        TacticalInventoryData data = TacticalInventoryAttachments.getExistingOrNull(player);
        if (data == null) return items;
        ItemStack gear = data.getGear(TacticalGearSlot.SPECIAL);
        if (!gear.isEmpty()) items.add(gear.copy());
        for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
            ItemStack stack = data.getContainer(TacticalContainerLayout.Kind.SPECIAL, i);
            if (!stack.isEmpty()) items.add(stack.copy());
        }
        return items;
    }

    private static List<ItemStack> nonProtectedCarried(ServerPlayer player) {
        List<ItemStack> all = carried(player);
        List<ItemStack> protectedItems = protectedCarried(player);
        for (ItemStack keep : protectedItems) {
            for (int i = 0; i < all.size(); i++) {
                if (ItemStack.isSameItemSameComponents(all.get(i), keep)) {
                    all.remove(i);
                    break;
                }
            }
        }
        return all;
    }

    private static void addManifest(CompoundTag manifest, ItemStack stack) {
        if (stack.isEmpty()) return;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        manifest.putInt(id, manifest.getInt(id) + stack.getCount());
    }

    public static CompoundTag manifest(List<ItemStack> items) {
        CompoundTag result = new CompoundTag();
        for (ItemStack stack : items) addManifest(result, stack);
        return result;
    }

    private static CompoundTag manifestMissing(CompoundTag entry, CompoundTag exit) {
        CompoundTag result = new CompoundTag();
        for (String key : entry.getAllKeys()) {
            int missing = Math.max(0, entry.getInt(key) - exit.getInt(key));
            if (missing > 0) result.putInt(key, missing);
        }
        return result;
    }

    public static int total(CompoundTag manifest) {
        int total = 0;
        for (String key : manifest.getAllKeys()) total += manifest.getInt(key);
        return total;
    }

    public static int injuredParts(ServerPlayer player) {
        PlayerHealth health = HealthManager.getHealth(player);
        int count = 0;
        for (BodyPart part : BodyPart.all()) {
            if (health.getHp(part) < health.getMaxHp(part) || hasStatus(health, part)) count++;
        }
        return count;
    }

    private static boolean hasStatus(PlayerHealth health, BodyPart part) {
        for (var status : cn.starfallplain.escapefromblockov.health.StatusType.values()) {
            if (health.hasStatus(part, status)) return true;
        }
        return false;
    }

    private static List<ItemStack> readStacks(ServerPlayer player, ListTag list) {
        List<ItemStack> result = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            ItemStack stack = ItemStack.parseOptional(player.server.registryAccess(), list.getCompound(i));
            if (!stack.isEmpty()) result.add(stack);
        }
        return result;
    }

    private static void storeReceipt(ServerPlayer player, Receipt receipt) {
        CompoundTag root = receipts(player);
        CompoundTag tag = writeReceipt(receipt, player.server.registryAccess());
        root.put(receipt.raidId().toString(), tag);
        persisted(player).put(RECEIPTS, root);
        persisted(player).put(LAST_RECEIPT, tag.copy());
    }

    private static CompoundTag writeReceipt(Receipt receipt, HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("raid", receipt.raidId().toString());
        tag.putInt("numericId", receipt.numericId());
        tag.putString("outcome", receipt.outcome().name());
        tag.putBoolean("formal", receipt.formal());
        tag.putInt("seconds", receipt.seconds());
        tag.putInt("entryCount", receipt.entryCount());
        tag.putInt("exitCount", receipt.exitCount());
        tag.putInt("droppedCount", receipt.droppedCount());
        tag.putInt("missingCount", receipt.missingCount());
        tag.putInt("protectedCount", receipt.protectedCount());
        tag.putInt("kills", receipt.kills());
        tag.putInt("injuredParts", receipt.injuredParts());
        tag.putLong("netValue", receipt.netValue());
        tag.putInt("pendingDelivered", receipt.pendingDelivered());
        tag.put("entry", receipt.entry());
        tag.put("exit", receipt.exit());
        tag.put("dropped", receipt.dropped());
        tag.put("missing", receipt.missing());
        tag.put("protected", receipt.protectedItems());
        return tag;
    }

    public static Receipt latestReceipt(ServerPlayer player) {
        CompoundTag tag = persisted(player).getCompound(LAST_RECEIPT);
        return tag.isEmpty() ? null : readReceipt(tag);
    }

    private static Receipt readReceipt(CompoundTag tag) {
        UUID raidId;
        try {
            raidId = UUID.fromString(tag.getString("raid"));
        } catch (IllegalArgumentException ignored) {
            raidId = new UUID(0L, 0L);
        }
        Outcome outcome;
        try {
            outcome = Outcome.valueOf(tag.getString("outcome"));
        } catch (IllegalArgumentException ignored) {
            outcome = Outcome.TIMEOUT;
        }
        return new Receipt(raidId, tag.getInt("numericId"), outcome, tag.getBoolean("formal"),
                tag.getInt("seconds"), tag.getInt("entryCount"), tag.getInt("exitCount"),
                tag.getInt("droppedCount"), tag.getInt("missingCount"),
                tag.getInt("protectedCount"), tag.getInt("kills"), tag.getInt("injuredParts"),
                tag.getLong("netValue"), tag.getInt("pendingDelivered"),
                tag.getCompound("entry"), tag.getCompound("exit"), tag.getCompound("dropped"),
                tag.getCompound("missing"), tag.getCompound("protected"));
    }

    private static CompoundTag receipts(ServerPlayer player) {
        return persisted(player).getCompound(RECEIPTS);
    }

    private static CompoundTag persisted(Player player) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
        return persisted;
    }
}
