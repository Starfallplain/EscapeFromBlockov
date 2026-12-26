package cn.starfallplain.escapefromblockov;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // ---------------------------------------------------------------- 健康系统

    public static final ModConfigSpec.DoubleValue OVERFLOW_DAMAGE_MULTIPLIER = BUILDER
            .comment("Multiplier applied to damage that overflows from a blacked-out body part onto the thorax.")
            .defineInRange("health.overflowDamageMultiplier", 0.7D, 0.0D, 10.0D);

    public static final ModConfigSpec.DoubleValue FALL_LEG_OVERFLOW_MULTIPLIER = BUILDER
            .comment("Fraction of leg overflow that reaches the stomach during fall damage.")
            .defineInRange("health.fallLegOverflowMultiplier", 0.7D, 0.0D, 10.0D);

    public static final ModConfigSpec.DoubleValue FALL_STOMACH_OVERFLOW_MULTIPLIER = BUILDER
            .comment("Fraction of stomach overflow that reaches the thorax during fall damage.")
            .defineInRange("health.fallStomachOverflowMultiplier", 0.8D, 0.0D, 10.0D);

    public static final ModConfigSpec.DoubleValue WOUND_DAMAGE_PER_SECOND = BUILDER
            .comment("Damage per second dealt to a body part that has a wound.")
            .defineInRange("health.woundDamagePerSecond", 0.5D, 0.0D, 100.0D);

    public static final ModConfigSpec.DoubleValue MINOR_BLEEDING_DAMAGE_PER_SECOND = BUILDER
            .comment("Damage per second dealt to a body part with minor bleeding.")
            .defineInRange("health.minorBleedingDamagePerSecond", 1.0D, 0.0D, 100.0D);

    public static final ModConfigSpec.DoubleValue MAJOR_BLEEDING_DAMAGE_PER_SECOND = BUILDER
            .comment("Damage per second dealt to a body part with major bleeding.")
            .defineInRange("health.majorBleedingDamagePerSecond", 2.5D, 0.0D, 100.0D);

    public static final ModConfigSpec.IntValue STOMACH_BLACKOUT_INTERVAL_TICKS = BUILDER
            .comment("How often (in ticks) a blacked-out stomach deals damage. 20 ticks = 1 second.")
            .defineInRange("health.stomachBlackoutIntervalTicks", 60, 1, 72000);

    public static final ModConfigSpec.DoubleValue STOMACH_BLACKOUT_DAMAGE = BUILDER
            .comment("Damage applied to a blacked-out stomach on each interval (most of it overflows to the thorax).")
            .defineInRange("health.stomachBlackoutDamage", 1.0D, 0.0D, 100.0D);

    public static final ModConfigSpec.IntValue PAIN_TICKS_ON_FRACTURE = BUILDER
            .comment("Temporary pain duration (in ticks) after receiving a fracture.")
            .defineInRange("health.painTicksOnFracture", 300, 0, 72000);

    public static final ModConfigSpec.DoubleValue PAIN_MOVEMENT_PENALTY = BUILDER
            .comment("Movement speed reduction while in pain (0.10 = -10%).")
            .defineInRange("health.painMovementPenalty", 0.10D, 0.0D, 1.0D);

    public static final ModConfigSpec.DoubleValue PAIN_WORK_PENALTY = BUILDER
            .comment("Mining speed and attack speed reduction while in pain (0.10 = -10%).")
            .defineInRange("health.painWorkPenalty", 0.10D, 0.0D, 1.0D);

    public static final ModConfigSpec.DoubleValue BLACKOUT_LEG_MOVEMENT_PENALTY = BUILDER
            .comment("Movement speed reduction per blacked-out leg (0.25 = -25%).")
            .defineInRange("health.blackoutLegMovementPenalty", 0.25D, 0.0D, 1.0D);

    public static final ModConfigSpec.DoubleValue BLACKOUT_LEG_JUMP_PENALTY = BUILDER
            .comment("Jump strength reduction per blacked-out leg (0.30 = -30%).")
            .defineInRange("health.blackoutLegJumpPenalty", 0.30D, 0.0D, 1.0D);

    public static final ModConfigSpec.DoubleValue BLACKOUT_ARM_BREAK_PENALTY = BUILDER
            .comment("Block breaking speed reduction per blacked-out arm (0.25 = -25%).")
            .defineInRange("health.blackoutArmBreakPenalty", 0.25D, 0.0D, 1.0D);

    public static final ModConfigSpec.DoubleValue BLACKOUT_ARM_ATTACK_SPEED_PENALTY = BUILDER
            .comment("Attack speed reduction per blacked-out arm (0.20 = -20%).")
            .defineInRange("health.blackoutArmAttackSpeedPenalty", 0.20D, 0.0D, 1.0D);

    public static final ModConfigSpec.DoubleValue FRACTURE_LEG_MOVEMENT_PENALTY = BUILDER
            .comment("Movement speed reduction per fractured leg (0.15 = -15%).")
            .defineInRange("health.fractureLegMovementPenalty", 0.15D, 0.0D, 1.0D);

    public static final ModConfigSpec.DoubleValue FRACTURE_LEG_JUMP_PENALTY = BUILDER
            .comment("Jump strength reduction per fractured leg (0.20 = -20%).")
            .defineInRange("health.fractureLegJumpPenalty", 0.20D, 0.0D, 1.0D);

    public static final ModConfigSpec.DoubleValue FRACTURE_ARM_BREAK_PENALTY = BUILDER
            .comment("Block breaking speed reduction per fractured arm (0.20 = -20%).")
            .defineInRange("health.fractureArmBreakPenalty", 0.20D, 0.0D, 1.0D);
    // ---------------------------------------------------------------- 搜刮系统

    public static final ModConfigSpec.IntValue LOOT_COMMON_WEIGHT = BUILDER
            .comment("Common loot tier weight.")
            .defineInRange("loot.commonWeight", 70, 0, 10000);

    public static final ModConfigSpec.IntValue LOOT_RARE_WEIGHT = BUILDER
            .comment("Rare loot tier weight.")
            .defineInRange("loot.rareWeight", 25, 0, 10000);

    public static final ModConfigSpec.IntValue LOOT_SUPERRARE_WEIGHT = BUILDER
            .comment("Superrare loot tier weight.")
            .defineInRange("loot.superrareWeight", 5, 0, 10000);

    static final ModConfigSpec SPEC = BUILDER.build();
}
