package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class SettlementTests {
    @GameTest(template = "empty", batch = "settlement")
    public static void formalExtractionUsesOwnershipAndIsIdempotent(GameTestHelper test) {
        FakePlayer player = player(test, "extract");
        UUID raidId = UUID.randomUUID();
        player.getInventory().setItem(0, new ItemStack(Items.EMERALD, 3));
        RaidLedger.begin(player, raidId, 7, true, "alpha", 100L);

        ItemStack loot = new ItemStack(Items.GOLD_INGOT, 2);
        RaidItemTags.markLoot(loot, raidId, "crate");
        player.getInventory().setItem(1, loot);
        RaidLedger.addKill(player, raidId);
        StashApi.get(player).setCapacity(1);

        RaidLedger.Settlement first = RaidLedger.settle(player, raidId, RaidLedger.Outcome.SUCCESS, true, 42);
        test.assertTrue(first.receipt().outcome() == RaidLedger.Outcome.SUCCESS
                        && first.receipt().formal()
                        && first.receipt().netValue() == 400L,
                "formal report uses only acquired loot value");
        test.assertTrue(first.receipt().entryCount() == 3 && first.receipt().exitCount() == 5
                        && first.receipt().kills() == 1,
                "entry/exit manifests and kills are recorded");
        test.assertTrue(player.getInventory().isEmpty() && TacticalInventoryAttachments.getExistingOrNull(player) == null,
                "formal success clears carried storage after delivery");
        int pending = PendingDeliveryApi.count(player);
        int stash = StashApi.countItem(player, Items.EMERALD) + StashApi.countItem(player, Items.GOLD_INGOT);
        test.assertTrue(stash + pending == 5 && pending > 0,
                "stash overflow is preserved in the pending-delivery queue");

        RaidLedger.Settlement repeat = RaidLedger.settle(player, raidId, RaidLedger.Outcome.SUCCESS, true, 42);
        test.assertTrue(repeat.receipt().equals(first.receipt())
                        && PendingDeliveryApi.count(player) == pending
                        && StashApi.countItem(player, Items.EMERALD) + StashApi.countItem(player, Items.GOLD_INGOT) == stash,
                "repeated settlement is an idempotent receipt lookup");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "settlement")
    public static void deathKeepsProtectedSlotsAndRecordsDrops(GameTestHelper test) {
        FakePlayer player = player(test, "death");
        TacticalInventoryData data = TacticalInventoryAttachments.get(player);
        UUID raidId = UUID.randomUUID();
        player.getInventory().setItem(0, new ItemStack(Items.EMERALD, 3));
        data.setGear(TacticalGearSlot.SPECIAL, marked(Items.LEATHER, "special"));
        data.setContainer(TacticalContainerLayout.Kind.SPECIAL, 0, new ItemStack(Items.GOLD_INGOT, 2));
        data.setGear(TacticalGearSlot.CHEST_RIG, marked(Items.LEATHER_CHESTPLATE, "chest_rig"));
        data.setContainer(TacticalContainerLayout.Kind.CHEST_RIG, 0, new ItemStack(Items.IRON_INGOT, 1));
        RaidLedger.begin(player, raidId, 8, true, "alpha", 0L);

        RaidLedger.Settlement settlement = RaidLedger.settle(player, raidId, RaidLedger.Outcome.DEATH, true, 91);
        test.assertTrue(settlement.receipt().outcome() == RaidLedger.Outcome.DEATH
                        && !settlement.receipt().alive()
                        && settlement.receipt().droppedCount() >= 5
                        && settlement.receipt().protectedCount() >= 3,
                "death receipt separates drops from protected gear and contents");
        test.assertTrue(player.getInventory().isEmpty()
                        && data.getGear(TacticalGearSlot.CHEST_RIG).isEmpty()
                        && data.getContainer(TacticalContainerLayout.Kind.CHEST_RIG, 0).isEmpty(),
                "non-protected carried items are removed");
        test.assertTrue(data.getGear(TacticalGearSlot.SPECIAL).is(Items.LEATHER)
                        && data.getContainer(TacticalContainerLayout.Kind.SPECIAL, 0).is(Items.GOLD_INGOT)
                        && data.getContainer(TacticalContainerLayout.Kind.SPECIAL, 0).getCount() == 2,
                "protected special container and contents survive death");
        test.assertTrue(settlement.dropped().stream().anyMatch(s -> s.is(Items.EMERALD))
                        && settlement.dropped().stream().anyMatch(s -> s.is(Items.IRON_INGOT)),
                "dropped list contains inventory, armor/gear and non-protected container contents");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "settlement")
    public static void disconnectFailureIsRecordedOnceAsMissing(GameTestHelper test) {
        FakePlayer player = player(test, "missing");
        UUID raidId = UUID.randomUUID();
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 2));
        RaidLedger.begin(player, raidId, 9, true, "alpha", 0L);

        RaidLedger.Settlement first = RaidLedger.settle(player, raidId, RaidLedger.Outcome.DISCONNECT, true, 15);
        int missing = first.receipt().missingCount();
        test.assertTrue(first.receipt().outcome() == RaidLedger.Outcome.DISCONNECT
                        && missing >= 2
                        && player.getInventory().isEmpty(),
                "formal disconnect removes non-protected carried items and records them as missing");
        RaidLedger.Settlement repeat = RaidLedger.settle(player, raidId, RaidLedger.Outcome.DISCONNECT, true, 15);
        test.assertTrue(repeat.receipt().missingCount() == missing
                        && PendingDeliveryApi.count(player) == 0,
                "retrying disconnect settlement cannot duplicate losses or deliveries");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "settlement")
    public static void practiceLeaveKeepsCarriedItems(GameTestHelper test) {
        FakePlayer player = player(test, "practice");
        UUID raidId = UUID.randomUUID();
        player.getInventory().setItem(0, new ItemStack(Items.EMERALD, 2));
        RaidLedger.begin(player, raidId, 10, false, "default", 0L);
        RaidLedger.Settlement settlement = RaidLedger.settle(
                player, raidId, RaidLedger.Outcome.LEAVE, false, 12);
        test.assertTrue(settlement.receipt().outcome() == RaidLedger.Outcome.LEAVE
                        && !settlement.receipt().formal()
                        && player.getInventory().countItem(Items.EMERALD) == 2
                        && PendingDeliveryApi.count(player) == 0,
                "practice leave keeps carried items and does not queue or duplicate them");
        test.succeed();
    }

    private static FakePlayer player(GameTestHelper test, String name) {
        return new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), name));
    }

    private static ItemStack marked(Item item, String equipment) {
        CompoundTag tag = new CompoundTag();
        tag.putString("escapefromblockov:tactical_equipment", equipment);
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }
}
