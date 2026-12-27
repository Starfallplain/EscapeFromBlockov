package cn.starfallplain.escapefromblockov.compat.tacz;

import net.minecraft.world.item.ItemStack;

/**
 * Pluggable weapon/ammo classifier. Implementations may depend on an optional mod only at
 * runtime and must return {@link WeaponClass#UNKNOWN} (and false) while that mod is unavailable.
 */
public interface WeaponAmmoAdapter {
    String name();

    /** Whether the backing optional mod is actually loaded. */
    boolean available();

    default boolean isWeapon(ItemStack stack) {
        WeaponClass kind = classify(stack);
        return kind == WeaponClass.PRIMARY_WEAPON || kind == WeaponClass.SECONDARY_WEAPON;
    }

    default boolean isAmmo(ItemStack stack) {
        return classify(stack) == WeaponClass.AMMO;
    }

    WeaponClass classify(ItemStack stack);
}
