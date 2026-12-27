package cn.starfallplain.escapefromblockov.hideout;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.Items;

/**
 * 设施注册表。默认注册若干房间，扩展代码可继续 {@link #register(HideoutFacility)}。
 */
public final class HideoutFacilityRegistry {
    private static final Map<String, HideoutFacility> FACILITIES = new LinkedHashMap<>();

    static {
        register(new HideoutFacility(
                "workbench", 3, UnlockCondition.always(),
                level -> UpgradeCost.rubles(1000L * (level + 1))));
        register(new HideoutFacility(
                "medstation", 3, UnlockCondition.facility("workbench", 1),
                level -> UpgradeCost.withItem(500L * (level + 1), Items.STONE, 2 * (level + 1))));
        register(new HideoutFacility(
                "generator", 2, UnlockCondition.playerLevel(3),
                level -> UpgradeCost.rubles(800L * (level + 1))));
    }

    private HideoutFacilityRegistry() {}

    public static void register(HideoutFacility facility) {
        if (FACILITIES.containsKey(facility.id())) {
            throw new IllegalArgumentException("duplicate facility id: " + facility.id());
        }
        FACILITIES.put(facility.id(), facility);
    }

    public static HideoutFacility get(String id) {
        return FACILITIES.get(id);
    }

    public static Collection<HideoutFacility> all() {
        return FACILITIES.values();
    }
}