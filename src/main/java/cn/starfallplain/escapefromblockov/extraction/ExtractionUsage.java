package cn.starfallplain.escapefromblockov.extraction;

import net.minecraft.nbt.CompoundTag;

/** Per-player, per-point usage record used for cooldown and one-shot enforcement. */
public final class ExtractionUsage {
    private long lastUsedGameTime = -1L;
    private boolean consumed;

    public long lastUsedGameTime() {
        return this.lastUsedGameTime;
    }

    public void setLastUsedGameTime(long lastUsedGameTime) {
        this.lastUsedGameTime = lastUsedGameTime;
    }

    public boolean consumed() {
        return this.consumed;
    }

    public void setConsumed(boolean consumed) {
        this.consumed = consumed;
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("lastUsedGameTime", this.lastUsedGameTime);
        tag.putBoolean("consumed", this.consumed);
        return tag;
    }

    public static ExtractionUsage fromNbt(CompoundTag tag) {
        ExtractionUsage usage = new ExtractionUsage();
        usage.lastUsedGameTime = tag.getLong("lastUsedGameTime");
        usage.consumed = tag.getBoolean("consumed");
        return usage;
    }
}
