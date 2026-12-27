package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.compat.tacz.TaczCompat;
import cn.starfallplain.escapefromblockov.compat.tacz.TaczWeaponAmmoAdapter;
import cn.starfallplain.escapefromblockov.compat.tacz.WeaponAmmoAdapter;
import cn.starfallplain.escapefromblockov.compat.tacz.WeaponAmmoAdapters;
import cn.starfallplain.escapefromblockov.compat.tacz.WeaponClass;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalEquipmentRules;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class TaczCompatTests {
    @GameTest(template = "empty")
    public static void softDependencyAbsent(GameTestHelper test) {
        test.assertTrue(!TaczCompat.available(), "TACZ is not installed in the test environment");
        TaczCompat.wireTacticalRules();
        test.assertTrue(!TacticalEquipmentRules.acceptsSecondaryWeapon(new ItemStack(Items.STONE)),
                "wiring is a no-op without TACZ");
        test.assertTrue(WeaponAmmoAdapters.classify(new ItemStack(Items.STONE)) == WeaponClass.UNKNOWN,
                "vanilla items classify as unknown without TACZ");
        test.assertTrue(!WeaponAmmoAdapters.isWeapon(new ItemStack(Items.STONE)), "stone is not a weapon");
        test.assertTrue(!WeaponAmmoAdapters.isAmmo(new ItemStack(Items.STONE)), "stone is not ammo");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void classificationById(GameTestHelper test) {
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "m4a1") == WeaponClass.PRIMARY_WEAPON,
                "assault rifle id classifies as primary");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "pistol_glock17") == WeaponClass.SECONDARY_WEAPON,
                "pistol id classifies as secondary");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "ammo_9mm") == WeaponClass.AMMO,
                "ammo id classifies as ammo");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "magazine_9mm") == WeaponClass.AMMO,
                "magazine id classifies as ammo");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "scope_4x") == WeaponClass.UNKNOWN,
                "attachment id is not a weapon");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("minecraft", "diamond_sword") == WeaponClass.UNKNOWN,
                "non-tacz namespace classifies as unknown");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void adapterRegistryDispatch(GameTestHelper test) {
        WeaponAmmoAdapter alwaysAmmo = new WeaponAmmoAdapter() {
            @Override
            public String name() {
                return "test";
            }

            @Override
            public boolean available() {
                return true;
            }

            @Override
            public WeaponClass classify(ItemStack stack) {
                return WeaponClass.AMMO;
            }
        };
        try {
            WeaponAmmoAdapters.register(alwaysAmmo);
            test.assertTrue(WeaponAmmoAdapters.classify(new ItemStack(Items.STONE)) == WeaponClass.AMMO,
                    "a registered adapter contributes a classification");
            test.assertTrue(WeaponAmmoAdapters.isAmmo(new ItemStack(Items.STONE)),
                    "adapter classification flows through isAmmo");
        } finally {
            WeaponAmmoAdapters.unregister("test");
        }
        test.assertTrue(WeaponAmmoAdapters.classify(new ItemStack(Items.STONE)) == WeaponClass.UNKNOWN,
                "an unregistered adapter stops contributing");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void taczAdapterUnavailableWithoutMod(GameTestHelper test) {
        TaczWeaponAmmoAdapter adapter = new TaczWeaponAmmoAdapter();
        test.assertTrue(!adapter.available(), "tacz adapter reports unavailable without the mod");
        test.assertTrue(adapter.classify(new ItemStack(Items.STONE)) == WeaponClass.UNKNOWN,
                "unavailable adapter returns unknown");
        test.assertTrue(!adapter.isWeapon(new ItemStack(Items.STONE)), "unavailable adapter reports not a weapon");
        test.assertTrue(!adapter.isAmmo(new ItemStack(Items.STONE)), "unavailable adapter reports not ammo");
        test.succeed();
    }
}
