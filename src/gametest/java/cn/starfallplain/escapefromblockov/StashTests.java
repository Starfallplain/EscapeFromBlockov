package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.warehouse.PlayerStash;
import cn.starfallplain.escapefromblockov.warehouse.StashApi;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class StashTests {
    @GameTest(template = "empty")
    public static void depositMergeAndWithdraw(GameTestHelper test) {
        PlayerStash stash = new PlayerStash();
        test.assertTrue(stash.getCapacity() == PlayerStash.DEFAULT_CAPACITY
                        && stash.getSlots() == PlayerStash.DEFAULT_CAPACITY,
                "default stash is a fixed capacity of empty slots");
        test.assertTrue(stash.isEmpty(), "a fresh stash is empty");

        test.assertTrue(stash.addItem(new ItemStack(Items.STONE, 40)).isEmpty(),
                "first deposit fits entirely");
        test.assertTrue(stash.addItem(new ItemStack(Items.STONE, 40)).isEmpty(),
                "second deposit merges into the open space");
        test.assertTrue(stash.countItem(Items.STONE) == 80, "count sums across merged slots");
        test.assertTrue(stash.getSlot(0).getCount() == 64 && stash.getSlot(1).getCount() == 16,
                "deposit fills one stack to max and starts a second");

        test.assertTrue(stash.addItem(new ItemStack(Items.APPLE, 5)).isEmpty(),
                "a different item occupies the next empty slot");
        ItemStack removed = stash.removeItem(Items.STONE, 70);
        test.assertTrue(removed.is(Items.STONE) && removed.getCount() == 70, "withdraw removes across slots");
        test.assertTrue(stash.countItem(Items.STONE) == 10, "withdraw leaves the remainder");
        test.assertTrue(stash.countItem(Items.APPLE) == 5, "other items are untouched");
        test.assertTrue(stash.removeItem(Items.DIAMOND, 1).isEmpty(), "withdrawing a missing item is empty");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void capacityNbtAndAttachment(GameTestHelper test) {
        PlayerStash stash = new PlayerStash();
        stash.setCapacity(6);
        stash.addItem(new ItemStack(Items.IRON_INGOT, 3));
        stash.addItem(new ItemStack(Items.GOLD_INGOT, 9));
        test.assertTrue(stash.getSlots() == 6, "capacity change resizes the slot list");
        test.assertTrue(stash.countItem(Items.GOLD_INGOT) == 9, "resized stash keeps deposited items");

        PlayerStash restored = new PlayerStash();
        restored.deserializeNBT(test.getLevel().registryAccess(),
                stash.serializeNBT(test.getLevel().registryAccess()));
        test.assertTrue(restored.getCapacity() == 6, "capacity survives an NBT round trip");
        test.assertTrue(restored.countItem(Items.IRON_INGOT) == 3
                        && restored.countItem(Items.GOLD_INGOT) == 9,
                "item stacks survive an NBT round trip");

        FakePlayer player = player(test, "stash");
        StashApi.addItem(player, new ItemStack(Items.APPLE, 4));
        test.assertTrue(StashApi.countItem(player, Items.APPLE) == 4, "attachment reads back the same stash");
        StashApi.clear(player);
        test.assertTrue(StashApi.isEmpty(player), "clear empties the attachment stash");
        test.succeed();
    }

    private static FakePlayer player(GameTestHelper test, String name) {
        return new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), name));
    }
}
