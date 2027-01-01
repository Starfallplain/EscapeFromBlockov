package cn.starfallplain.escapefromblockov.health;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * 一期：按伤害类别做加权随机选择命中部位。
 * 后续可在这里接入弹道高度、爆炸范围、摔落判定等更细的命中逻辑。
 */
public final class HitLocationResolver {
    private static final float[] PROJECTILE_WEIGHTS = {0.09F, 0.43F, 0.13F, 0.08F, 0.08F, 0.095F, 0.095F};
    private static final float[] MELEE_WEIGHTS = {0.06F, 0.30F, 0.14F, 0.14F, 0.14F, 0.11F, 0.11F};
    private static final float[] EXPLOSION_WEIGHTS = {0.08F, 0.28F, 0.14F, 0.125F, 0.125F, 0.125F, 0.125F};
    private static final float[] FIRE_WEIGHTS = {0.05F, 0.30F, 0.15F, 0.10F, 0.10F, 0.15F, 0.15F};
    private static final float[] FALL_WEIGHTS = {0.0F, 0.05F, 0.05F, 0.05F, 0.05F, 0.40F, 0.40F};

    private HitLocationResolver() {}

    public static BodyPart resolve(Player player, DamageSource source) {
        net.minecraft.world.entity.Entity direct = source.getDirectEntity();
        if (direct != null && direct != source.getEntity()) {
            return resolveImpact(player, direct.position(), false);
        }
        DamageCategory category = DamageCategory.from(source);
        RandomSource random = player.getRandom();
        return switch (category) {
            case FALL -> pick(random, FALL_WEIGHTS);
            case ENVIRONMENTAL -> resolveEnvironmental(random, source);
            case PROJECTILE -> pick(random, PROJECTILE_WEIGHTS);
            case MELEE -> pick(random, MELEE_WEIGHTS);
            case EXPLOSION -> pick(random, EXPLOSION_WEIGHTS);
            case FIRE -> pick(random, FIRE_WEIGHTS);
            case OTHER -> pickDefault(random);
        };
    }

    /**
     * Resolves a projectile impact from its actual world position. Height bands identify head,
     * thorax, stomach and legs; lateral offset at torso height identifies the left/right arm.
     */
    public static BodyPart resolveImpact(Player player, Vec3 impact, boolean headshot) {
        if (headshot) return BodyPart.HEAD;
        double height = Math.max(player.getBbHeight(), 0.001D);
        double normalizedY = Math.clamp((impact.y - player.getY()) / height, 0.0D, 1.0D);
        if (normalizedY >= 0.80D) return BodyPart.HEAD;

        Vec3 forward = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        double lateral = impact.subtract(player.position()).dot(right);
        BodyPart arm = lateral < 0.0D ? BodyPart.LEFT_ARM : BodyPart.RIGHT_ARM;
        BodyPart leg = lateral < 0.0D ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
        if (normalizedY >= 0.58D) return Math.abs(lateral) > 0.18D ? arm : BodyPart.THORAX;
        if (normalizedY >= 0.42D) return Math.abs(lateral) > 0.22D ? arm : BodyPart.STOMACH;
        return leg;
    }

    private static BodyPart resolveEnvironmental(RandomSource random, DamageSource source) {
        if (source.is(DamageTypeTags.IS_DROWNING)) {
            return BodyPart.THORAX;
        }
        if (source.is(DamageTypes.STARVE)) {
            return random.nextFloat() < 0.6F ? BodyPart.STOMACH : BodyPart.THORAX;
        }
        return pickDefault(random);
    }

    private static BodyPart pickDefault(RandomSource random) {
        BodyPart[] parts = BodyPart.all();
        float[] weights = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            weights[i] = parts[i].getBaseHitWeight();
        }
        return pick(random, weights);
    }

    private static BodyPart pick(RandomSource random, float[] weights) {
        BodyPart[] parts = BodyPart.all();
        float total = 0.0F;
        for (float weight : weights) {
            total += weight;
        }
        if (total <= 0.0F) {
            return BodyPart.THORAX;
        }
        float roll = random.nextFloat() * total;
        for (int i = 0; i < parts.length; i++) {
            roll -= weights[i];
            if (roll < 0.0F) {
                return parts[i];
            }
        }
        return parts[parts.length - 1];
    }
}
