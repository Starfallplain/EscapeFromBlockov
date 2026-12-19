package cn.starfallplain.escapefromblockov.health;

import java.util.Arrays;
import org.jetbrains.annotations.Nullable;

/**
 * 可按部位附加的异常状态。
 */
public enum StatusType {
    LIGHT_BLEEDING("light_bleeding"),
    HEAVY_BLEEDING("heavy_bleeding"),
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

    public String getShortTranslationKey() {
        return "health.escapefromblockov.status.short." + this.id;
    }

    @Nullable
    public static StatusType byId(String id) {
        return Arrays.stream(VALUES)
                .filter(type -> type.id.equalsIgnoreCase(id))
                .findFirst()
                .orElse(null);
    }
}
