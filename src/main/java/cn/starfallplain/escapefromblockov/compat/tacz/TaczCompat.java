package cn.starfallplain.escapefromblockov.compat.tacz;

import cn.starfallplain.escapefromblockov.item.inventory.TacticalEquipmentRules;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModList;

/**
 * Runtime detection and event bridge for Timeless and Classics Zero (TACZ).
 *
 * <p>No TACZ class is referenced, imported or linked here. Detection is by mod id only, and the
 * tactical-rule wiring scans the item registry by namespace. With TACZ absent every method is a
 * safe no-op and the game starts unchanged.</p>
 */
public final class TaczCompat {
    public static final String MOD_ID = "tacz";

    private static final AtomicBoolean WIRED = new AtomicBoolean(false);

    static {
        WeaponAmmoAdapters.register(new TaczWeaponAmmoAdapter());
    }

    private TaczCompat() {}

    public static boolean available() {
        return ModList.get().isLoaded(MOD_ID);
    }

    /** Registers TACZ guns as primary/secondary weapons in the tactical inventory. Idempotent. */
    public static void wireTacticalRules() {
        if (!available() || !WIRED.compareAndSet(false, true)) return;
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (id == null || !MOD_ID.equalsIgnoreCase(id.getNamespace())) continue;
            WeaponClass kind = TaczWeaponAmmoAdapter.classifyById(id.getNamespace(), id.getPath());
            if (kind == WeaponClass.PRIMARY_WEAPON) {
                TacticalEquipmentRules.registerPrimaryWeapon(item);
            } else if (kind == WeaponClass.SECONDARY_WEAPON) {
                TacticalEquipmentRules.registerSecondaryWeapon(item);
            }
        }
    }

    /** Test/rollback hook: forgets that the rules were wired so a later pass can run again. */
    public static void resetWired() {
        WIRED.set(false);
    }
}
