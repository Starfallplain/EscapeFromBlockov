package cn.starfallplain.escapefromblockov.health;

import java.util.Arrays;
import org.jetbrains.annotations.Nullable;

/**
 * 可按部位附加的异常状态。
 */
public enum StatusType {
    WOUND("wound"),
    MINOR_BLEEDING("minor_bleeding"),
    MAJOR_BLEEDING("major_bleeding"),
    FRACTURE("fracture");

    private static final StatusType[] VALUES = values();

    private final String id;

    StatusType(String id) {
        this.id = id;
    }

    public String getId() {
        return this.id;
    }

    public String getTranslationKey() {
        return "health.escapefromblockov.status." + this.id;
    }

    /** 创口/出血类状态：会持续掉血、触发屏幕流血特效，部位损坏时自动清除。 */
    public boolean isWoundOrBleeding() {
        return this == WOUND || this == MINOR_BLEEDING || this == MAJOR_BLEEDING;
    }

    @Nullable
    public static StatusType byId(String id) {
        return Arrays.stream(VALUES)
                .filter(type -> type.id.equalsIgnoreCase(id))
                .findFirst()
                .orElse(null);
    }
}
