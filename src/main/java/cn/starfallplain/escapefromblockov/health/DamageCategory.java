package cn.starfallplain.escapefromblockov.health;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;

/**
 * 把原版伤害类型归类，用于决定命中分布、出血/骨折概率。
 */
public enum DamageCategory {
    PROJECTILE,
    MELEE,
    EXPLOSION,
    FIRE,
    FALL,
    ENVIRONMENTAL,
    OTHER;

    public static DamageCategory from(DamageSource source) {
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            return EXPLOSION;
        }
        if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            return PROJECTILE;
        }
        if (source.is(DamageTypeTags.IS_FALL)) {
            return FALL;
        }
        if (source.is(DamageTypeTags.IS_FIRE)) {
            return FIRE;
        }
        if (isEnvironmental(source)) {
            return ENVIRONMENTAL;
        }
        if (source.is(DamageTypeTags.IS_PLAYER_ATTACK)
                || source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)) {
            return MELEE;
        }
        return OTHER;
    }

    private static boolean isEnvironmental(DamageSource source) {
        return source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypeTags.IS_FREEZING)
                || source.is(DamageTypeTags.IS_LIGHTNING)
                || source.is(DamageTypes.STARVE)
                || source.is(DamageTypes.WITHER)
                || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.CRAMMING)
                || source.is(DamageTypes.MAGIC)
                || source.is(DamageTypes.INDIRECT_MAGIC)
                || source.is(DamageTypes.DRAGON_BREATH)
                || source.is(DamageTypes.SONIC_BOOM)
                || source.is(DamageTypes.DRY_OUT)
                || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypes.SWEET_BERRY_BUSH)
                || source.is(DamageTypes.STING)
                || source.is(DamageTypes.STALAGMITE)
                || source.is(DamageTypes.THORNS)
                || source.is(DamageTypes.FALLING_ANVIL)
                || source.is(DamageTypes.FALLING_BLOCK)
                || source.is(DamageTypes.FALLING_STALACTITE)
                || source.is(DamageTypes.OUTSIDE_BORDER);
    }
}
