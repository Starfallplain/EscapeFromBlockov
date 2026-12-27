package cn.starfallplain.escapefromblockov.compat.tacz;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.item.ItemStack;

/**
 * Registry of soft-dependency weapon/ammo classifiers. The first available adapter that returns a
 * non-{@link WeaponClass#UNKNOWN} result wins. With no adapters registered every item classifies
 * as unknown, so the mod behaves as if no weapon mod is present.
 */
public final class WeaponAmmoAdapters {
    private static final List<WeaponAmmoAdapter> ADAPTERS = new CopyOnWriteArrayList<>();

    private WeaponAmmoAdapters() {}

    public static void register(WeaponAmmoAdapter adapter) {
        if (adapter != null && ADAPTERS.stream().noneMatch(a -> a.name().equals(adapter.name()))) {
            ADAPTERS.add(adapter);
        }
    }

    public static void unregister(String name) {
        ADAPTERS.removeIf(adapter -> adapter.name().equals(name));
    }

    public static List<WeaponAmmoAdapter> adapters() {
        return List.copyOf(ADAPTERS);
    }

    public static WeaponClass classify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return WeaponClass.UNKNOWN;
        for (WeaponAmmoAdapter adapter : ADAPTERS) {
            if (!adapter.available()) continue;
            WeaponClass kind = adapter.classify(stack);
            if (kind != WeaponClass.UNKNOWN) return kind;
        }
        return WeaponClass.UNKNOWN;
    }

    public static boolean isWeapon(ItemStack stack) {
        WeaponClass kind = classify(stack);
        return kind == WeaponClass.PRIMARY_WEAPON || kind == WeaponClass.SECONDARY_WEAPON;
    }

    public static boolean isAmmo(ItemStack stack) {
        return classify(stack) == WeaponClass.AMMO;
    }
}
