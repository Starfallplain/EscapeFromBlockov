package cn.starfallplain.escapefromblockov.health;

import java.util.Arrays;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * 单个玩家的部位生命值与状态数据。
 * 持久化字段：各部位 HP、创口/出血/骨折位图、疼痛计时。
 * 以下字段仅服务端运行时使用，不序列化也不同步：无敌帧、创口/出血/胃部掉血计时器。
 */
public final class PlayerHealth implements INBTSerializable<CompoundTag> {
    public static final int PART_COUNT = BodyPart.all().length;

    private static final int VALID_PART_MASK = (1 << PART_COUNT) - 1;
    private static final int STATUS_COUNT = StatusType.values().length;

    private final float[] hp = new float[PART_COUNT];
    /** 永久性上限损失；有效上限 = 基础上限 - 该值，最低为 1。 */
    private final float[] maxHpPenalty = new float[PART_COUNT];
    private final int[] statusMasks = new int[STATUS_COUNT];
    private int painTicks;
    private final Medication medication = new Medication();

    public Medication medication() {
        return medication;
    }

    public boolean blocksSprint() {
        return (hasFracture() || countBlackedLegs() > 0) && medication.strength(DrugEffect.PAIN_RELIEF) == 0;
    }

    // 运行时字段
    private int invulnerabilityTicks;
    private float lastDamage;
    private int bleedTimer;
    private int stomachTimer;
    /** 本次摔落事件的有效摔落距离；-1 表示当前没有待结算的摔落。 */
    private float pendingFallDistance = -1.0F;
    /** 本次摔落事件的伤害倍率（例如干草块会降低该值）。 */
    private float pendingFallMultiplier = 1.0F;

    public PlayerHealth() {
        this.reset();
    }

    /** 恢复满血并清空全部状态。 */
    public void reset() {
        for (BodyPart part : BodyPart.all()) {
            this.maxHpPenalty[part.ordinal()] = 0.0F;
            this.hp[part.ordinal()] = part.getMaxHp();
        }
        Arrays.fill(this.statusMasks, 0);
        this.painTicks = 0;
        medication.clear();
        this.invulnerabilityTicks = 0;
        this.lastDamage = 0.0F;
        this.bleedTimer = 0;
        this.stomachTimer = 0;
        this.pendingFallDistance = -1.0F;
        this.pendingFallMultiplier = 1.0F;
    }

    /** 修正非法数值（例如读档或网络同步异常时）。 */
    public void sanitize() {
        for (BodyPart part : BodyPart.all()) {
            float penalty = this.maxHpPenalty[part.ordinal()];
            if (Float.isNaN(penalty) || penalty < 0.0F) {
                penalty = 0.0F;
            }
            this.maxHpPenalty[part.ordinal()] = Math.min(part.getMaxHp() - 1.0F, penalty);
        }
        for (BodyPart part : BodyPart.all()) {
            float value = this.hp[part.ordinal()];
            if (Float.isNaN(value)) {
                value = 0.0F;
            }
            this.hp[part.ordinal()] = Math.max(0.0F, Math.min(getMaxHp(part), value));
        }
        for (int i = 0; i < STATUS_COUNT; i++) {
            this.statusMasks[i] &= VALID_PART_MASK;
        }
        if (this.painTicks < 0) {
            this.painTicks = 0;
        }
        if (this.invulnerabilityTicks < 0) {
            this.invulnerabilityTicks = 0;
        }
    }

    // ---------------------------------------------------------------- HP

    public float getHp(BodyPart part) {
        return this.hp[part.ordinal()];
    }

    /** 当前有效血量上限（已扣除手术等造成的永久上限损失）。 */
    public float getMaxHp(BodyPart part) {
        return Math.max(1.0F, part.getMaxHp() - this.maxHpPenalty[part.ordinal()]);
    }

    public float getMaxHpPenalty(BodyPart part) {
        return this.maxHpPenalty[part.ordinal()];
    }

    /** 扣除部位血量上限，返回实际减少的上限。上限不会低于 1。 */
    public float reduceMaxHp(BodyPart part, float amount) {
        if (!Float.isFinite(amount) || amount <= 0.0F) {
            return 0.0F;
        }
        float before = getMaxHp(part);
        float maxPenalty = part.getMaxHp() - 1.0F;
        this.maxHpPenalty[part.ordinal()] = Math.min(maxPenalty,
                this.maxHpPenalty[part.ordinal()] + amount);
        float after = getMaxHp(part);
        if (this.hp[part.ordinal()] > after) {
            this.hp[part.ordinal()] = after;
        }
        return before - after;
    }

    /** 恢复部位血量上限，返回实际恢复的上限；不会超过基础上限。 */
    public float restoreMaxHp(BodyPart part, float amount) {
        if (!Float.isFinite(amount) || amount <= 0.0F) {
            return 0.0F;
        }
        float before = getMaxHp(part);
        this.maxHpPenalty[part.ordinal()] = Math.max(0.0F,
                this.maxHpPenalty[part.ordinal()] - amount);
        return getMaxHp(part) - before;
    }

    public void setHp(BodyPart part, float value) {
        if (Float.isNaN(value)) {
            value = 0.0F;
        }
        this.hp[part.ordinal()] = Math.max(0.0F, Math.min(getMaxHp(part), value));
    }

    /**
     * 对指定部位造成伤害。
     *
     * @return 溢出伤害（部位归零后剩余的部分），未溢出返回 0
     */
    public float applyDamageToPart(BodyPart part, float amount) {
        if (amount <= 0.0F) {
            return 0.0F;
        }
        int index = part.ordinal();
        float current = this.hp[index];
        if (amount < current) {
            this.hp[index] = current - amount;
            return 0.0F;
        }
        this.hp[index] = 0.0F;
        return amount - current;
    }

    public void healPart(BodyPart part, float amount) {
        if (amount <= 0.0F) {
            return;
        }
        int index = part.ordinal();
        this.hp[index] = Math.min(getMaxHp(part), this.hp[index] + amount);
    }

    public boolean isBlackedOut(BodyPart part) {
        return this.hp[part.ordinal()] <= 0.0F;
    }

    public boolean isVitalPartDead() {
        return this.isBlackedOut(BodyPart.HEAD) || this.isBlackedOut(BodyPart.THORAX);
    }

    public float getTotalHp() {
        float total = 0.0F;
        for (float value : this.hp) {
            total += value;
        }
        return total;
    }

    public float getTotalMaxHp() {
        float total = 0.0F;
        for (BodyPart part : BodyPart.all()) {
            total += getMaxHp(part);
        }
        return total;
    }

    public float getHealthRatio() {
        float max = this.getTotalMaxHp();
        return max <= 0.0F ? 0.0F : this.getTotalHp() / max;
    }

    // ---------------------------------------------------------------- 状态

    public boolean hasStatus(BodyPart part, StatusType type) {
        return (this.statusMasks[type.ordinal()] & (1 << part.ordinal())) != 0;
    }

    public void setStatus(BodyPart part, StatusType type, boolean enabled) {
        if (enabled) {
            this.addStatus(part, type);
        } else {
            this.removeStatus(part, type);
        }
    }

    public void addStatus(BodyPart part, StatusType type) {
        this.statusMasks[type.ordinal()] |= 1 << part.ordinal();
    }

    public void removeStatus(BodyPart part, StatusType type) {
        this.statusMasks[type.ordinal()] &= ~(1 << part.ordinal());
    }

    public int getStatusMask(StatusType type) {
        return this.statusMasks[type.ordinal()];
    }

    public void setStatusMask(StatusType type, int mask) {
        this.statusMasks[type.ordinal()] = mask & VALID_PART_MASK;
    }

    public void clearStatus(StatusType type) {
        this.statusMasks[type.ordinal()] = 0;
    }

    public void clearStatusOnPart(BodyPart part) {
        int bit = ~(1 << part.ordinal());
        for (int i = 0; i < STATUS_COUNT; i++) {
            this.statusMasks[i] &= bit;
        }
    }

    public void clearAllStatuses() {
        Arrays.fill(this.statusMasks, 0);
    }

    public boolean hasAnyStatus(StatusType type) {
        return this.statusMasks[type.ordinal()] != 0;
    }

    public boolean hasWound(BodyPart part) {
        return this.hasStatus(part, StatusType.WOUND);
    }

    public boolean hasAnyWound() {
        return this.hasAnyStatus(StatusType.WOUND);
    }

    public boolean hasMinorBleeding(BodyPart part) {
        return this.hasStatus(part, StatusType.MINOR_BLEEDING);
    }

    public boolean hasAnyMinorBleeding() {
        return this.hasAnyStatus(StatusType.MINOR_BLEEDING);
    }

    public boolean hasMajorBleeding(BodyPart part) {
        return this.hasStatus(part, StatusType.MAJOR_BLEEDING);
    }

    public boolean hasAnyMajorBleeding() {
        return this.hasAnyStatus(StatusType.MAJOR_BLEEDING);
    }

    /** 任意部位是否有出血（小出血或大出血，不含创口）。 */
    public boolean hasAnyBleeding() {
        return this.hasAnyMinorBleeding() || this.hasAnyMajorBleeding();
    }

    /** 任意部位是否有创口/出血（会持续掉血并触发屏幕流血特效）。 */
    public boolean hasAnyBleedEffect() {
        return this.hasAnyWound() || this.hasAnyBleeding();
    }

    public boolean hasFracture() {
        return this.hasAnyStatus(StatusType.FRACTURE);
    }

    public boolean hasFracture(BodyPart part) {
        return this.hasStatus(part, StatusType.FRACTURE);
    }

    // ---------------------------------------------------------------- 部位损坏统计

    public int countBlackedArms() {
        int count = 0;
        if (this.isBlackedOut(BodyPart.LEFT_ARM)) count++;
        if (this.isBlackedOut(BodyPart.RIGHT_ARM)) count++;
        return count;
    }

    public int countBlackedLegs() {
        int count = 0;
        if (this.isBlackedOut(BodyPart.LEFT_LEG)) count++;
        if (this.isBlackedOut(BodyPart.RIGHT_LEG)) count++;
        return count;
    }

    public int countFracturedArms() {
        int count = 0;
        if (this.hasStatus(BodyPart.LEFT_ARM, StatusType.FRACTURE)) count++;
        if (this.hasStatus(BodyPart.RIGHT_ARM, StatusType.FRACTURE)) count++;
        return count;
    }

    public int countFracturedLegs() {
        int count = 0;
        if (this.hasStatus(BodyPart.LEFT_LEG, StatusType.FRACTURE)) count++;
        if (this.hasStatus(BodyPart.RIGHT_LEG, StatusType.FRACTURE)) count++;
        return count;
    }

    // ---------------------------------------------------------------- 疼痛

    public int getPainTicks() {
        return this.painTicks;
    }

    public void setPainTicks(int ticks) {
        this.painTicks = Math.max(0, ticks);
    }

    public void addPainTicks(int ticks) {
        if (ticks > 0) {
            this.painTicks = Math.max(this.painTicks, ticks);
        }
    }

    /** 部位损坏本身也会持续引发疼痛。 */
    public boolean hasBlackoutPainSource() {
        return this.countBlackedArms() > 0 || this.countBlackedLegs() > 0 || this.isBlackedOut(BodyPart.STOMACH);
    }

    public boolean isInPain() {
        return medication.strength(DrugEffect.PAIN_RELIEF) == 0 && hasPainSource();
    }

    public boolean hasPainSource() {
        return this.painTicks > 0 || this.hasFracture() || this.hasBlackoutPainSource();
    }

    // ---------------------------------------------------------------- 运行时字段

    public int getInvulnerabilityTicks() {
        return this.invulnerabilityTicks;
    }

    public void setInvulnerabilityTicks(int ticks) {
        this.invulnerabilityTicks = Math.max(0, ticks);
    }

    public float getLastDamage() {
        return this.lastDamage;
    }

    public void setLastDamage(float amount) {
        this.lastDamage = amount;
    }

    public int getBleedTimer() {
        return this.bleedTimer;
    }

    public void setBleedTimer(int ticks) {
        this.bleedTimer = ticks;
    }

    public int getStomachTimer() {
        return this.stomachTimer;
    }

    public void setStomachTimer(int ticks) {
        this.stomachTimer = ticks;
    }

    public float getPendingFallDistance() {
        return this.pendingFallDistance;
    }

    public void setPendingFallDistance(float distance) {
        this.pendingFallDistance = distance;
    }

    /** 取出并清空待结算的摔落距离；没有待结算时返回 -1。 */
    public float consumePendingFallDistance() {
        float distance = this.pendingFallDistance;
        this.pendingFallDistance = -1.0F;
        return distance;
    }

    public void setPendingFallMultiplier(float multiplier) {
        this.pendingFallMultiplier = multiplier;
    }

    /** 取出并清空待结算的摔落伤害倍率；没有待结算时返回 1。 */
    public float consumePendingFallMultiplier() {
        float multiplier = this.pendingFallMultiplier;
        this.pendingFallMultiplier = 1.0F;
        return multiplier;
    }

    // ---------------------------------------------------------------- 序列化 / 网络同步

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        for (BodyPart part : BodyPart.all()) {
            tag.putFloat("hp_" + part.getId(), this.hp[part.ordinal()]);
            tag.putFloat("max_hp_penalty_" + part.getId(), this.maxHpPenalty[part.ordinal()]);
        }
        for (StatusType type : StatusType.values()) {
            tag.putInt("status_" + type.getId(), this.statusMasks[type.ordinal()]);
        }
        tag.putInt("pain_ticks", this.painTicks);
        tag.put("medication", medication.save());
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        this.reset();
        for (BodyPart part : BodyPart.all()) {
            String key = "hp_" + part.getId();
            if (tag.contains(key)) {
                this.hp[part.ordinal()] = tag.getFloat(key);
            }
            String penaltyKey = "max_hp_penalty_" + part.getId();
            if (tag.contains(penaltyKey)) {
                this.maxHpPenalty[part.ordinal()] = tag.getFloat(penaltyKey);
            }
        }
        for (StatusType type : StatusType.values()) {
            String key = "status_" + type.getId();
            if (tag.contains(key)) {
                this.statusMasks[type.ordinal()] = tag.getInt(key);
            }
        }
        if (tag.contains("pain_ticks")) {
            this.painTicks = tag.getInt("pain_ticks");
        }
        medication.load(tag.getCompound("medication"));
        this.sanitize();
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerHealth> STREAM_CODEC =
            StreamCodec.of((buf, health) -> health.write(buf), buf -> read(buf));

    private void write(RegistryFriendlyByteBuf buf) {
        for (BodyPart part : BodyPart.all()) {
            buf.writeFloat(this.hp[part.ordinal()]);
            buf.writeFloat(this.maxHpPenalty[part.ordinal()]);
        }
        for (StatusType type : StatusType.values()) {
            buf.writeInt(this.statusMasks[type.ordinal()]);
        }
        buf.writeInt(this.painTicks);
        buf.writeNbt(medication.save());
    }

    private static PlayerHealth read(RegistryFriendlyByteBuf buf) {
        PlayerHealth health = new PlayerHealth();
        for (BodyPart part : BodyPart.all()) {
            health.hp[part.ordinal()] = buf.readFloat();
            health.maxHpPenalty[part.ordinal()] = buf.readFloat();
        }
        for (StatusType type : StatusType.values()) {
            health.statusMasks[type.ordinal()] = buf.readInt();
        }
        health.painTicks = buf.readInt();
        health.medication.load(buf.readNbt());
        health.sanitize();
        return health;
    }
}
