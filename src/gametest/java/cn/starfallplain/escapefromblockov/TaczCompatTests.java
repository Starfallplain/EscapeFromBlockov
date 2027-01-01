package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.compat.tacz.TaczCompat;
import cn.starfallplain.escapefromblockov.compat.tacz.TaczWeaponAmmoAdapter;
import cn.starfallplain.escapefromblockov.compat.tacz.WeaponAmmoAdapter;
import cn.starfallplain.escapefromblockov.compat.tacz.WeaponAmmoAdapters;
import cn.starfallplain.escapefromblockov.compat.tacz.WeaponClass;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalEquipmentRules;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class TaczCompatTests {
    @GameTest(template = "empty")
    public static void adapterTracksModEnvironment(GameTestHelper test) {
        TaczWeaponAmmoAdapter adapter = new TaczWeaponAmmoAdapter();
        test.assertTrue(adapter.available() == TaczCompat.available(),
                "adapter availability follows the mod list");
        TaczCompat.wireTacticalRules();
        test.assertTrue(WeaponAmmoAdapters.classify(new ItemStack(Items.STONE)) == WeaponClass.UNKNOWN,
                "vanilla items remain unknown");
        test.assertTrue(!WeaponAmmoAdapters.isWeapon(new ItemStack(Items.STONE)), "stone is not a weapon");
        test.assertTrue(!WeaponAmmoAdapters.isAmmo(new ItemStack(Items.STONE)), "stone is not ammo");
        if (TaczCompat.available()) {
            ItemStack rifle = GunItemBuilder.create()
                    .setId(ResourceLocation.fromNamespaceAndPath("tacz", "m4a1")).build();
            ItemStack pistol = GunItemBuilder.create()
                    .setId(ResourceLocation.fromNamespaceAndPath("tacz", "glock_17")).build();
            test.assertTrue(!rifle.isEmpty() && !pistol.isEmpty(), "TaCZ gun definitions loaded");
            test.assertTrue(adapter.classify(rifle) == WeaponClass.PRIMARY_WEAPON,
                    "M4A1 classifies as a primary weapon");
            test.assertTrue(adapter.classify(pistol) == WeaponClass.SECONDARY_WEAPON,
                    "Glock 17 classifies as a secondary weapon");
            test.assertTrue(TacticalEquipmentRules.acceptsPrimaryWeapon(rifle)
                            && !TacticalEquipmentRules.acceptsPrimaryWeapon(pistol)
                            && TacticalEquipmentRules.acceptsSecondaryWeapon(pistol)
                            && !TacticalEquipmentRules.acceptsSecondaryWeapon(rifle),
                    "tactical slots use per-stack gun classification");

            Item ammo = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tacz", "ammo"));
            Item attachment = BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("tacz", "attachment"));
            test.assertTrue(ammo != Items.AIR && adapter.classify(new ItemStack(ammo)) == WeaponClass.AMMO,
                    "TaCZ ammo classifies as ammo");
            test.assertTrue(attachment != Items.AIR
                            && adapter.classify(new ItemStack(attachment)) == WeaponClass.UNKNOWN,
                    "TaCZ attachments are excluded from weapon slots");
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void classificationById(GameTestHelper test) {
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "modern_kinetic_gun")
                        == WeaponClass.PRIMARY_WEAPON,
                "shared modern kinetic gun fallback is a primary weapon");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "m4a1") == WeaponClass.PRIMARY_WEAPON,
                "assault rifle id classifies as primary");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "pistol_glock17") == WeaponClass.SECONDARY_WEAPON,
                "pistol id classifies as secondary");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "ammo") == WeaponClass.AMMO,
                "real TaCZ ammo item classifies as ammo");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "ammo_box") == WeaponClass.AMMO,
                "TaCZ ammo box classifies as ammo");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "ammo_9mm") == WeaponClass.AMMO,
                "ammo id classifies as ammo");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "magazine_9mm") == WeaponClass.AMMO,
                "magazine id classifies as ammo");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "attachment") == WeaponClass.UNKNOWN,
                "real TaCZ attachment item is not a weapon");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("tacz", "scope_4x") == WeaponClass.UNKNOWN,
                "attachment id is not a weapon");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyById("minecraft", "diamond_sword") == WeaponClass.UNKNOWN,
                "non-tacz namespace classifies as unknown");
        test.assertTrue(TaczWeaponAmmoAdapter.classifyGunType("rifle") == WeaponClass.PRIMARY_WEAPON
                        && TaczWeaponAmmoAdapter.classifyGunType("sniper") == WeaponClass.PRIMARY_WEAPON
                        && TaczWeaponAmmoAdapter.classifyGunType("pistol") == WeaponClass.SECONDARY_WEAPON
                        && TaczWeaponAmmoAdapter.classifyGunType("smg") == WeaponClass.SECONDARY_WEAPON,
                "TaCZ gun index types map to the expected slot");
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
    public static void taczAdapterReportsAvailability(GameTestHelper test) {
        TaczWeaponAmmoAdapter adapter = new TaczWeaponAmmoAdapter();
        test.assertTrue(adapter.available() == TaczCompat.available(),
                "tacz adapter reports its runtime availability");
        test.assertTrue(adapter.classify(new ItemStack(Items.STONE)) == WeaponClass.UNKNOWN,
                "non-TaCZ stacks return unknown");
        test.assertTrue(!adapter.isWeapon(new ItemStack(Items.STONE)), "stone is not a weapon");
        test.assertTrue(!adapter.isAmmo(new ItemStack(Items.STONE)), "stone is not ammo");
        test.succeed();
    }
}
