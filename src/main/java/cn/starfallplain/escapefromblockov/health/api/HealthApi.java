package cn.starfallplain.escapefromblockov.health.api;

import cn.starfallplain.escapefromblockov.Config;
import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.DrugEffect;
import cn.starfallplain.escapefromblockov.health.HealthManager;
import cn.starfallplain.escapefromblockov.health.PlayerHealth;
import cn.starfallplain.escapefromblockov.health.StatusType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/**
 * 健康系统公共 API。
 *
 * <p>读取方法在客户端与服务端都可以调用（客户端读取同步下来的玩家数据）；
 * 写入方法只对服务端 {@link ServerPlayer} 生效，客户端或其他实体调用时安全地返回 {@code false} / 空结果。
 * 写入方法会自动维护溢出伤害、损坏清创口、死亡、原版血条映射、属性惩罚以及客户端同步。
 *
 * <p>完整说明与示例见项目根目录 {@code HEALTH_API.md}。
 */
public final class HealthApi {
    private HealthApi() {}

    /** Null target requests automatic selection. Only the server commits a locked target. */
    public static Treatment.Result preview(Player player, Treatment treatment, BodyPart target, int available) {
        return treatment.preview(getData(player), target, available);
    }

    public static Treatment.Result treat(ServerPlayer player, Treatment treatment, BodyPart target,
                                         int available, String source) {
        if (player.isDeadOrDying() || (target == null) != treatment.systemic()) return Treatment.NONE;
        PlayerHealth health = getData(player);
        var result = treatment.preview(health, target, available);
        if (!result.valid()) return result;
        if (target != null) {
            result.removed().forEach(status -> health.removeStatus(target, status));
            if (treatment.repair() > 0) {
                if (treatment.maxHpPenalty() > 0) {
                    health.reduceMaxHp(target, treatment.maxHpPenalty());
                }
                health.setHp(target, Math.min(1.0F, health.getMaxHp(target)));
            } else {
                health.healPart(target, result.restored());
            }
        }
        result.applied().forEach(dose -> health.medication().apply(dose, source));
        HealthManager.syncDerived(player, health);
        return result;
    }

    public static int effectStrength(Player player, DrugEffect effect) {
        return getData(player).medication().strength(effect);
    }

    public static boolean applyEffect(ServerPlayer player, DrugEffect.Dose dose, String source) {
        PlayerHealth health = getData(player);
        if (player.isDeadOrDying() || !health.medication().apply(dose, source)) return false;
        HealthManager.syncDerived(player, health);
        return true;
    }

    public static boolean removeEffect(ServerPlayer player, DrugEffect effect) {
        PlayerHealth health = getData(player);
        if (!health.medication().remove(effect)) return false;
        HealthManager.syncDerived(player, health);
        return true;
    }

    // ================================================================ 读取（双端可用）

    /**
     * 返回玩家当前的健康数据对象。只应用于读取；直接修改不会触发惩罚/同步，
     * 写入请使用本类提供的写入方法。
     */
    public static PlayerHealth getData(Player player) {
        return HealthManager.getHealth(player);
    }

    public static float getPartHp(Player player, BodyPart part) {
        return getData(player).getHp(part);
    }

    public static float getPartMaxHp(BodyPart part) {
        return part.getMaxHp();
    }

    /** 当前有效血量上限（包含手术等造成的上限损失）。 */
    public static float getPartMaxHp(Player player, BodyPart part) {
        return getData(player).getMaxHp(part);
    }

    public static float getPartMaxHpPenalty(Player player, BodyPart part) {
        return getData(player).getMaxHpPenalty(part);
    }

    public static float getTotalHp(Player player) {
        return getData(player).getTotalHp();
    }

    public static float getTotalMaxHp() {
        float total = 0.0F;
        for (BodyPart part : BodyPart.all()) {
            total += part.getMaxHp();
        }
        return total;
    }

    public static float getTotalMaxHp(Player player) {
        return getData(player).getTotalMaxHp();
    }

    public static float getHealthRatio(Player player) {
        return getData(player).getHealthRatio();
    }

    public static boolean isBlackedOut(Player player, BodyPart part) {
        return getData(player).isBlackedOut(part);
    }

    public static boolean isVitalPartDead(Player player) {
        return getData(player).isVitalPartDead();
    }

    public static boolean hasStatus(Player player, BodyPart part, StatusType type) {
        return getData(player).hasStatus(part, type);
    }

    public static boolean hasWound(Player player, BodyPart part) {
        return getData(player).hasWound(part);
    }

    public static boolean hasAnyWound(Player player) {
        return getData(player).hasAnyWound();
    }

    public static boolean hasMinorBleeding(Player player, BodyPart part) {
        return getData(player).hasMinorBleeding(part);
    }

    public static boolean hasAnyMinorBleeding(Player player) {
        return getData(player).hasAnyMinorBleeding();
    }

    public static boolean hasMajorBleeding(Player player, BodyPart part) {
        return getData(player).hasMajorBleeding(part);
    }

    public static boolean hasAnyMajorBleeding(Player player) {
        return getData(player).hasAnyMajorBleeding();
    }

    /** 任意部位是否有出血（小出血或大出血，不含创口）。 */
    public static boolean hasAnyBleeding(Player player) {
        return getData(player).hasAnyBleeding();
    }

    public static boolean hasFracture(Player player, BodyPart part) {
        return getData(player).hasFracture(part);
    }

    public static boolean hasAnyFracture(Player player) {
        return getData(player).hasFracture();
    }

    public static boolean isInPain(Player player) {
        return getData(player).isInPain();
    }

    public static int getPainTicks(Player player) {
        return getData(player).getPainTicks();
    }

    // ================================================================ 写入（仅服务端生效）

    /**
     * 直接对指定部位造成伤害：正常计算溢出到胸部、头/胸致死、损坏清除创口、惩罚与原版血条刷新、同步客户端。
     * 不会掷随机创口/骨折；如需附加状态请调用 {@link #addStatus}。
     *
     * @param source 伤害来源，用于死亡消息与反馈；为 {@code null} 时退回通用伤害来源
     */
    public static DamageResult damagePart(Player player, BodyPart part, float amount, DamageSource source) {
        if (!(player instanceof ServerPlayer serverPlayer) || part == null || amount <= 0.0F || serverPlayer.isDeadOrDying()) {
            return new DamageResult(part, Math.max(amount, 0.0F), 0.0F, 0.0F, false);
        }
        DamageSource actualSource = source != null ? source : serverPlayer.damageSources().generic();
        return HealthManager.damagePartDirect(serverPlayer, part, amount, actualSource);
    }

    /** 恢复指定部位的生命值（不会清除创口/骨折/疼痛状态）。@return 血量是否发生变化 */
    public static boolean healPart(Player player, BodyPart part, float amount) {
        if (!(player instanceof ServerPlayer serverPlayer) || part == null || amount <= 0.0F || serverPlayer.isDeadOrDying()) {
            return false;
        }
        PlayerHealth health = HealthManager.getHealth(serverPlayer);
        float before = health.getHp(part);
        health.healPart(part, amount);
        if (health.getHp(part) <= before) {
            return false;
        }
        HealthManager.syncDerived(serverPlayer, health);
        return true;
    }

    /** 恢复全部部位的生命值（不会清除创口/骨折/疼痛状态）。@return 是否有部位血量发生变化 */
    public static boolean healAll(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.isDeadOrDying()) {
            return false;
        }
        PlayerHealth health = HealthManager.getHealth(serverPlayer);
        boolean changed = false;
        for (BodyPart part : BodyPart.all()) {
            float before = health.getHp(part);
            health.healPart(part, health.getMaxHp(part));
            changed |= health.getHp(part) > before;
        }
        if (changed) {
            HealthManager.syncDerived(serverPlayer, health);
        }
        return changed;
    }

    /** 重置健康数据为满血并清空全部状态与疼痛（等同死亡重生后的初始状态）。 */
    public static boolean reset(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.isDeadOrDying()) {
            return false;
        }
        PlayerHealth health = HealthManager.getHealth(serverPlayer);
        health.reset();
        HealthManager.syncDerived(serverPlayer, health);
        return true;
    }

    /** 服务端 API：永久扣除部位血量上限，返回实际扣除值；上限最低保留 1。 */
    public static float reduceMaxHp(Player player, BodyPart part, float amount) {
        if (!(player instanceof ServerPlayer serverPlayer) || part == null || amount <= 0.0F
                || serverPlayer.isDeadOrDying()) {
            return 0.0F;
        }
        PlayerHealth health = getData(serverPlayer);
        float lost = health.reduceMaxHp(part, amount);
        if (lost > 0.0F) {
            HealthManager.syncDerived(serverPlayer, health);
        }
        return lost;
    }

    /** 服务端 API：恢复部位血量上限（不会超过基础上限），返回实际恢复值。 */
    public static float restoreMaxHp(Player player, BodyPart part, float amount) {
        if (!(player instanceof ServerPlayer serverPlayer) || part == null || amount <= 0.0F
                || serverPlayer.isDeadOrDying()) {
            return 0.0F;
        }
        PlayerHealth health = getData(serverPlayer);
        float restored = health.restoreMaxHp(part, amount);
        if (restored > 0.0F) {
            HealthManager.syncDerived(serverPlayer, health);
        }
        return restored;
    }

    /**
     * 为指定部位添加状态。
     * 添加 {@link StatusType#FRACTURE} 时会附带疼痛计时并立即关闭奔跑；
     * 创口/出血类状态（{@link StatusType#WOUND}、{@link StatusType#MINOR_BLEEDING}、{@link StatusType#MAJOR_BLEEDING}）
     * 不能添加到已损坏的部位。
     *
     * @return 该状态是否是新添加的（已存在返回 {@code false}，但仍会刷新骨折疼痛等副作用）
     */
    public static boolean addStatus(Player player, BodyPart part, StatusType type) {
        if (!(player instanceof ServerPlayer serverPlayer) || part == null || type == null || serverPlayer.isDeadOrDying()) {
            return false;
        }
        PlayerHealth health = HealthManager.getHealth(serverPlayer);
        if (type.isWoundOrBleeding() && health.isBlackedOut(part)) {
            return false;
        }
        boolean changed = !health.hasStatus(part, type);
        health.addStatus(part, type);
        if (type == StatusType.FRACTURE) {
            health.addPainTicks(Config.PAIN_TICKS_ON_FRACTURE.get());
            if (health.blocksSprint()) serverPlayer.setSprinting(false);
        }
        HealthManager.syncDerived(serverPlayer, health);
        return changed;
    }

    /** 移除指定部位的某个状态。@return 该状态是否原本存在 */
    public static boolean removeStatus(Player player, BodyPart part, StatusType type) {
        if (!(player instanceof ServerPlayer serverPlayer) || part == null || type == null) {
            return false;
        }
        PlayerHealth health = HealthManager.getHealth(serverPlayer);
        if (!health.hasStatus(part, type)) {
            return false;
        }
        health.removeStatus(part, type);
        HealthManager.syncDerived(serverPlayer, health);
        return true;
    }

    /** 清除指定部位上的全部状态。@return 是否确实清除了至少一个状态 */
    public static boolean clearStatuses(Player player, BodyPart part) {
        if (!(player instanceof ServerPlayer serverPlayer) || part == null) {
            return false;
        }
        PlayerHealth health = HealthManager.getHealth(serverPlayer);
        boolean changed = false;
        for (StatusType type : StatusType.values()) {
            changed |= health.hasStatus(part, type);
        }
        if (!changed) {
            return false;
        }
        health.clearStatusOnPart(part);
        HealthManager.syncDerived(serverPlayer, health);
        return true;
    }

    /** 清除全部状态与疼痛计时。@return 是否有内容被清除 */
    public static boolean clearAllStatuses(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        PlayerHealth health = HealthManager.getHealth(serverPlayer);
        boolean changed = health.getPainTicks() > 0;
        for (StatusType type : StatusType.values()) {
            changed |= health.hasAnyStatus(type);
        }
        health.clearAllStatuses();
        health.setPainTicks(0);
        if (changed) {
            HealthManager.syncDerived(serverPlayer, health);
        }
        return changed;
    }

    /** 延长临时疼痛计时（取当前值与传入值中的较大者）。@return 疼痛计时是否增加 */
    public static boolean addPainTicks(Player player, int ticks) {
        if (!(player instanceof ServerPlayer serverPlayer) || ticks <= 0 || serverPlayer.isDeadOrDying()) {
            return false;
        }
        PlayerHealth health = HealthManager.getHealth(serverPlayer);
        int before = health.getPainTicks();
        health.addPainTicks(ticks);
        if (health.getPainTicks() <= before) {
            return false;
        }
        HealthManager.syncDerived(serverPlayer, health);
        return true;
    }

    /** 清除临时疼痛计时（骨折/损坏导致的持续性疼痛仍然存在，直到对应状态被移除）。 */
    public static boolean clearPain(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        PlayerHealth health = HealthManager.getHealth(serverPlayer);
        if (health.getPainTicks() <= 0) {
            return false;
        }
        health.setPainTicks(0);
        HealthManager.syncDerived(serverPlayer, health);
        return true;
    }

    /**
     * 按摔落格数直接结算一次摔落伤害（两条腿同时扣血，倍率 1.0，与内部摔落公式一致）。
     *
     * @return 玩家是否因此死亡
     */
    public static boolean applyFallDamage(Player player, float distanceBlocks) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.isDeadOrDying()) {
            return false;
        }
        return HealthManager.applyFallDamageFromDistance(serverPlayer, distanceBlocks);
    }

    /** 强制刷新派生状态（原版血条映射、属性惩罚）并把健康数据同步给客户端。 */
    public static void sync(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            HealthManager.syncDerived(serverPlayer, HealthManager.getHealth(serverPlayer));
        }
    }
}
