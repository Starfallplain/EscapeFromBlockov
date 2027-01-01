package cn.starfallplain.escapefromblockov.health;

import cn.starfallplain.escapefromblockov.Config;
import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.api.DamageResult;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 健康系统服务端核心：
 * 伤害拦截与部位分配、溢出、创口/骨折/疼痛、部位损坏惩罚、死亡与同步、ticks 持续伤害。
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class HealthManager {
    private static final ResourceLocation SPEED_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "health_speed_penalty");
    private static final ResourceLocation JUMP_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "health_jump_penalty");
    private static final ResourceLocation BREAK_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "health_break_penalty");
    private static final ResourceLocation ATTACK_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "health_attack_penalty");

    /** 通过原版 hurt 击杀玩家时置位，让伤害绕过本系统的拦截。 */
    private static int internalDamageDepth = 0;

    // ---------------------------------------------------------------- 摔落伤害标准
    /** 低于该格数不造成摔落伤害。 */
    private static final float FALL_MIN_DISTANCE = 5.0F;
    /** 该格数时每条腿承受的伤害正好等于腿的最大生命值（双腿归零/断腿）。 */
    private static final float FALL_BREAK_DISTANCE = 10.0F;
    /** 10 格以内的线性段斜率：每多摔 1 格，每条腿增加的伤害。 */
    private static final float FALL_DAMAGE_PER_BLOCK = 10.0F;
    /** 用于抵消浮点误差，保证 10 格摔落稳定触发断腿。 */
    private static final float FALL_DISTANCE_EPSILON = 0.05F;

    private HealthManager() {}

    public static PlayerHealth getHealth(Player player) {
        return player.getData(HealthAttachments.PLAYER_HEALTH.get());
    }

    public static void sync(ServerPlayer player) {
        player.syncData(HealthAttachments.PLAYER_HEALTH.get());
    }

    // ---------------------------------------------------------------- 事件入口

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (internalDamageDepth > 0) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        DamageSource source = event.getSource();
        // /kill、虚空、generic_kill 等直接放行给原版处理
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        float amount = event.getAmount();
        if (amount <= 0.0F) {
            return;
        }
        // 取消原版扣血，由部位系统接管
        event.setCanceled(true);

        PlayerHealth health = getHealth(player);
        if (health.isVitalPartDead()) {
            killPlayer(player, source);
            return;
        }

        DamageCategory category = DamageCategory.from(source);
        if (category == DamageCategory.FALL) {
            // 摔落伤害改为按摔落距离计算，双腿同时扣血，不参与普通无敌帧结算
            float fallDistance = health.consumePendingFallDistance();
            float fallMultiplier = health.consumePendingFallMultiplier();
            if (fallDistance < 0.0F) {
                // 没有经过 LivingFallEvent（例如其他模组直接造成 fall 伤害）时退回玩家当前摔落距离
                fallDistance = Math.max(0.0F, player.fallDistance);
                fallMultiplier = 1.0F;
            }
            float damagePerLeg = fallDamagePerLeg(fallDistance, fallMultiplier, amount);
            if (damagePerLeg <= 0.0F) {
                return;
            }
            boolean lethal = applyFallDamage(player, health, source, damagePerLeg);
            if (!lethal) {
                applyFeedback(player, source);
            }
            return;
        }

        // 复刻原版无敌帧：10 tick 内只结算超出上次伤害的部分
        if (health.getInvulnerabilityTicks() > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
            float previous = health.getLastDamage();
            if (amount <= previous) {
                return;
            }
            health.setLastDamage(amount);
            amount -= previous;
        } else {
            health.setLastDamage(amount);
            health.setInvulnerabilityTicks(20);
        }

        amount *= 1 - health.medication().strength(DrugEffect.RESISTANCE) / 100f;
        if (amount <= 0) return;
        boolean lethal = applyHit(player, health, source, amount, category);
        if (!lethal) {
            applyFeedback(player, source);
        }
    }

    /**
     * 记录 NeoForge 摔落事件中最终生效的摔落距离，供后续伤害结算使用。
     * 放在最低优先级以读取其他模组修改后的距离；被取消时清空待结算值。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onLivingFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerHealth health = getHealth(player);
            health.setPendingFallDistance(event.isCanceled() ? -1.0F : event.getDistance());
            health.setPendingFallMultiplier(event.isCanceled() ? 1.0F : event.getDamageMultiplier());
        }
    }

    /** 完全屏蔽玩家的原版回血（自然恢复、饱和恢复、再生药水等）。 */
    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof Player) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refreshPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refreshPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isDeadOrDying()) {
            return;
        }
        if (player.isCreative() || player.isSpectator()) {
            clearPenalties(player);
            return;
        }

        PlayerHealth health = getHealth(player);
        boolean changed = health.medication().tick(health);
        if (health.blocksSprint() && player.isSprinting()) {
            player.setSprinting(false);
        }

        if (health.getInvulnerabilityTicks() > 0) {
            health.setInvulnerabilityTicks(health.getInvulnerabilityTicks() - 1);
        }
        if (health.getPainTicks() > 0) {
            health.setPainTicks(health.getPainTicks() - 1);
            if (health.getPainTicks() == 0) {
                changed = true;
            }
        }

        // 创口/小出血/大出血：每秒结算一次，受影响部位按状态累加持续掉血
        health.setBleedTimer(health.getBleedTimer() + 1);
        if (health.getBleedTimer() >= 20) {
            health.setBleedTimer(0);
            if (health.hasAnyBleedEffect()) {
                changed = true;
                if (applyBleedTick(player, health)) {
                    return;
                }
            }
        }

        // 胃部部位损坏：周期性掉血（溢出的 70% 会打到胸部），未来能量/水分系统的扩展点也在这里
        if (health.isBlackedOut(BodyPart.STOMACH)) {
            health.setStomachTimer(health.getStomachTimer() + 1);
            if (health.getStomachTimer() >= Config.STOMACH_BLACKOUT_INTERVAL_TICKS.get()) {
                health.setStomachTimer(0);
                changed = true;
                float damage = Config.STOMACH_BLACKOUT_DAMAGE.get().floatValue();
                if (applyDot(player, BodyPart.STOMACH, damage, player.damageSources().generic())) {
                    return;
                }
            }
        } else if (health.getStomachTimer() != 0) {
            health.setStomachTimer(0);
        }

        applyPenalties(player, health);
        if (changed) {
            applyVanillaHealth(player, health);
            sync(player);
        }
    }

    // ---------------------------------------------------------------- 命中结算

    /**
     * 结算一次命中。
     *
     * @return 玩家是否因此死亡
     */
    private static boolean applyHit(ServerPlayer player, PlayerHealth health, DamageSource source, float amount, DamageCategory category) {
        BodyPart part = HitLocationResolver.resolve(player, source);
        return applyHitAt(player, health, source, amount, category, part);
    }

    /** Applies an already-resolved body-part hit (used by the TaCZ impact bridge). */
    public static boolean applyGunHit(ServerPlayer player, BodyPart part, float amount, DamageSource source) {
        if (player == null || part == null || amount <= 0.0F || player.isDeadOrDying()) {
            return player != null && player.isDeadOrDying();
        }
        PlayerHealth health = getHealth(player);
        if (health.isVitalPartDead()) {
            killPlayer(player, source);
            return true;
        }
        float adjusted = amount * (1.0F - health.medication().strength(DrugEffect.RESISTANCE) / 100.0F);
        if (adjusted <= 0.0F) return false;
        boolean lethal = applyHitAt(player, health, source, adjusted, DamageCategory.PROJECTILE, part);
        if (!lethal) applyFeedback(player, source);
        return lethal;
    }

    private static boolean applyHitAt(ServerPlayer player, PlayerHealth health, DamageSource source,
                                      float amount, DamageCategory category, BodyPart part) {

        float overflow = health.applyDamageToPart(part, amount);
        clearBleedStatusesIfBlacked(health, part);

        // 非致命部位归零后，溢出伤害按倍率转嫁给胸部
        if (overflow > 0.0F && !part.isVital()) {
            float spill = overflow * Config.OVERFLOW_DAMAGE_MULTIPLIER.get().floatValue();
            health.applyDamageToPart(BodyPart.THORAX, spill);
            clearBleedStatusesIfBlacked(health, BodyPart.THORAX);
        }

        if (health.isVitalPartDead()) {
            killPlayer(player, source);
            return true;
        }

        if (!health.isBlackedOut(part)) {
            rollStatuses(player, health, part, category, amount);
        }

        syncDerived(player, health);
        return false;
    }

    private static void rollStatuses(ServerPlayer player, PlayerHealth health, BodyPart part, DamageCategory category, float amount) {
        if (amount < 1.0F) {
            return;
        }
        RandomSource random = player.getRandom();

        // 创口：命中后概率留下持续缓慢掉血的创口
        float woundChance = switch (category) {
            case PROJECTILE -> 0.45F;
            case EXPLOSION -> 0.35F;
            case MELEE -> amount >= 6.0F ? 0.20F : 0.08F;
            case FIRE, FALL, ENVIRONMENTAL -> 0.0F;
            case OTHER -> 0.05F;
        };
        if (random.nextFloat() < woundChance) {
            health.addStatus(part, StatusType.WOUND);
        }

        // 大出血 / 小出血：同一击二者互斥（先掷大出血，未命中再掷小出血）
        float majorBleedingChance = switch (category) {
            case PROJECTILE -> 0.18F;
            case EXPLOSION -> 0.25F;
            case MELEE -> amount >= 8.0F ? 0.08F : 0.0F;
            case OTHER -> 0.03F;
            default -> 0.0F;
        };
        if (health.medication().strength(DrugEffect.CLOTTING) > 0) {
            // 只预防新出血，骨折和创口仍独立投掷。
        } else if (random.nextFloat() < majorBleedingChance) {
            health.addStatus(part, StatusType.MAJOR_BLEEDING);
        } else {
            float minorBleedingChance = switch (category) {
                case PROJECTILE -> 0.30F;
                case EXPLOSION -> 0.25F;
                case MELEE -> 0.25F;
                case OTHER -> 0.08F;
                default -> 0.0F;
            };
            if (random.nextFloat() < minorBleedingChance) {
                health.addStatus(part, StatusType.MINOR_BLEEDING);
            }
        }

        // 骨折只发生在四肢（摔落骨折已由 applyFallDamage 单独处理）
        if (part.isArm() || part.isLeg()) {
            float fractureChance = switch (category) {
                case EXPLOSION -> 0.45F;
                case MELEE -> amount >= 8.0F ? 0.25F : amount >= 4.0F ? 0.10F : 0.0F;
                default -> 0.0F;
            };
            if (fractureChance > 0.0F && random.nextFloat() < fractureChance) {
                health.addStatus(part, StatusType.FRACTURE);
                health.addPainTicks(Config.PAIN_TICKS_ON_FRACTURE.get());
            }
        }
    }

    // ---------------------------------------------------------------- 摔落伤害

    /**
     * 每条腿的摔落伤害（分段线性函数）：
     * 5 格起受伤（15 点），5~10 格每多 1 格 +10 点；10 格正好 65 点（腿部最大生命值，断腿）；
     * 超过 10 格后每多 1 格 +6.5 点。溢出依次经过胃部与胸部，约 30 格才会致命。
     * 同时乘以本次落地事件的伤害倍率（例如干草块会降低伤害）。
     */
    public static float fallDamagePerLeg(float distance, float multiplier, float fallbackVanillaAmount) {
        if (distance < FALL_MIN_DISTANCE) {
            // 兜底：完全拿不到摔落距离时，按本次 fall 伤害事件的原版数值分摊到双腿
            if (distance <= 0.0F && fallbackVanillaAmount > 0.0F) {
                return fallbackVanillaAmount * 0.5F;
            }
            return 0.0F;
        }
        float safeMultiplier = Math.max(0.0F, multiplier);
        // 超过断腿高度后斜率放缓，每多 1 格每条腿 +6.5。
        float postBreakPerBlock = 6.5F;
        float legMaxHp = BodyPart.LEFT_LEG.getMaxHp();
        float overBreak = distance - FALL_BREAK_DISTANCE;
        float baseDamage = overBreak <= 0.0F
                ? legMaxHp + overBreak * FALL_DAMAGE_PER_BLOCK
                : legMaxHp + overBreak * postBreakPerBlock;
        if (distance >= FALL_BREAK_DISTANCE - FALL_DISTANCE_EPSILON && safeMultiplier >= 0.999F) {
            baseDamage = Math.max(baseDamage, legMaxHp);
        }
        return Math.max(0.0F, baseDamage * safeMultiplier);
    }

    /**
     * 结算摔落伤害：两条腿同时扣除相同伤害，腿部溢出先进入胃部，胃部溢出再进入胸部。
     * 每腿骨折概率按实际伤害计算。普通地面 5 格约 10%，9 格约 82%，10 格起必定骨折。
     *
     * @return 玩家是否因此死亡
     */
    private static boolean applyFallDamage(ServerPlayer player, PlayerHealth health, DamageSource source, float damagePerLeg) {
        float fractureChance = fallFractureChance(damagePerLeg);
        float legOverflow = 0.0F;
        boolean fractured = false;

        for (BodyPart leg : new BodyPart[] {BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG}) {
            float overflow = health.applyDamageToPart(leg, damagePerLeg);
            legOverflow += overflow;
            clearBleedStatusesIfBlacked(health, leg);
            if (fractureChance > 0.0F && player.getRandom().nextFloat() < fractureChance) {
                health.addStatus(leg, StatusType.FRACTURE);
                fractured = true;
            }
        }
        if (fractured) {
            health.addPainTicks(Config.PAIN_TICKS_ON_FRACTURE.get());
        }

        if (legOverflow > 0.0F) {
            float toStomach = legOverflow * Config.FALL_LEG_OVERFLOW_MULTIPLIER.get().floatValue();
            float stomachOverflow = health.applyDamageToPart(BodyPart.STOMACH, toStomach);
            clearBleedStatusesIfBlacked(health, BodyPart.STOMACH);
            if (stomachOverflow > 0.0F) {
                float toThorax = stomachOverflow * Config.FALL_STOMACH_OVERFLOW_MULTIPLIER.get().floatValue();
                health.applyDamageToPart(BodyPart.THORAX, toThorax);
                clearBleedStatusesIfBlacked(health, BodyPart.THORAX);
            }
        }

        if (health.isVitalPartDead()) {
            killPlayer(player, source);
            return true;
        }
        syncDerived(player, health);
        return false;
    }

    /** 每腿实际伤害从 15 到 65 时，骨折概率从 10% 线性升至 100%。 */
    public static float fallFractureChance(float damagePerLeg) {
        if (damagePerLeg < 15.0F) {
            return 0.0F;
        }
        float progress = Math.clamp((damagePerLeg - 15.0F) / 50.0F, 0.0F, 1.0F);
        return 0.10F + 0.90F * progress;
    }

    /** 供外部/API 使用：按摔落格数直接结算摔落伤害（落地倍率 1.0）。@return 玩家是否死亡 */
    public static boolean applyFallDamageFromDistance(ServerPlayer player, float distanceBlocks) {
        float damagePerLeg = fallDamagePerLeg(distanceBlocks, 1.0F, 0.0F);
        if (damagePerLeg <= 0.0F || player.isDeadOrDying()) {
            return false;
        }
        return applyFallDamage(player, getHealth(player), player.damageSources().fall(), damagePerLeg);
    }

    private static void clearBleedStatusesIfBlacked(PlayerHealth health, BodyPart part) {
        if (!health.isBlackedOut(part)) {
            return;
        }
        for (StatusType type : StatusType.values()) {
            if (type.isWoundOrBleeding()) {
                health.removeStatus(part, type);
            }
        }
    }

    /** 通过取消反馈后的手动补充：受击动画/音效交给原版 ClientboundDamageEventPacket，击退手动补上。 */
    private static void applyFeedback(ServerPlayer player, DamageSource source) {
        player.level().broadcastDamageEvent(player, source);
        if (source.is(DamageTypeTags.NO_KNOCKBACK)) {
            return;
        }
        Vec3 sourcePos = source.getSourcePosition();
        double dx = 0.0D;
        double dz = 0.0D;
        if (sourcePos != null) {
            dx = sourcePos.x - player.getX();
            dz = sourcePos.z - player.getZ();
        }
        if (dx != 0.0D || dz != 0.0D) {
            player.knockback(0.4D, dx, dz);
        }
    }

    // ---------------------------------------------------------------- 持续伤害

    /** 创口/出血持续掉血：每秒对每个受影响的部位按状态累加伤害。@return 玩家是否死亡 */
    private static boolean applyBleedTick(ServerPlayer player, PlayerHealth health) {
        float woundDamage = Config.WOUND_DAMAGE_PER_SECOND.get().floatValue();
        float minorDamage = Config.MINOR_BLEEDING_DAMAGE_PER_SECOND.get().floatValue();
        float majorDamage = Config.MAJOR_BLEEDING_DAMAGE_PER_SECOND.get().floatValue();
        DamageSource source = player.damageSources().generic();
        for (BodyPart part : BodyPart.all()) {
            float damage = 0.0F;
            if (health.hasStatus(part, StatusType.WOUND)) {
                damage += woundDamage;
            }
            if (health.hasStatus(part, StatusType.MINOR_BLEEDING)) {
                damage += minorDamage;
            }
            if (health.hasStatus(part, StatusType.MAJOR_BLEEDING)) {
                damage += majorDamage;
            }
            if (damage <= 0.0F) {
                continue;
            }
            if (applyDot(player, part, damage, source)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 对单个部位施加持续伤害（不走随机创口/骨折判定）。
     *
     * @return 玩家是否死亡
     */
    private static boolean applyDot(ServerPlayer player, BodyPart part, float amount, DamageSource source) {
        return damagePartDirect(player, part, amount, source).lethal();
    }

    /**
     * 公共 API / 内部持续伤害使用的底层入口：
     * 直接对指定部位造成伤害，正常处理溢出到胸部、部位损坏清除创口、头/胸致死与原版血条/惩罚同步。
     * 不会掷随机创口或骨折；如需附加状态请调用 {@code HealthApi.addStatus}。
     */
    public static DamageResult damagePartDirect(ServerPlayer player, BodyPart part, float amount, DamageSource source) {
        if (part == null || amount <= 0.0F || player.isDeadOrDying()) {
            return new DamageResult(part, Math.max(amount, 0.0F), 0.0F, 0.0F, false);
        }
        PlayerHealth health = getHealth(player);
        float hpBefore = health.getHp(part);
        float overflow = health.applyDamageToPart(part, amount);
        float hpLost = hpBefore - health.getHp(part);
        clearBleedStatusesIfBlacked(health, part);

        float spillToThorax = 0.0F;
        if (overflow > 0.0F && !part.isVital()) {
            spillToThorax = overflow * Config.OVERFLOW_DAMAGE_MULTIPLIER.get().floatValue();
            health.applyDamageToPart(BodyPart.THORAX, spillToThorax);
            clearBleedStatusesIfBlacked(health, BodyPart.THORAX);
        }

        if (health.isVitalPartDead()) {
            DamageResult result = new DamageResult(part, amount, hpLost, spillToThorax, true);
            killPlayer(player, source);
            return result;
        }
        syncDerived(player, health);
        return new DamageResult(part, amount, hpLost, spillToThorax, false);
    }

    // ---------------------------------------------------------------- 死亡

    /**
     * 用原版 hurt 流程击杀玩家，保留死亡消息、掉落、统计等原版行为。
     * 通过 internalDamageDepth 让这次伤害正常落到原版逻辑上。
     */
    private static void killPlayer(ServerPlayer player, DamageSource source) {
        PlayerHealth health = getHealth(player);
        internalDamageDepth++;
        try {
            player.hurt(source, player.getMaxHealth() * 10.0F + 1000.0F);
        } finally {
            internalDamageDepth--;
        }
        if (!player.isDeadOrDying() && !player.isRemoved()) {
            // 图腾等保命手段生效时，把致命部位抢救到 1 点，避免卡在濒死状态
            if (health.getHp(BodyPart.HEAD) <= 0.0F) {
                health.setHp(BodyPart.HEAD, 1.0F);
            }
            if (health.getHp(BodyPart.THORAX) <= 0.0F) {
                health.setHp(BodyPart.THORAX, 1.0F);
            }
            syncDerived(player, health);
        }
    }

    // ---------------------------------------------------------------- 原版血条 / 属性惩罚

    /** 根据当前健康数据刷新原版血条比例、属性惩罚，并把最新数据同步给客户端。 */
    public static void syncDerived(ServerPlayer player, PlayerHealth health) {
        applyVanillaHealth(player, health);
        applyPenalties(player, health);
        sync(player);
    }

    /** 将 7 部位总血量比例映射回原版 0~20 血条，保证其他模组读取 getHealth() 时数值合理。 */
    public static void applyVanillaHealth(ServerPlayer player, PlayerHealth health) {
        float maxHealth = player.getMaxHealth();
        float ratio = health.getHealthRatio();
        float vanillaHealth = ratio >= 0.9999F ? maxHealth : Math.max(1.0F, maxHealth * ratio);
        vanillaHealth = Math.min(maxHealth, vanillaHealth);
        if (Math.abs(player.getHealth() - vanillaHealth) > 1.0E-4F) {
            player.setHealth(vanillaHealth);
        }
    }

    public static void applyPenalties(ServerPlayer player, PlayerHealth health) {
        int blackedLegs = health.countBlackedLegs();
        int blackedArms = health.countBlackedArms();
        int fracturedLegs = health.countFracturedLegs();
        int fracturedArms = health.countFracturedArms();
        boolean pain = health.isInPain();
        Medication meds = health.medication();

        double movementPenalty = blackedLegs * Config.BLACKOUT_LEG_MOVEMENT_PENALTY.get()
                + fracturedLegs * Config.FRACTURE_LEG_MOVEMENT_PENALTY.get()
                + (pain ? Config.PAIN_MOVEMENT_PENALTY.get() : 0.0D);
        double jumpPenalty = blackedLegs * Config.BLACKOUT_LEG_JUMP_PENALTY.get()
                + fracturedLegs * Config.FRACTURE_LEG_JUMP_PENALTY.get();
        double breakPenalty = blackedArms * Config.BLACKOUT_ARM_BREAK_PENALTY.get()
                + fracturedArms * Config.FRACTURE_ARM_BREAK_PENALTY.get()
                + (pain ? Config.PAIN_WORK_PENALTY.get() : 0.0D);
        double attackPenalty = blackedArms * Config.BLACKOUT_ARM_ATTACK_SPEED_PENALTY.get()
                + (pain ? Config.PAIN_WORK_PENALTY.get() : 0.0D);

        setPenalty(player, Attributes.MOVEMENT_SPEED, SPEED_MODIFIER_ID, movementPenalty
                + (meds.strength(DrugEffect.SLOWNESS) - meds.strength(DrugEffect.SPEED)) / 100.0);
        setPenalty(player, Attributes.JUMP_STRENGTH, JUMP_MODIFIER_ID, jumpPenalty - meds.strength(DrugEffect.AGILITY) / 100.0);
        setPenalty(player, Attributes.BLOCK_BREAK_SPEED, BREAK_MODIFIER_ID, breakPenalty + (meds.strength(DrugEffect.FATIGUE) - meds.strength(DrugEffect.STRENGTH)) / 100.0);
        setPenalty(player, Attributes.ATTACK_SPEED, ATTACK_MODIFIER_ID, attackPenalty + (meds.strength(DrugEffect.FATIGUE) - meds.strength(DrugEffect.STRENGTH)) / 100.0);
    }

    public static void clearPenalties(ServerPlayer player) {
        setPenalty(player, Attributes.MOVEMENT_SPEED, SPEED_MODIFIER_ID, 0.0D);
        setPenalty(player, Attributes.JUMP_STRENGTH, JUMP_MODIFIER_ID, 0.0D);
        setPenalty(player, Attributes.BLOCK_BREAK_SPEED, BREAK_MODIFIER_ID, 0.0D);
        setPenalty(player, Attributes.ATTACK_SPEED, ATTACK_MODIFIER_ID, 0.0D);
    }

    private static void setPenalty(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double penalty) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        double clamped = -Math.min(Math.max(penalty, -1.0D), 0.95D);
        AttributeModifier existing = instance.getModifier(id);
        if (Math.abs(clamped) < 0.0001D) {
            if (existing != null) {
                instance.removeModifier(id);
            }
            return;
        }
        if (existing != null && Math.abs(existing.amount() - clamped) < 0.0001D) {
            return;
        }
        if (existing != null) {
            instance.removeModifier(id);
        }
        instance.addTransientModifier(new AttributeModifier(id, clamped, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    // ---------------------------------------------------------------- 登录 / 重生

    private static void refreshPlayer(ServerPlayer player) {
        PlayerHealth health = getHealth(player);
        health.sanitize();
        syncDerived(player, health);
    }

    // ---------------------------------------------------------------- 调试用

    /** 调试命令 /efbhealth damage 使用：直接扣部位血量并可致死，不掷随机创口/骨折。 */
    public static boolean debugDamage(ServerPlayer player, BodyPart part, float amount) {
        return damagePartDirect(player, part, amount, player.damageSources().generic()).lethal();
    }
}
