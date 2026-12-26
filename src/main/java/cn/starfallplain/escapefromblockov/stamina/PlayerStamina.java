package cn.starfallplain.escapefromblockov.stamina;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * 单个玩家的体力数据。
 *
 * <p>当前值和上限会随玩家存档持久化并同步到客户端；同步节流用的运行期字段不参与序列化。</p>
 */
public final class PlayerStamina implements INBTSerializable<CompoundTag> {
    public static final float DEFAULT_MAX_STAMINA = 100.0F;

    private float current = DEFAULT_MAX_STAMINA;
    private float max = DEFAULT_MAX_STAMINA;

    private transient float lastSyncedCurrent = Float.NaN;
    private transient float lastSyncedMax = Float.NaN;
    private transient long lastSyncGameTime = Long.MIN_VALUE;

    public PlayerStamina() {}

    public PlayerStamina(float max) {
        this.setMax(max);
        this.current = this.max;
    }

    public float getCurrent() {
        return this.current;
    }

    public float getMax() {
        return this.max;
    }

    public float getRatio() {
        return this.max <= 0.0F ? 0.0F : this.current / this.max;
    }

    /** 调整体力上限，并按新上限裁剪当前体力。返回上限是否发生变化。 */
    public boolean setMax(float max) {
        if (!Float.isFinite(max) || max <= 0.0F) {
            max = DEFAULT_MAX_STAMINA;
        }
        boolean changed = Float.compare(this.max, max) != 0;
        this.max = max;
        if (this.current > this.max) {
            this.current = this.max;
        }
        if (this.current < 0.0F || !Float.isFinite(this.current)) {
            this.current = 0.0F;
        }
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

    /** 体力足够开始一次新的冲刺；耗尽边缘额外要求达到 restartThreshold。 */
    public boolean canStartSprinting(float restartThreshold) {
        if (this.current <= 0.0F) {
            return false;
        }
        float threshold = Float.isFinite(restartThreshold)
                ? Math.max(0.0F, Math.min(this.max, restartThreshold))
                : 0.0F;
        return this.current >= threshold;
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
            this.max = DEFAULT_MAX_STAMINA;
        }
        if (!Float.isFinite(this.current)) {
            this.current = 0.0F;
        }
        this.current = Math.max(0.0F, Math.min(this.max, this.current));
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
        this.max = tag.contains("max") ? tag.getFloat("max") : DEFAULT_MAX_STAMINA;
        this.current = tag.contains("current") ? tag.getFloat("current") : this.max;
        this.sanitize();
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerStamina> STREAM_CODEC =
            StreamCodec.of(
                    (buf, stamina) -> {
                        buf.writeFloat(stamina.current);
                        buf.writeFloat(stamina.max);
                    },
                    buf -> {
                        PlayerStamina stamina = new PlayerStamina();
                        stamina.current = buf.readFloat();
                        stamina.max = buf.readFloat();
                        stamina.sanitize();
                        return stamina;
                    });
}
