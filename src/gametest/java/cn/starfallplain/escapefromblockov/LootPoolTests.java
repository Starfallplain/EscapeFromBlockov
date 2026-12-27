package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.loot.LootPool;
import cn.starfallplain.escapefromblockov.loot.LootPoolCatalog;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class LootPoolTests {
    @GameTest(template = "empty")
    public static void weightedTierSelectionIsDeterministic(GameTestHelper test) {
        LootPool common = LootPool.of("common", null, null, 100, 0, 0);
        LootPool uncommon = LootPool.of("uncommon", null, null, 0, 100, 0);
        LootPool rare = LootPool.of("rare", null, null, 0, 0, 100);
        LootPool empty = LootPool.of("empty", null, null, 0, 0, 0);

        test.assertTrue(common.pickTier(RandomSource.create(1L)) == LootPool.Tier.COMMON,
                "a common-only pool always rolls common");
        test.assertTrue(uncommon.pickTier(RandomSource.create(1L)) == LootPool.Tier.UNCOMMON,
                "an uncommon-only pool always rolls uncommon");
        test.assertTrue(rare.pickTier(RandomSource.create(1L)) == LootPool.Tier.RARE,
                "a rare-only pool always rolls rare");
        test.assertTrue(empty.pickTier(RandomSource.create(1L)) == LootPool.Tier.EMPTY,
                "a zero-weight pool returns empty");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void catalogResolvesMostSpecificPool(GameTestHelper test) {
        LootPool medical = LootPoolCatalog.resolve("medical", "");
        test.assertTrue("medical".equals(medical.key()) && "medical".equals(medical.containerTag()),
                "container tag resolves to the medical pool");

        LootPool unknown = LootPoolCatalog.resolve("does_not_exist", "");
        test.assertTrue("generic".equals(unknown.key()),
                "an unknown tag falls back to the generic pool");

        LootPool specific = LootPool.of("lab_medical", "medical", "lab", 10, 20, 70);
        LootPoolCatalog.register(specific);
        try {
            LootPool resolved = LootPoolCatalog.resolve("medical", "lab");
            test.assertTrue("lab_medical".equals(resolved.key()),
                    "a matching container+location pool beats a container-only pool");
        } finally {
            LootPoolCatalog.unregister("lab_medical");
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void poolSurvivesNbtRoundTrip(GameTestHelper test) {
        LootPool pool = LootPool.of("medical", "medical", "lab", 10, 20, 70);
        LootPool restored = LootPool.fromNbt(pool.toNbt());

        test.assertTrue(restored.key().equals("medical")
                        && "medical".equals(restored.containerTag())
                        && "lab".equals(restored.locationTag()),
                "pool key and tags survive NBT");
        test.assertTrue(restored.commonWeight() == 10
                        && restored.uncommonWeight() == 20
                        && restored.rareWeight() == 70,
                "pool weights survive NBT");
        test.assertTrue(restored.specificity() == 2, "two tags keep their specificity");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void rollUsesConfiguredTier(GameTestHelper test) {
        LootPool commonOnly = LootPool.of("common_only", null, null, 100, 0, 0);
        ItemStack rolled = commonOnly.roll(RandomSource.create(), test.getLevel().registryAccess());
        test.assertTrue(!rolled.isEmpty(), "a common-only pool rolls an item from the common tag");

        LootPool empty = LootPool.of("none", null, null, 0, 0, 0);
        test.assertTrue(empty.roll(RandomSource.create(), test.getLevel().registryAccess()).isEmpty(),
                "a zero-weight pool rolls an empty stack");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void emptyAndNullTagsRoundTrip(GameTestHelper test) {
        LootPool generic = LootPool.generic();
        CompoundTag tag = generic.toNbt();
        LootPool restored = LootPool.fromNbt(tag);
        test.assertTrue(restored.containerTag() == null && restored.locationTag() == null,
                "generic pool keeps null tags through NBT");
        test.succeed();
    }
}
