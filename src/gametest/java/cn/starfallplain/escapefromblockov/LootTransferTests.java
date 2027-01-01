package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.raid.RaidItemTags;
import cn.starfallplain.escapefromblockov.raid.RaidLedger;
import cn.starfallplain.escapefromblockov.loot.LootTransferMenu;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class LootTransferTests {
    @GameTest(template = "empty", batch = "loot_transfer")
    public static void revealThenTakeMarksRaidSource(GameTestHelper test) {
        BlockPos pos = test.absolutePos(new BlockPos(2, 2, 2));
        test.getLevel().setBlock(pos, ModBlocks.LOOT_CRATE.get().defaultBlockState(), 3);
        LootCrateBlockEntity crate = (LootCrateBlockEntity) test.getLevel().getBlockEntity(pos);
        test.assertTrue(crate != null, "crate block entity exists");

        FakePlayer player = player(test, "looter");
        UUID raidId = UUID.randomUUID();
        RaidLedger.begin(player, raidId, 1, true, "alpha", 0L);
        crate.populate(List.of(new ItemStack(Items.APPLE, 2), new ItemStack(Items.IRON_INGOT, 1)));
        long start = test.getLevel().getGameTime();
        crate.beginSearch(start);
        crate.advanceReveal(start + LootCrateBlockEntity.SEARCH_TICKS);
        test.assertTrue(crate.isRevealed(0) && !crate.isRevealed(1),
                "items reveal one at a time after the search delay");
        crate.advanceReveal(start + LootCrateBlockEntity.SEARCH_TICKS
                + LootCrateBlockEntity.REVEAL_INTERVAL_TICKS);
        test.assertTrue(crate.isRevealed(1), "next item reveals on the following interval");

        LootTransferMenu menu = new LootTransferMenu(1, player.getInventory(), pos);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        test.assertTrue(menu.getCarried().is(Items.APPLE) && menu.getCarried().getCount() == 2,
                "revealed slot can be picked up");
        test.assertTrue(RaidItemTags.isLootFrom(menu.getCarried(), raidId),
                "looted stack is tagged with the active raid source");
        test.assertTrue(crate.inventory.getStackInSlot(0).isEmpty(), "picked item is removed from the crate");
        test.assertTrue(crate.extractRevealed(player, 2, 1).isEmpty(),
                "unrevealed or missing items cannot be extracted");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "loot_transfer")
    public static void simultaneousLootersCannotDuplicateItem(GameTestHelper test) {
        BlockPos pos = test.absolutePos(new BlockPos(4, 2, 2));
        test.getLevel().setBlock(pos, ModBlocks.LOOT_CRATE.get().defaultBlockState(), 3);
        LootCrateBlockEntity crate = (LootCrateBlockEntity) test.getLevel().getBlockEntity(pos);
        crate.populate(List.of(new ItemStack(Items.EMERALD, 3)));
        long start = test.getLevel().getGameTime();
        crate.beginSearch(start);
        crate.advanceReveal(start + LootCrateBlockEntity.SEARCH_TICKS);

        FakePlayer first = player(test, "first");
        FakePlayer second = player(test, "second");
        LootTransferMenu firstMenu = new LootTransferMenu(2, first.getInventory(), pos);
        LootTransferMenu secondMenu = new LootTransferMenu(3, second.getInventory(), pos);
        firstMenu.clicked(0, 0, ClickType.PICKUP, first);
        secondMenu.clicked(0, 0, ClickType.PICKUP, second);
        int got = firstMenu.getCarried().getCount() + secondMenu.getCarried().getCount();
        test.assertTrue(got == 3 && (firstMenu.getCarried().isEmpty() || secondMenu.getCarried().isEmpty()),
                "only one looter receives the shared stack");
        test.assertTrue(crate.inventory.getStackInSlot(0).isEmpty(), "container is empty after the single take");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "loot_transfer")
    public static void corpseUsesSearchableContainer(GameTestHelper test) {
        BlockPos pos = test.absolutePos(new BlockPos(6, 2, 2));
        boolean placed = cn.starfallplain.escapefromblockov.raid.RaidCorpse.place(
                test.getLevel(), pos, List.of(new ItemStack(Items.GOLD_INGOT, 2)));
        test.assertTrue(placed && test.getLevel().getBlockState(pos).is(ModBlocks.LOOT_CORPSE.get()),
                "corpse creates a loot corpse block");
        LootCrateBlockEntity corpse = (LootCrateBlockEntity) test.getLevel().getBlockEntity(pos);
        test.assertTrue(corpse != null && corpse.inventory.getStackInSlot(0).is(Items.GOLD_INGOT),
                "corpse contents are stored in the searchable block entity");
        corpse.beginSearch(test.getLevel().getGameTime());
        corpse.advanceReveal(test.getLevel().getGameTime() + LootCrateBlockEntity.SEARCH_TICKS);
        FakePlayer player = player(test, "corpse-looter");
        ItemStack taken = corpse.extractRevealed(player, 0, 2);
        test.assertTrue(taken.getCount() == 2 && corpse.isEmpty(),
                "corpse can be searched and emptied");
        test.succeed();
    }

    private static FakePlayer player(GameTestHelper test, String name) {
        return new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), name));
    }
}
