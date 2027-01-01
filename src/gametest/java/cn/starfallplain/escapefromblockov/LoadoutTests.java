package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
import cn.starfallplain.escapefromblockov.item.inventory.LoadoutPresets;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalGearSlot;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryAttachments;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryData;
import cn.starfallplain.escapefromblockov.warehouse.PendingDeliveryApi;
import cn.starfallplain.escapefromblockov.warehouse.StashApi;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class LoadoutTests {
    @GameTest(template = "empty")
    public static void presetAppliesFromStashAndIsIdempotent(GameTestHelper test) {
        UUID uuid = UUID.randomUUID();
        FakePlayer player = player(test, uuid, "preset");
        TacticalInventoryData data = TacticalInventoryAttachments.get(player);
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        ItemStack rig = marked(Items.LEATHER_CHESTPLATE, "chest_rig", -1, -1);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        player.setItemSlot(EquipmentSlot.HEAD, helmet.copy());
        player.setItemSlot(EquipmentSlot.CHEST, chestplate.copy());
        data.setGear(TacticalGearSlot.CHEST_RIG, rig.copy());
        data.setGear(TacticalGearSlot.PRIMARY_WEAPON, sword.copy());

        test.assertTrue(LoadoutPresets.save(player, "默认") == LoadoutPresets.Status.SUCCESS,
                "named preset saves");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        data.clearGear();
        StashApi.addItem(player, helmet.copy());
        StashApi.addItem(player, chestplate.copy());
        StashApi.addItem(player, rig.copy());
        StashApi.addItem(player, sword.copy());

        LoadoutPresets.ApplyResult applied = LoadoutPresets.apply(player, "默认");
        test.assertTrue(applied.status() == LoadoutPresets.Status.SUCCESS,
                "preset applies from stash: " + applied.message());
        test.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)
                        && player.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE)
                        && data.getGear(TacticalGearSlot.CHEST_RIG).is(Items.LEATHER_CHESTPLATE)
                        && data.getGear(TacticalGearSlot.PRIMARY_WEAPON).is(Items.DIAMOND_SWORD),
                "armor and tactical slots are equipped directly from stash");
        test.assertTrue(StashApi.isEmpty(player), "equipping removes exactly the required items");

        LoadoutPresets.ApplyResult repeat = LoadoutPresets.apply(player, "默认");
        test.assertTrue(repeat.status() == LoadoutPresets.Status.ALREADY_EQUIPPED
                        && StashApi.isEmpty(player),
                "repeated apply neither duplicates nor deletes items");

        CompoundTag transferred = player.getPersistentData().copy();
        FakePlayer reconnected = player(test, uuid, "preset");
        reconnected.getPersistentData().merge(transferred);
        TacticalInventoryAttachments.get(reconnected).clearGear();
        StashApi.addItem(reconnected, helmet.copy());
        StashApi.addItem(reconnected, chestplate.copy());
        StashApi.addItem(reconnected, rig.copy());
        StashApi.addItem(reconnected, sword.copy());
        test.assertTrue(LoadoutPresets.apply(reconnected, "默认").success(),
                "preset survives a persistent-NBT disconnect/reconnect round trip");
        test.assertTrue(StashApi.isEmpty(reconnected), "reconnected apply still conserves quantities");

        TacticalInventoryAttachments.get(reconnected).clearGear();
        reconnected.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        reconnected.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        LoadoutPresets.ApplyResult missing = LoadoutPresets.apply(reconnected, "默认");
        test.assertTrue(missing.status() == LoadoutPresets.Status.MISSING_ITEMS
                        && !missing.missing().isEmpty()
                        && missing.message().contains("缺少"),
                "missing stash items produce detailed, non-mutating hints");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "loadout_capacity")
    public static void capacityChangeMovesContentsWithoutLoss(GameTestHelper test) {
        FakePlayer player = player(test, UUID.randomUUID(), "capacity");
        TacticalInventoryData data = TacticalInventoryAttachments.get(player);
        ItemStack smallRig = marked(Items.LEATHER_CHESTPLATE, "chest_rig", 2, 2);
        data.setGear(TacticalGearSlot.CHEST_RIG, smallRig.copy());
        test.assertTrue(LoadoutPresets.save(player, "小胸挂") == LoadoutPresets.Status.SUCCESS,
                "small container preset saves");

        data.clearGear();
        data.setGear(TacticalGearSlot.CHEST_RIG,
                marked(Items.DIAMOND_CHESTPLATE, "chest_rig", -1, -1));
        for (int i = 0; i < 6; i++) {
            data.setContainer(TacticalContainerLayout.Kind.CHEST_RIG, i,
                    new ItemStack(Items.GOLD_INGOT, 1));
        }

        StashApi.get(player).setCapacity(2);
        StashApi.addItem(player, smallRig.copy());
        StashApi.addItem(player, new ItemStack(Items.STONE, 64));
        LoadoutPresets.ApplyResult result = LoadoutPresets.apply(player, "小胸挂");
        test.assertTrue(result.status() == LoadoutPresets.Status.SUCCESS,
                "smaller container preset applies: " + result.message());
        test.assertTrue(data.getGear(TacticalGearSlot.CHEST_RIG).is(Items.LEATHER_CHESTPLATE),
                "new smaller container is equipped");
        int goldInStash = StashApi.countItem(player, Items.GOLD_INGOT);
        int goldPending = (int) PendingDeliveryApi.snapshot(player).stream()
                .filter(s -> s.is(Items.GOLD_INGOT)).mapToLong(ItemStack::getCount).sum();
        int goldInContainer = 0;
        for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
            if (data.getContainer(TacticalContainerLayout.Kind.CHEST_RIG, i).is(Items.GOLD_INGOT)) {
                goldInContainer++;
            }
        }
        test.assertTrue(goldInStash + goldPending + goldInContainer == 6,
                "swapping to a smaller container conserves all six contents");
        int pendingBeforeClaim = PendingDeliveryApi.count(player);
        test.assertTrue(pendingBeforeClaim > 0, "items that do not fit enter the pending-delivery queue");
        test.assertTrue(StashApi.countItem(player, Items.STONE) == 64,
                "unrelated stash stacks are untouched");

        StashApi.get(player).setCapacity(48);
        int moved = PendingDeliveryApi.claim(player);
        test.assertTrue(moved == pendingBeforeClaim && PendingDeliveryApi.count(player) == 0,
                "pending delivery can be claimed once space returns");
        test.assertTrue(StashApi.countItem(player, Items.GOLD_INGOT) == 6,
                "claim restores the complete queued stack");
        test.succeed();
    }

    private static FakePlayer player(GameTestHelper test, UUID uuid, String name) {
        return new FakePlayer(test.getLevel(), new GameProfile(uuid, name));
    }

    private static ItemStack marked(Item item, String equipment, int columns, int rows) {
        CompoundTag tag = new CompoundTag();
        tag.putString("escapefromblockov:tactical_equipment", equipment);
        if (columns > 0 && rows > 0) {
            tag.putString(TacticalContainerLayout.DATA_KIND, TacticalContainerLayout.Kind.CHEST_RIG.id());
            tag.putInt(TacticalContainerLayout.DATA_COLUMNS, columns);
            tag.putInt(TacticalContainerLayout.DATA_ROWS, rows);
        }
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }
}
