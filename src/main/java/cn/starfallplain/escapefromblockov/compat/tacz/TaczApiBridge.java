package cn.starfallplain.escapefromblockov.compat.tacz;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import net.minecraft.world.item.ItemStack;

/** Isolates direct TaCZ API references so the rest of the adapter stays easy to test. */
final class TaczApiBridge {
    private TaczApiBridge() {}

    static WeaponClass classify(ItemStack stack) {
        if (stack.getItem() instanceof IAmmo || stack.getItem() instanceof IAmmoBox) {
            return WeaponClass.AMMO;
        }
        if (stack.getItem() instanceof IAttachment) {
            return WeaponClass.UNKNOWN;
        }
        if (stack.getItem() instanceof IGun gun) {
            return TimelessAPI.getCommonGunIndex(gun.getGunId(stack))
                    .map(index -> TaczWeaponAmmoAdapter.classifyGunType(index.getType()))
                    .orElse(WeaponClass.UNKNOWN);
        }
        return WeaponClass.UNKNOWN;
    }
}
