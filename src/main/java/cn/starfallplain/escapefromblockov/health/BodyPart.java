package cn.starfallplain.escapefromblockov.health;

import java.util.Arrays;
import org.jetbrains.annotations.Nullable;

/**
 * 塔科夫风格的 7 个身体部位，以及各自的初始最大生命值和基础命中权重。
 */
public enum BodyPart {
    HEAD("head", 35.0F, 0.07F),
    THORAX("thorax", 85.0F, 0.35F),
    STOMACH("stomach", 70.0F, 0.15F),
    LEFT_ARM("left_arm", 60.0F, 0.10F),
    RIGHT_ARM("right_arm", 60.0F, 0.10F),
    LEFT_LEG("left_leg", 65.0F, 0.115F),
    RIGHT_LEG("right_leg", 65.0F, 0.115F);

    private static final BodyPart[] VALUES = values();

    private final String id;
    private final float maxHp;
    private final float baseHitWeight;

    BodyPart(String id, float maxHp, float baseHitWeight) {
        this.id = id;
        this.maxHp = maxHp;
        this.baseHitWeight = baseHitWeight;
    }

    public String getId() {
        return this.id;
    }

    public float getMaxHp() {
        return this.maxHp;
    }

    public float getBaseHitWeight() {
        return this.baseHitWeight;
    }

    /** 头部或胸部归零会直接致死。 */
    public boolean isVital() {
        return this == HEAD || this == THORAX;
    }

    public boolean isArm() {
        return this == LEFT_ARM || this == RIGHT_ARM;
    }

    public boolean isLeg() {
        return this == LEFT_LEG || this == RIGHT_LEG;
    }

    public String getTranslationKey() {
        return "health.escapefromblockov.body_part." + this.id;
    }

    public String getShortTranslationKey() {
        return "health.escapefromblockov.body_part.short." + this.id;
    }

    public static BodyPart[] all() {
        return VALUES;
    }

    @Nullable
    public static BodyPart byId(String id) {
        return Arrays.stream(VALUES)
                .filter(part -> part.id.equalsIgnoreCase(id))
                .findFirst()
                .orElse(null);
    }
}
