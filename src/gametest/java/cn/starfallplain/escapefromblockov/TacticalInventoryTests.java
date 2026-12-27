package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout.Kind;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalEquipmentRules;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalGearSlot;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryAttachments;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryData;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryMenu;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class TacticalInventoryTests {
    @GameTest(template = "empty")
    public static void capacitiesAndRealClicks(GameTestHelper test) {
        FakePlayer player = player(test, "slots");
        TacticalInventoryMenu menu = new TacticalInventoryMenu(1, player.getInventory());

        test.assertTrue(menu.getContainerCapacity(Kind.POCKETS) == 4, "pockets are intrinsic 4 slots");
        test.assertTrue(menu.getContainerCapacity(Kind.CHEST_RIG) == 0, "empty chest rig has no cells");
        test.assertTrue(menu.getContainerCapacity(Kind.BACKPACK) == 0, "empty backpack has no cells");
        test.assertTrue(menu.getContainerCapacity(Kind.SPECIAL) == 0, "empty special gear has no cells");

        ItemStack stones = new ItemStack(Items.STONE, 8);
        menu.setCarried(stones);
        menu.clicked(TacticalInventoryMenu.CHEST_RIG_START, 0, ClickType.PICKUP, player);
        test.assertTrue(menu.getSlot(TacticalInventoryMenu.CHEST_RIG_START).getItem().isEmpty(),
                "inactive chest rig cell rejects insertion");
        test.assertTrue(menu.getCarried().getCount() == 8, "rejected insertion returns nothing to the server");

        menu.setCarried(new ItemStack(Items.STONE, 8));
        menu.clicked(-999, net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(0, 1),
                ClickType.QUICK_CRAFT, player);
        menu.clicked(TacticalInventoryMenu.CHEST_RIG_START,
                net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(1, 1),
                ClickType.QUICK_CRAFT, player);
        menu.clicked(-999, net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(2, 1),
                ClickType.QUICK_CRAFT, player);
        test.assertTrue(menu.getSlot(TacticalInventoryMenu.CHEST_RIG_START).getItem().isEmpty()
                        && menu.getCarried().getCount() == 8,
                "drag distribution rejects an inactive server cell");

        menu.clicked(-999, net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(0, 1),
                ClickType.QUICK_CRAFT, player);
        menu.clicked(TacticalInventoryMenu.POCKETS_START + 2,
                net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(1, 1),
                ClickType.QUICK_CRAFT, player);
        menu.clicked(TacticalInventoryMenu.POCKETS_START + 3,
                net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(1, 1),
                ClickType.QUICK_CRAFT, player);
        menu.clicked(-999, net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(2, 1),
                ClickType.QUICK_CRAFT, player);
        test.assertTrue(menu.getSlot(TacticalInventoryMenu.POCKETS_START + 2).getItem().getCount() == 1
                        && menu.getSlot(TacticalInventoryMenu.POCKETS_START + 3).getItem().getCount() == 1
                        && menu.getCarried().getCount() == 6,
                "drag distribution places one item per active pocket cell");
        menu.setCarried(stones);

        menu.clicked(TacticalInventoryMenu.POCKETS_START, 0, ClickType.PICKUP, player);
        test.assertTrue(menu.getCarried().isEmpty(), "pocket accepts the stack");
        test.assertTrue(menu.getSlot(TacticalInventoryMenu.POCKETS_START).getItem().getCount() == 8,
                "pocket stores the stack");
        menu.clicked(TacticalInventoryMenu.POCKETS_START, 1, ClickType.PICKUP, player);
        test.assertTrue(menu.getCarried().getCount() == 4, "right click splits the stack");
        menu.clicked(TacticalInventoryMenu.POCKETS_START + 1, 1, ClickType.PICKUP, player);
        test.assertTrue(menu.getSlot(TacticalInventoryMenu.POCKETS_START + 1).getItem().getCount() == 1,
                "second right click places one item");
        test.assertTrue(menu.getCarried().getCount() == 3, "second right click leaves the remainder carried");

        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(TacticalInventoryMenu.POCKETS_START, 0, ClickType.SWAP, player);
        test.assertTrue(menu.getSlot(TacticalInventoryMenu.POCKETS_START).getItem().isEmpty()
                        && menu.getSlot(TacticalInventoryMenu.HOTBAR_START).getItem().getCount() == 4,
                "number-key swap moves the pocket stack to the matching hotbar slot");
        menu.clicked(TacticalInventoryMenu.POCKETS_START, 0, ClickType.SWAP, player);

        ItemStack moved = menu.quickMoveStack(player, TacticalInventoryMenu.POCKETS_START);
        test.assertTrue(moved.getCount() == 4, "quick move reports the transferred stack");
        test.assertTrue(menu.getSlot(TacticalInventoryMenu.POCKETS_START).getItem().isEmpty(),
                "quick move empties the pocket slot");
        test.assertTrue(player.getInventory().countItem(Items.STONE) == 4,
                "quick move transfers to the player inventory");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void attachmentPersistsAndOverflowReturns(GameTestHelper test) {
        FakePlayer player = player(test, "persist");
        TacticalInventoryData data = TacticalInventoryAttachments.get(player);
        data.setGear(TacticalGearSlot.PRIMARY_WEAPON, new ItemStack(Items.DIAMOND_SWORD));
        data.setContainer(Kind.POCKETS, 2, new ItemStack(Items.APPLE, 7));

        TacticalInventoryData restored = new TacticalInventoryData();
        restored.deserializeNBT(test.getLevel().registryAccess(),
                data.serializeNBT(test.getLevel().registryAccess()));
        test.assertTrue(restored.getGear(TacticalGearSlot.PRIMARY_WEAPON).is(Items.DIAMOND_SWORD),
                "gear survives NBT round trip");
        test.assertTrue(restored.getContainer(Kind.POCKETS, 2).is(Items.APPLE)
                        && restored.getContainer(Kind.POCKETS, 2).getCount() == 7,
                "container cells survive NBT round trip with their index");

        TacticalContainerLayout.register(Items.LEATHER_CHESTPLATE, Kind.CHEST_RIG, 3, 2);
        TacticalInventoryMenu menu = new TacticalInventoryMenu(2, player.getInventory());
        try {
            data.setGear(TacticalGearSlot.CHEST_RIG, new ItemStack(Items.LEATHER_CHESTPLATE));
            menu.broadcastChanges();
            test.assertTrue(menu.getContainerCapacity(Kind.CHEST_RIG) == 6,
                    "registered 3x2 rig activates six cells");
            data.setContainer(Kind.CHEST_RIG, 5, new ItemStack(Items.IRON_INGOT, 3));
        } finally {
            TacticalContainerLayout.unregister(Items.LEATHER_CHESTPLATE);
        }
        menu.broadcastChanges();
        test.assertTrue(menu.getContainerCapacity(Kind.CHEST_RIG) == 0,
                "removing eligibility deactivates the cells");
        test.assertTrue(data.getContainer(Kind.CHEST_RIG, 5).isEmpty(),
                "overflow cell is cleared instead of remaining hidden");
        test.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 3,
                "overflow stack returns to the player inventory");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void partialQuickMoveKeepsRemainder(GameTestHelper test) {
        FakePlayer player = player(test, "partial");
        for (int i = 0; i < 35; i++) {
            player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        }
        player.getInventory().setItem(35, new ItemStack(Items.STONE, 60));

        TacticalInventoryData data = TacticalInventoryAttachments.get(player);
        data.setContainer(Kind.POCKETS, 0, new ItemStack(Items.STONE, 64));
        TacticalInventoryMenu menu = new TacticalInventoryMenu(4, player.getInventory());
        ItemStack report = menu.quickMoveStack(player, TacticalInventoryMenu.POCKETS_START);

        test.assertTrue(report.getCount() == 64, "quick move reports the source stack");
        test.assertTrue(data.getContainer(Kind.POCKETS, 0).is(Items.STONE)
                        && data.getContainer(Kind.POCKETS, 0).getCount() == 60,
                "partial quick move preserves the untouched remainder");
        test.assertTrue(player.getInventory().countItem(Items.STONE) == 64,
                "partial quick move tops up the matching stack by four");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void weaponRulesAndUniqueness(GameTestHelper test) {
        FakePlayer player = player(test, "weapons");
        TacticalEquipmentRules.registerSecondaryWeapon(Items.DIAMOND_SWORD);
        try {
            TacticalInventoryMenu menu = new TacticalInventoryMenu(3, player.getInventory());
            menu.setCarried(new ItemStack(Items.DIAMOND_SWORD));
            menu.clicked(TacticalInventoryMenu.PRIMARY_WEAPON_SLOT, 0, ClickType.PICKUP, player);
            test.assertTrue(menu.getSlot(TacticalInventoryMenu.PRIMARY_WEAPON_SLOT).getItem().is(Items.DIAMOND_SWORD),
                    "primary weapon slot accepts a sword");

            menu.setCarried(new ItemStack(Items.DIAMOND_SWORD));
            menu.clicked(TacticalInventoryMenu.SECONDARY_WEAPON_SLOT, 0, ClickType.PICKUP, player);
            test.assertTrue(menu.getSlot(TacticalInventoryMenu.SECONDARY_WEAPON_SLOT).getItem().isEmpty(),
                    "same weapon cannot occupy primary and secondary together");
            test.assertTrue(menu.getCarried().is(Items.DIAMOND_SWORD),
                    "rejected duplicate remains on the cursor");

            menu.getSlot(TacticalInventoryMenu.PRIMARY_WEAPON_SLOT).set(ItemStack.EMPTY);
            menu.setCarried(new ItemStack(Items.CROSSBOW));
            menu.clicked(TacticalInventoryMenu.PRIMARY_WEAPON_SLOT, 0, ClickType.PICKUP, player);
            test.assertTrue(menu.getSlot(TacticalInventoryMenu.PRIMARY_WEAPON_SLOT).getItem().isEmpty()
                            && menu.getCarried().is(Items.CROSSBOW),
                    "primary rejects a secondary-only crossbow");
            menu.clicked(TacticalInventoryMenu.SECONDARY_WEAPON_SLOT, 0, ClickType.PICKUP, player);
            test.assertTrue(menu.getSlot(TacticalInventoryMenu.SECONDARY_WEAPON_SLOT).getItem().is(Items.CROSSBOW),
                    "secondary accepts a crossbow");
        } finally {
            TacticalEquipmentRules.unregisterSecondaryWeapon(Items.DIAMOND_SWORD);
        }
        test.succeed();
    }

    private static FakePlayer player(GameTestHelper test, String name) {
        FakePlayer player = new FakePlayer(test.getLevel(),
                new GameProfile(UUID.randomUUID(), name));
        player.getAbilities().instabuild = false;
        return player;
    }

    @GameTest(template = "empty")
    public static void faceMaskAndHeadsetSlots(GameTestHelper test) {
        FakePlayer player = player(test, "headgear");
        TacticalInventoryMenu menu = new TacticalInventoryMenu(5, player.getInventory());
        test.assertTrue(TacticalInventoryMenu.EQUIPMENT_COUNT == 11, "equipment area holds 11 real slots");
        test.assertTrue(TacticalInventoryMenu.CHEST_RIG_START == TacticalInventoryMenu.EQUIPMENT_COUNT,
                "container regions start right after the equipment area");

        ItemStack mask = marked(Items.PAPER, "face_mask");
        ItemStack headset = marked(Items.LEATHER, "headset");
        menu.setCarried(mask);
        menu.clicked(TacticalInventoryMenu.FACE_MASK_SLOT, 0, ClickType.PICKUP, player);
        test.assertTrue(menu.getSlot(TacticalInventoryMenu.FACE_MASK_SLOT).getItem().is(Items.PAPER),
                "face mask slot accepts a marked mask");
        test.assertTrue(menu.getCarried().isEmpty(), "mask insertion consumes the carried stack");

        menu.setCarried(headset);
        menu.clicked(TacticalInventoryMenu.HEADSET_SLOT, 0, ClickType.PICKUP, player);
        test.assertTrue(menu.getSlot(TacticalInventoryMenu.HEADSET_SLOT).getItem().is(Items.LEATHER),
                "headset slot accepts a marked headset");

        menu.setCarried(marked(Items.PAPER, "face_mask"));
        menu.clicked(TacticalInventoryMenu.HEADSET_SLOT, 0, ClickType.PICKUP, player);
        test.assertTrue(menu.getSlot(TacticalInventoryMenu.HEADSET_SLOT).getItem().is(Items.LEATHER)
                        && !menu.getCarried().isEmpty(),
                "a mask cannot occupy the headset slot");

        TacticalInventoryData data = TacticalInventoryAttachments.get(player);
        data.setGear(TacticalGearSlot.FACE_MASK, marked(Items.PAPER, "face_mask"));
        data.setGear(TacticalGearSlot.HEADSET, marked(Items.LEATHER, "headset"));
        TacticalInventoryData restored = new TacticalInventoryData();
        restored.deserializeNBT(test.getLevel().registryAccess(), data.serializeNBT(test.getLevel().registryAccess()));
        ItemStack restoredMask = restored.getGear(TacticalGearSlot.FACE_MASK);
        test.assertTrue(restoredMask.is(Items.PAPER),
                "face mask gear survives an NBT round trip, restored=" + restoredMask);
        test.assertTrue(restoredMask.get(DataComponents.CUSTOM_DATA) != null,
                "face mask custom data survives an NBT round trip");
        test.assertTrue(restored.getGear(TacticalGearSlot.HEADSET).is(Items.LEATHER),
                "headset gear survives an NBT round trip");
        test.succeed();
    }

    private static ItemStack marked(Item item, String equipment) {
        CompoundTag tag = new CompoundTag();
        tag.putString("escapefromblockov:tactical_equipment", equipment);
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }
}
