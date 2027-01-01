package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.dimension.DimensionApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class DemoYardTests {
    @GameTest(template = "empty")
    public static void entryCanReachGate(GameTestHelper test) {
        var server = test.getLevel().getServer();
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "yard_test"));
        var level = DimensionApi.createVoid(server, key);
        try {
            var exit = new DemoYard(level).build();
            for (BlockPos floor : BlockPos.betweenClosed(DemoYard.ENTRY.below(), exit.pos().below())) {
                test.assertTrue(!level.isEmptyBlock(floor), "continuous floor");
                test.assertTrue(level.isEmptyBlock(floor.above()) && level.isEmptyBlock(floor.above(2)),
                        "the marked lane is walkable");
            }
            test.assertTrue(level.getBlockState(exit.pos().below()).is(Blocks.LIME_CONCRETE), "marked exit");
        } finally {
            test.assertTrue(DimensionApi.remove(server, key).dataDeleted(), "yard files removed");
        }
        test.succeed();
    }
}
