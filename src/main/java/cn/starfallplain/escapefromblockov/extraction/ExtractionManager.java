package cn.starfallplain.escapefromblockov.extraction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Server-authoritative extraction registry persisted as per-dimension {@link SavedData}.
 *
 * <p>Points and their per-player cooldown/one-shot state survive a world reload. Attempts are
 * evaluated in a fixed order: point existence, player/global condition, open time, one-shot,
 * cooldown, fee, then the success outcome.</p>
 */
public final class ExtractionManager extends SavedData {
    public static final String NAME = "escapefromblockov_extractions";

    private final Map<String, ExtractionPoint> points = new LinkedHashMap<>();
    private final Map<String, Map<UUID, ExtractionUsage>> usage = new HashMap<>();

    public void register(ExtractionPoint point) {
        if (point == null) {
            return;
        }
        this.points.put(point.id(), point);
        setDirty();
    }

    public boolean remove(String id) {
        if (this.points.remove(id) != null) {
            setDirty();
            return true;
        }
        return false;
    }

    public ExtractionPoint getPoint(String id) {
        return this.points.get(id);
    }

    public List<ExtractionPoint> points() {
        return Collections.unmodifiableList(new ArrayList<>(this.points.values()));
    }

    public ExtractionResult attempt(ServerLevel level, ServerPlayer player, String pointId,
                                    ExtractionWallet wallet, ExtractionLootSink sink) {
        return attempt(level, player, pointId, wallet, sink, level.getGameTime(), level.getDayTime());
    }

    public ExtractionResult attempt(ServerLevel level, ServerPlayer player, String pointId,
                                    ExtractionWallet wallet, ExtractionLootSink sink,
                                    long gameTime, long dayTime) {
        ExtractionResult check = validate(level, player, pointId, gameTime, dayTime);
        if (!check.isSuccess()) return check;
        ExtractionPoint point = this.points.get(pointId);
        ExtractionUsage record = usageFor(pointId, player.getUUID());

        ExtractionWallet feeWallet = wallet != null ? wallet : ExtractionWallet.NO_COST;
        if (!feeWallet.charge(point.fee())) {
            return ExtractionResult.INSUFFICIENT_FUNDS;
        }

        record.setLastUsedGameTime(gameTime);
        if (point.oneShot()) {
            record.setConsumed(true);
        }
        setDirty();

        applyOutcome(level, player, point, sink);
        return ExtractionResult.SUCCESS;
    }

    /** Validates every non-fee gate without mutating cooldowns, usage or the wallet. */
    public ExtractionResult validate(ServerLevel level, ServerPlayer player, String pointId,
                                     long gameTime, long dayTime) {
        ExtractionPoint point = this.points.get(pointId);
        if (point == null) return ExtractionResult.UNKNOWN_POINT;
        if (point.condition() == ExtractionCondition.COOP && !point.condition().allows(player)) {
            return ExtractionResult.COOP_NOT_MET;
        }
        if (!point.allows(player)) return ExtractionResult.CONDITION_REJECTED;
        if (!point.spawnGroupAllows(player)) return ExtractionResult.WRONG_GROUP;
        if (!point.isOpenAt(dayTime)) return ExtractionResult.NOT_OPEN;
        ExtractionUsage record = usageFor(pointId, player.getUUID());
        if (point.oneShot() && record.consumed()) return ExtractionResult.ALREADY_USED;
        if (point.cooldownTicks() > 0L && record.lastUsedGameTime() >= 0L
                && gameTime - record.lastUsedGameTime() < point.cooldownTicks()) {
            return ExtractionResult.ON_COOLDOWN;
        }
        return ExtractionResult.SUCCESS;
    }

    private void applyOutcome(ServerLevel level, ServerPlayer player, ExtractionPoint point,
                              ExtractionLootSink sink) {
        switch (point.outcome()) {
            case TELEPORT -> {
                BlockPos destination = point.destination();
                player.teleportTo(level, destination.getX() + 0.5D, destination.getY() + 0.5D,
                        destination.getZ() + 0.5D, player.getYRot(), player.getXRot());
            }
            case RECOVER_LOOT -> {
                List<ItemStack> loot = new ArrayList<>();
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack stack = player.getInventory().getItem(i);
                    if (!stack.isEmpty()) {
                        loot.add(stack.copy());
                        player.getInventory().setItem(i, ItemStack.EMPTY);
                    }
                }
                ExtractionLootSink lootSink = sink != null ? sink : (p, items) -> {};
                lootSink.accept(player, loot);
            }
            case NONE -> {
                // The caller owns post-extraction travel/settlement.
            }
        }
    }

    private ExtractionUsage usageFor(String pointId, UUID player) {
        return this.usage.computeIfAbsent(pointId, key -> new HashMap<>())
                .computeIfAbsent(player, key -> new ExtractionUsage());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag pointsTag = new ListTag();
        for (ExtractionPoint point : this.points.values()) {
            pointsTag.add(point.toNbt());
        }
        tag.put("points", pointsTag);

        ListTag usageTag = new ListTag();
        for (Map.Entry<String, Map<UUID, ExtractionUsage>> byPoint : this.usage.entrySet()) {
            for (Map.Entry<UUID, ExtractionUsage> byPlayer : byPoint.getValue().entrySet()) {
                CompoundTag record = new CompoundTag();
                record.putString("point", byPoint.getKey());
                record.putString("player", byPlayer.getKey().toString());
                record.put("usage", byPlayer.getValue().toNbt());
                usageTag.add(record);
            }
        }
        tag.put("usage", usageTag);
        return tag;
    }

    public static ExtractionManager load(CompoundTag tag, HolderLookup.Provider registries) {
        ExtractionManager manager = new ExtractionManager();
        ListTag pointsTag = tag.getList("points", Tag.TAG_COMPOUND);
        for (int i = 0; i < pointsTag.size(); i++) {
            ExtractionPoint point = ExtractionPoint.fromNbt(pointsTag.getCompound(i));
            manager.points.put(point.id(), point);
        }

        ListTag usageTag = tag.getList("usage", Tag.TAG_COMPOUND);
        for (int i = 0; i < usageTag.size(); i++) {
            CompoundTag record = usageTag.getCompound(i);
            String pointId = record.getString("point");
            try {
                UUID player = UUID.fromString(record.getString("player"));
                manager.usage.computeIfAbsent(pointId, key -> new HashMap<>())
                        .put(player, ExtractionUsage.fromNbt(record.getCompound("usage")));
            } catch (IllegalArgumentException ignored) {
                // Skip a malformed usage record.
            }
        }
        return manager;
    }

    public static Factory<ExtractionManager> factory() {
        return new Factory<>(ExtractionManager::new, ExtractionManager::load);
    }

    public static ExtractionManager get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(factory(), NAME);
    }
}
