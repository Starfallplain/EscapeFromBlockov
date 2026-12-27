package cn.starfallplain.escapefromblockov.compat.tacz;

import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Default Timeless and Classics Zero (TACZ) adapter. It classifies by item registry id only, so it
 * never loads or links any TACZ class and remains safe when TACZ is absent.
 */
public final class TaczWeaponAmmoAdapter implements WeaponAmmoAdapter {
    public static final String NAME = "tacz";

    private static final String[] AMMO = {"ammo", "magazine", "bullet", "cartridge", "round"};
    private static final String[] ATTACHMENT = {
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
        ResourceLocation id = stack.getItemHolder().unwrapKey().map(key -> key.location()).orElse(null);
        if (id == null) return WeaponClass.UNKNOWN;
        return classifyById(id.getNamespace(), id.getPath());
    }

    /** Pure string classifier, kept static and registry-free for unit-style testing. */
    public static WeaponClass classifyById(String namespace, String path) {
        if (namespace == null || !TaczCompat.MOD_ID.equalsIgnoreCase(namespace)) return WeaponClass.UNKNOWN;
        if (path == null) return WeaponClass.UNKNOWN;
        String value = path.toLowerCase(Locale.ROOT);
        if (containsAny(value, AMMO)) return WeaponClass.AMMO;
        if (containsAny(value, ATTACHMENT)) return WeaponClass.UNKNOWN;
        if (containsAny(value, SECONDARY)) return WeaponClass.SECONDARY_WEAPON;
        return WeaponClass.PRIMARY_WEAPON;
    }

    private static boolean containsAny(String value, String[] tokens) {
        for (String token : tokens) {
            if (value.contains(token)) return true;
        }
        return false;
    }
}
