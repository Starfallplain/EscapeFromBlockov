package cn.starfallplain.escapefromblockov.extraction;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/**
 * Immutable-ish definition of one extraction point. Mutable fluent setters keep construction and
 * the configuration command readable, and the whole object round-trips through NBT.
 */
public final class ExtractionPoint {
    private final String id;
    private BlockPos pos;
    private BlockPos destination;
    private ExtractionCondition condition = ExtractionCondition.ALL;
    private final Set<UUID> allowedPlayers = new LinkedHashSet<>();
    private boolean alwaysOpen = true;
    private int openDayTime;
    private int closeDayTime;
    private long fee;
    private ExtractionOutcome outcome = ExtractionOutcome.TELEPORT;
    private long cooldownTicks;
    private boolean oneShot;
    private String requiredSpawnGroup;

    public ExtractionPoint(String id, BlockPos pos) {
        this.id = id;
        this.pos = pos == null ? BlockPos.ZERO : pos.immutable();
        this.destination = this.pos;
    }

    public String id() {
        return this.id;
    }

    public BlockPos pos() {
        return this.pos;
    }

    public BlockPos destination() {
        return this.destination;
    }

    public ExtractionCondition condition() {
        return this.condition;
    }

    public Set<UUID> allowedPlayers() {
        return Collections.unmodifiableSet(this.allowedPlayers);
    }

    public boolean alwaysOpen() {
        return this.alwaysOpen;
    }

    public int openDayTime() {
        return this.openDayTime;
    }

    public int closeDayTime() {
        return this.closeDayTime;
    }

    public long fee() {
        return this.fee;
    }

    public ExtractionOutcome outcome() {
        return this.outcome;
    }

    public long cooldownTicks() {
        return this.cooldownTicks;
    }

    public boolean oneShot() {
        return this.oneShot;
    }

    public String requiredSpawnGroup() {
        return this.requiredSpawnGroup;
    }

    public ExtractionPoint position(BlockPos pos) {
        this.pos = pos == null ? BlockPos.ZERO : pos.immutable();
        return this;
    }

    public ExtractionPoint destination(BlockPos destination) {
        this.destination = destination == null ? this.pos : destination.immutable();
        return this;
    }

    public ExtractionPoint condition(ExtractionCondition condition) {
        this.condition = condition == null ? ExtractionCondition.ALL : condition;
        return this;
    }

    public ExtractionPoint addAllowedPlayer(UUID player) {
        if (player != null) {
            this.allowedPlayers.add(player);
        }
        return this;
    }

    public ExtractionPoint clearAllowedPlayers() {
        this.allowedPlayers.clear();
        return this;
    }

    public ExtractionPoint setAllowedPlayers(Collection<UUID> players) {
        this.allowedPlayers.clear();
        if (players != null) {
            players.forEach(this::addAllowedPlayer);
        }
        return this;
    }

    public ExtractionPoint openWindow(boolean alwaysOpen, int openDayTime, int closeDayTime) {
        this.alwaysOpen = alwaysOpen;
        this.openDayTime = Math.floorMod(openDayTime, 24000);
        this.closeDayTime = Math.floorMod(closeDayTime, 24000);
        return this;
    }

    public ExtractionPoint alwaysOpen(boolean alwaysOpen) {
        this.alwaysOpen = alwaysOpen;
        return this;
    }

    public ExtractionPoint fee(long fee) {
        this.fee = Math.max(0L, fee);
        return this;
    }

    public ExtractionPoint outcome(ExtractionOutcome outcome) {
        this.outcome = outcome == null ? ExtractionOutcome.TELEPORT : outcome;
        return this;
    }

    public ExtractionPoint cooldownTicks(long cooldownTicks) {
        this.cooldownTicks = Math.max(0L, cooldownTicks);
        return this;
    }

    public ExtractionPoint oneShot(boolean oneShot) {
        this.oneShot = oneShot;
        return this;
    }

    public ExtractionPoint requiredSpawnGroup(String group) {
        this.requiredSpawnGroup = group == null || group.isBlank() ? null : group;
        return this;
    }

    public boolean spawnGroupAllows(Player player) {
        if (this.requiredSpawnGroup == null) return true;
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) return false;
        return this.requiredSpawnGroup.equals(
                cn.starfallplain.escapefromblockov.raid.RaidLedger.spawnGroup(serverPlayer));
    }

    /** {@code true} when the global condition and the player allow-list both permit the player. */
    public boolean allows(Player player) {
        if (!this.condition.allows(player)) {
            return false;
        }
        return this.allowedPlayers.isEmpty() || this.allowedPlayers.contains(player.getUUID());
    }

    /** Whether the point is open at the given day-time tick, honouring overnight windows. */
    public boolean isOpenAt(long dayTime) {
        if (this.alwaysOpen) {
            return true;
        }
        long tick = Math.floorMod(dayTime, 24000);
        if (this.openDayTime <= this.closeDayTime) {
            return tick >= this.openDayTime && tick <= this.closeDayTime;
        }
        return tick >= this.openDayTime || tick <= this.closeDayTime;
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", this.id);
        tag.putInt("posX", this.pos.getX());
        tag.putInt("posY", this.pos.getY());
        tag.putInt("posZ", this.pos.getZ());
        tag.putInt("destX", this.destination.getX());
        tag.putInt("destY", this.destination.getY());
        tag.putInt("destZ", this.destination.getZ());
        tag.putString("condition", this.condition.name());
        tag.putBoolean("alwaysOpen", this.alwaysOpen);
        tag.putInt("openDayTime", this.openDayTime);
        tag.putInt("closeDayTime", this.closeDayTime);
        tag.putLong("fee", this.fee);
        tag.putString("outcome", this.outcome.name());
        tag.putLong("cooldownTicks", this.cooldownTicks);
        tag.putBoolean("oneShot", this.oneShot);
        if (this.requiredSpawnGroup != null) tag.putString("requiredSpawnGroup", this.requiredSpawnGroup);

        ListTag players = new ListTag();
        for (UUID player : this.allowedPlayers) {
            players.add(StringTag.valueOf(player.toString()));
        }
        tag.put("allowedPlayers", players);
        return tag;
    }

    public static ExtractionPoint fromNbt(CompoundTag tag) {
        BlockPos pos = new BlockPos(tag.getInt("posX"), tag.getInt("posY"), tag.getInt("posZ"));
        ExtractionPoint point = new ExtractionPoint(tag.getString("id"), pos);
        point.destination = new BlockPos(tag.getInt("destX"), tag.getInt("destY"), tag.getInt("destZ"));
        point.condition = conditionFrom(tag.getString("condition"));
        point.alwaysOpen = tag.getBoolean("alwaysOpen");
        point.openDayTime = tag.getInt("openDayTime");
        point.closeDayTime = tag.getInt("closeDayTime");
        point.fee = tag.getLong("fee");
        point.outcome = outcomeFrom(tag.getString("outcome"));
        point.cooldownTicks = tag.getLong("cooldownTicks");
        point.oneShot = tag.getBoolean("oneShot");
        point.requiredSpawnGroup = tag.contains("requiredSpawnGroup", Tag.TAG_STRING)
                ? tag.getString("requiredSpawnGroup") : null;

        ListTag players = tag.getList("allowedPlayers", Tag.TAG_STRING);
        for (int i = 0; i < players.size(); i++) {
            try {
                point.allowedPlayers.add(UUID.fromString(players.getString(i)));
            } catch (IllegalArgumentException ignored) {
                // Skip a malformed UUID rather than failing the whole load.
            }
        }
        return point;
    }

    private static ExtractionCondition conditionFrom(String name) {
        try {
            return ExtractionCondition.valueOf(name);
        } catch (IllegalArgumentException ex) {
            return ExtractionCondition.ALL;
        }
    }

    private static ExtractionOutcome outcomeFrom(String name) {
        try {
            return ExtractionOutcome.valueOf(name);
        } catch (IllegalArgumentException ex) {
            return ExtractionOutcome.TELEPORT;
        }
    }
}
