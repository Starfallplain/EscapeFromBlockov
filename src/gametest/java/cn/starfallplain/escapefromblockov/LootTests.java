package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.loot.LootRoller;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class LootTests {
    @GameTest(template = "empty")
    public static void pickIsDeterministicAndSafe(GameTestHelper test) {
        List<ItemStack> options = List.of(
                new ItemStack(Items.APPLE),
                new ItemStack(Items.STONE),
                new ItemStack(Items.IRON_INGOT));

        ItemStack first = LootRoller.pick(RandomSource.create(1L), options);
        ItemStack repeat = LootRoller.pick(RandomSource.create(1L), options);
        test.assertTrue(!first.isEmpty(), "pick returns one of the supplied options");
        test.assertTrue(ItemStack.isSameItemSameComponents(first, repeat),
                "pick is deterministic for the same seed");
        test.assertTrue(options.stream().anyMatch(o -> ItemStack.isSameItemSameComponents(o, first)),
                "pick only returns an item from the supplied list");
        test.assertTrue(LootRoller.pick(RandomSource.create(), List.of()).isEmpty(),
                "pick returns empty for an empty list");
        test.assertTrue(LootRoller.pick(RandomSource.create(), null).isEmpty(),
                "pick returns empty for a null list");
        test.succeed();
    }
}
