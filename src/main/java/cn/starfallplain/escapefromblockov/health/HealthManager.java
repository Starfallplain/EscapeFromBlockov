package cn.starfallplain.escapefromblockov.health;

import cn.starfallplain.escapefromblockov.Config;
import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 健康系统服务端核心：
 * 伤害拦截与部位分配、溢出、出血/骨折/疼痛、黑肢惩罚、死亡与同步、ticks 持续伤害。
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

        boolean lethal = applyHit(player, health, source, amount);
        if (!lethal) {
            applyFeedback(player, source);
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
        boolean changed = false;

        if (health.getInvulnerabilityTicks() > 0) {
            health.setInvulnerabilityTicks(health.getInvulnerabilityTicks() - 1);
        }
        if (health.getPainTicks() > 0) {
            health.setPainTicks(health.getPainTicks() - 1);
            if (health.getPainTicks() == 0) {
                changed = true;
            }
        }

        // 出血：每秒结算一次
        health.setBleedingTimer(health.getBleedingTimer() + 1);
        if (health.getBleedingTimer() >= 20) {
            health.setBleedingTimer(0);
            if (health.hasAnyBleeding()) {
                changed = true;
                if (applyBleedingTick(player, health)) {
                    return;
                }
            }
        }

        // 胃部黑肢：周期性掉血（溢出的 70% 会打到胸部），未来能量/水分系统的扩展点也在这里
        if (health.isBlackedOut(BodyPart.STOMACH)) {
            health.setStomachTimer(health.getStomachTimer() + 1);
            if (health.getStomachTimer() >= Config.STOMACH_BLACKOUT_INTERVAL_TICKS.get()) {
                health.setStomachTimer(0);
                changed = true;
                float damage = Config.STOMACH_BLACKOUT_DAMAGE.get().floatValue();
                if (applyDot(player, health, BodyPart.STOMACH, damage, player.damageSources().generic())) {
                    return;
                }
            }
        } else if (health.getStomachTimer() != 0) {
            health.setStomachTimer(0);
        }

        applyPenalties(player, health);
        if (changed) {
            sync(player);
        }
    }

    // ---------------------------------------------------------------- 命中结算

    /**
     * 结算一次命中。
     *
     * @return 玩家是否因此死亡
     */
    private static boolean applyHit(ServerPlayer player, PlayerHealth health, DamageSource source, float amount) {
        BodyPart part = HitLocationResolver.resolve(player, source);
        DamageCategory category = DamageCategory.from(source);

        float overflow = health.applyDamageToPart(part, amount);
        clearBleedingIfBlacked(health, part);

        // 非致命部位归零后，溢出伤害按倍率转嫁给胸部
        if (overflow > 0.0F && !part.isVital()) {
            float spill = overflow * Config.OVERFLOW_DAMAGE_MULTIPLIER.get().floatValue();
            health.applyDamageToPart(BodyPart.THORAX, spill);
            clearBleedingIfBlacked(health, BodyPart.THORAX);
        }

        if (health.isVitalPartDead()) {
            killPlayer(player, source);
            return true;
        }

        if (!health.isBlackedOut(part)) {
            rollStatuses(player, health, part, category, amount);
        }

        applyVanillaHealth(player, health);
        applyPenalties(player, health);
        sync(player);
        return false;
    }

    private static void rollStatuses(ServerPlayer player, PlayerHealth health, BodyPart part, DamageCategory category, float amount) {
        if (amount < 1.0F) {
            return;
        }
        RandomSource random = player.getRandom();

        float heavyChance = switch (category) {
            case PROJECTILE -> 0.35F;
            case EXPLOSION -> 0.25F;
            case MELEE -> amount >= 6.0F ? 0.12F : 0.04F;
            case FIRE, FALL, ENVIRONMENTAL -> 0.0F;
            case OTHER -> 0.05F;
        };
        if (random.nextFloat() < heavyChance) {
            health.addStatus(part, StatusType.HEAVY_BLEEDING);
            health.addPainTicks(Config.PAIN_TICKS_ON_HEAVY_BLEEDING.get());
        } else {
            float lightChance = switch (category) {
                case PROJECTILE -> 0.25F;
                case EXPLOSION -> 0.25F;
                case MELEE -> 0.30F;
                case FALL -> 0.10F;
                case FIRE, ENVIRONMENTAL -> 0.0F;
                case OTHER -> 0.05F;
            };
            if (random.nextFloat() < lightChance) {
                health.addStatus(part, StatusType.LIGHT_BLEEDING);
            }
        }

        // 骨折只发生在四肢
        if (part.isArm() || part.isLeg()) {
            float fractureChance = switch (category) {
                case FALL -> 0.55F;
                case EXPLOSION -> 0.25F;
                case MELEE -> amount >= 8.0F ? 0.10F : 0.0F;
                default -> 0.0F;
            };
            if (fractureChance > 0.0F && random.nextFloat() < fractureChance) {
                health.addStatus(part, StatusType.FRACTURE);
                health.addPainTicks(Config.PAIN_TICKS_ON_FRACTURE.get());
            }
        }
    }

    private static void clearBleedingIfBlacked(PlayerHealth health, BodyPart part) {
        if (!health.isBlackedOut(part)) {
            return;
        }
        health.removeStatus(part, StatusType.LIGHT_BLEEDING);
        health.removeStatus(part, StatusType.HEAVY_BLEEDING);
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

    /** @return 玩家是否死亡 */
    private static boolean applyBleedingTick(ServerPlayer player, PlayerHealth health) {
        float lightDamage = Config.LIGHT_BLEEDING_DAMAGE_PER_SECOND.get().floatValue();
        float heavyDamage = Config.HEAVY_BLEEDING_DAMAGE_PER_SECOND.get().floatValue();
        DamageSource source = player.damageSources().generic();
        for (BodyPart part : BodyPart.all()) {
            float damage = 0.0F;
            if (health.hasStatus(part, StatusType.LIGHT_BLEEDING)) {
                damage += lightDamage;
            }
            if (health.hasStatus(part, StatusType.HEAVY_BLEEDING)) {
                damage += heavyDamage;
            }
            if (damage <= 0.0F) {
                continue;
            }
            if (applyDot(player, health, part, damage, source)) {
                return true;
            }
        }
        return false;
    }

    /** 对单个部位施加持续伤害（不会触发新的出血/骨折判定）。@return 玩家是否死亡 */
    private static boolean applyDot(ServerPlayer player, PlayerHealth health, BodyPart part, float amount, DamageSource source) {
        if (amount <= 0.0F) {
            return false;
        }
        float overflow = health.applyDamageToPart(part, amount);
        clearBleedingIfBlacked(health, part);
        if (overflow > 0.0F && !part.isVital()) {
            float spill = overflow * Config.OVERFLOW_DAMAGE_MULTIPLIER.get().floatValue();
            health.applyDamageToPart(BodyPart.THORAX, spill);
            clearBleedingIfBlacked(health, BodyPart.THORAX);
        }
        if (health.isVitalPartDead()) {
            killPlayer(player, source);
            return true;
        }
        applyVanillaHealth(player, health);
        return false;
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
            applyVanillaHealth(player, health);
            applyPenalties(player, health);
            sync(player);
        }
    }

    // ---------------------------------------------------------------- 原版血条 / 属性惩罚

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

        setPenalty(player, Attributes.MOVEMENT_SPEED, SPEED_MODIFIER_ID, movementPenalty);
        setPenalty(player, Attributes.JUMP_STRENGTH, JUMP_MODIFIER_ID, jumpPenalty);
        setPenalty(player, Attributes.BLOCK_BREAK_SPEED, BREAK_MODIFIER_ID, breakPenalty);
        setPenalty(player, Attributes.ATTACK_SPEED, ATTACK_MODIFIER_ID, attackPenalty);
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
        double clamped = -Math.min(Math.max(penalty, 0.0D), 0.95D);
        AttributeModifier existing = instance.getModifier(id);
        if (clamped >= -0.0001D) {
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
        applyVanillaHealth(player, health);
        applyPenalties(player, health);
        sync(player);
    }

    // ---------------------------------------------------------------- 调试用

    /** 调试命令 /efbhealth damage 使用：直接扣部位血量并可致死，不掷出血/骨折。 */
    public static boolean debugDamage(ServerPlayer player, BodyPart part, float amount) {
        PlayerHealth health = getHealth(player);
        boolean dead = applyDot(player, health, part, amount, player.damageSources().generic());
        if (!dead) {
            applyPenalties(player, health);
            sync(player);
        }
        return dead;
    }
}
