package cn.starfallplain.escapefromblockov.compat.tacz;

import net.neoforged.fml.ModList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runtime detection and event bridge for Timeless and Classics Zero (TACZ).
 *
 * <p>Classification of a gun stack is delegated to {@link TaczWeaponAmmoAdapter}, which reads the
 * stack's gun id and asks TaCZ's common gun index whether it is a pistol/SMG or a long gun. Keeping
 * the bridge behind the adapter lets tests and tooling exercise this class without touching the
 * inventory rules directly.</p>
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

    /**
     * Marks the TaCZ adapter as active for tactical inventory checks. Per-stack classification is
     * intentionally not cached on the item: all modern TaCZ guns share one registry item.
     */
    public static void wireTacticalRules() {
        if (!available() || !WIRED.compareAndSet(false, true)) return;
        // TacticalEquipmentRules consults WeaponAmmoAdapters for each stack, so no item-level
        // registration is needed. All TaCZ modern guns share the modern_kinetic_gun item.
    }

    /** Test/rollback hook: forgets that the rules were wired so a later pass can run again. */
    public static void resetWired() {
        WIRED.set(false);
    }
}
