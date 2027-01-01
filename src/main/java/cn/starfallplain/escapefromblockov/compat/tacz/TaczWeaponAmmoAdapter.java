package cn.starfallplain.escapefromblockov.compat.tacz;

import java.util.Locale;
import net.minecraft.world.item.ItemStack;

/**
 * Timeless and Classics Zero (TACZ) adapter. Live stacks are classified through TaCZ's item
 * interfaces and common gun index, while the id/type helpers remain pure for fast tests.
 */
public final class TaczWeaponAmmoAdapter implements WeaponAmmoAdapter {
    public static final String NAME = "tacz";

    private static final String[] AMMO = {"ammo", "magazine", "bullet", "cartridge", "round"};
    private static final String[] ATTACHMENT = {
            "attach",
            "grip", "scope", "sight", "stock", "muzzle", "suppressor", "silencer", "laser",
            "light", "foregrip", "mount", "barrel", "handguard", "receiver", "bolt", "trigger",
            "rail", "adapter", "keymod", "mlok", "plate", "case"
    };
    private static final String[] SECONDARY = {"pistol", "handgun", "revolver", "smg", "pdw"};

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean available() {
        return TaczCompat.available();
    }

    @Override
    public WeaponClass classify(ItemStack stack) {
        if (!available() || stack.isEmpty()) return WeaponClass.UNKNOWN;
        return TaczApiBridge.classify(stack);
    }

    /** Pure string classifier, kept static and registry-free for unit-style testing. */
    public static WeaponClass classifyById(String namespace, String path) {
        if (namespace == null || !TaczCompat.MOD_ID.equalsIgnoreCase(namespace)) return WeaponClass.UNKNOWN;
        if (path == null) return WeaponClass.UNKNOWN;
        String value = path.toLowerCase(Locale.ROOT);
        if (value.equals("ammo") || value.equals("ammo_box") || containsAny(value, AMMO)) return WeaponClass.AMMO;
        if (value.equals("attachment") || containsAny(value, ATTACHMENT)) return WeaponClass.UNKNOWN;
        if (containsAny(value, SECONDARY)) return WeaponClass.SECONDARY_WEAPON;
        return WeaponClass.PRIMARY_WEAPON;
    }

    /** TaCZ indexes each gun definition with a type such as rifle, pistol, smg or sniper. */
    public static WeaponClass classifyGunType(String type) {
        if (type == null || type.isBlank()) return WeaponClass.UNKNOWN;
        String value = type.toLowerCase(Locale.ROOT);
        if (value.contains("pistol") || value.contains("handgun") || value.contains("revolver")
                || value.contains("smg") || value.contains("pdw")) {
            return WeaponClass.SECONDARY_WEAPON;
        }
        return WeaponClass.PRIMARY_WEAPON;
    }

    private static boolean containsAny(String value, String[] tokens) {
        for (String token : tokens) {
            if (value.contains(token)) return true;
        }
        return false;
    }
}
