package cn.starfallplain.escapefromblockov.survival;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * Per-player hydration state. The current value and capacity persist and sync; sync throttling
 * fields stay server-local and are deliberately excluded from NBT.
 */
public final class PlayerSurvival implements INBTSerializable<CompoundTag> {
    public static final float DEFAULT_MAX_THIRST = 100.0F;

    /** Passive drain per second while the player is alive (about 83 minutes from full). */
    public static final float TIME_DRAIN_PER_SECOND = 0.02F;
    /** Additional drain per second while moving on foot or in a vehicle. */
    public static final float MOVE_DRAIN_PER_SECOND = 0.08F;
    /** Additional drain per second while sprinting. */
    public static final float SPRINT_DRAIN_PER_SECOND = 0.18F;

    private float current = DEFAULT_MAX_THIRST;
    private float max = DEFAULT_MAX_THIRST;

    private transient float lastSyncedCurrent = Float.NaN;
    private transient float lastSyncedMax = Float.NaN;
    private transient long lastSyncGameTime = Long.MIN_VALUE;

    public PlayerSurvival() {}

    public float getCurrent() {
        return this.current;
    }

    public float getMax() {
        return this.max;
    }

    public float getRatio() {
        return this.max <= 0.0F ? 0.0F : this.current / this.max;
    }

    public boolean setMax(float max) {
        if (!Float.isFinite(max) || max <= 0.0F) {
            max = DEFAULT_MAX_THIRST;
        }
        boolean changed = Float.compare(this.max, max) != 0;
        this.max = max;
        this.current = Math.max(0.0F, Math.min(this.max, this.current));
        return changed;
    }

    public void setCurrent(float current) {
        if (!Float.isFinite(current)) {
            current = 0.0F;
        }
        this.current = Math.max(0.0F, Math.min(this.max, current));
    }

    public float consume(float amount) {
        if (!Float.isFinite(amount) || amount <= 0.0F) {
            return 0.0F;
        }
        float before = this.current;
        this.current = Math.max(0.0F, this.current - amount);
        return before - this.current;
    }

    public float restore(float amount) {
        if (!Float.isFinite(amount) || amount <= 0.0F) {
            return 0.0F;
        }
        float before = this.current;
        this.current = Math.min(this.max, this.current + amount);
        return this.current - before;
    }

    public void refill() {
        this.current = this.max;
    }

    public boolean isDepleted() {
        return this.current <= 0.0F;
    }

    public boolean shouldSync(long gameTime, float minDelta, int minIntervalTicks, boolean force) {
        if (force || Float.isNaN(this.lastSyncedCurrent) || Float.isNaN(this.lastSyncedMax)) {
            return true;
        }
        if (Float.compare(this.lastSyncedMax, this.max) != 0) {
            return true;
        }
        if (gameTime - this.lastSyncGameTime < Math.max(1, minIntervalTicks)) {
            return false;
        }
        return Math.abs(this.current - this.lastSyncedCurrent) >= Math.max(0.01F, minDelta);
    }

    public void markSynced(long gameTime) {
        this.lastSyncedCurrent = this.current;
        this.lastSyncedMax = this.max;
        this.lastSyncGameTime = gameTime;
    }

    public void sanitize() {
        if (!Float.isFinite(this.max) || this.max <= 0.0F) {
            this.max = DEFAULT_MAX_THIRST;
        }
        if (!Float.isFinite(this.current)) {
            this.current = 0.0F;
        }
        this.current = Math.max(0.0F, Math.min(this.max, this.current));
    }

    /** Per-tick drain for the supplied movement state. */
    public static float drainPerTick(boolean moving, boolean sprinting) {
        float perSecond = TIME_DRAIN_PER_SECOND;
        if (moving) {
            perSecond += MOVE_DRAIN_PER_SECOND;
        }
        if (sprinting) {
            perSecond += SPRINT_DRAIN_PER_SECOND;
        }
        return perSecond / 20.0F;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("current", this.current);
        tag.putFloat("max", this.max);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        this.max = tag.contains("max") ? tag.getFloat("max") : DEFAULT_MAX_THIRST;
        this.current = tag.contains("current") ? tag.getFloat("current") : this.max;
        this.sanitize();
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerSurvival> STREAM_CODEC =
            StreamCodec.of(
                    (buf, survival) -> {
                        buf.writeFloat(survival.current);
                        buf.writeFloat(survival.max);
                    },
                    buf -> {
                        PlayerSurvival survival = new PlayerSurvival();
                        survival.current = buf.readFloat();
                        survival.max = buf.readFloat();
                        survival.sanitize();
                        return survival;
                    });
}
