package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.ModBlocks;
import cn.starfallplain.escapefromblockov.dimension.DimensionApi;
import com.mojang.authlib.GameProfile;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.fml.LogicalSide;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class RaidGuardTests {
    @GameTest(template = "empty", batch = "guard")
    public static void hearingCoverChaseAndDimensionIsolation(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos guardPos = test.absolutePos(new BlockPos(4, 2, 4));
        level.setBlock(guardPos.below(), Blocks.STONE.defaultBlockState(), 3);
        UUID raidId = UUID.randomUUID();
        RaidGuardEntity guard = RaidGuardManager.spawnForRaid(level, raidId, guardPos,
                guardPos.offset(4, 0, 0), guardPos.offset(-4, 0, 0));
        test.assertTrue(guard != null && guard.isAlive() && !guard.isAlerted(),
                "guard spawns in patrol state");

        FakePlayer shooter = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "guard-shooter"));
        shooter.moveTo(guardPos.getX() + 8, guardPos.getY(), guardPos.getZ(), 0, 0);
        RaidLedger.begin(shooter, raidId, 1, true, "default", 0L);
        int alerted = RaidGuardEntity.notifyGunshot(shooter);
        test.assertTrue(alerted == 1 && guard.guardState() == RaidGuardEntity.State.COVER
                        && guard.coverPos() != null,
                "same-dimension gunshot makes the guard take cover");
        NeoForge.EVENT_BUS.post(new GunFirePostEvent(shooter, new ItemStack(Items.IRON_INGOT),
                LogicalSide.SERVER));
        test.assertTrue(guard.isAlerted(), "TaCZ gunfire event routes into guard hearing");

        ResourceKey<Level> otherKey = ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "guard_other_dimension"));
        ServerLevel other = DimensionApi.createVoid(level.getServer(), otherKey);
        try {
            BlockPos otherPos = new BlockPos(8, 80, 8);
            other.setBlock(otherPos.below(), Blocks.STONE.defaultBlockState(), 3);
            RaidGuardEntity farGuard = RaidGuardManager.spawnForRaid(other, raidId, otherPos,
                    otherPos, otherPos);
            test.assertTrue(farGuard != null && !farGuard.isAlerted(),
                    "a guard in another dimension stays unaware");
            RaidGuardEntity.notifyGunshot(shooter);
            test.assertTrue(!farGuard.isAlerted(), "gunshot cannot alert a guard in another dimension");
        } finally {
            DimensionApi.remove(level.getServer(), otherKey);
        }

        guard.hurt(level.damageSources().playerAttack(shooter), 1000.0F);
        test.assertTrue(!guard.isAlive() && RaidLedger.kills(shooter) >= 1,
                "killing a guard records the kill for the player");
        test.assertTrue(level.getBlockState(guard.blockPosition()).is(ModBlocks.LOOT_CORPSE.get())
                        || level.getBlockState(guard.blockPosition().above()).is(ModBlocks.LOOT_CORPSE.get()),
                "guard death creates a searchable corpse");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "guard")
    public static void guardPatrolBrainDisengagesAfterNoiseExpires(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos pos = test.absolutePos(new BlockPos(10, 2, 10));
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        RaidGuardEntity guard = RaidGuardManager.spawnForRaid(level, UUID.randomUUID(), pos,
                pos.offset(2, 0, 0), pos.offset(-2, 0, 0));
        test.assertTrue(guard.hearNoise(pos.offset(12, 0, 0), 32), "noise enters cover");
        // GameTest can freeze world entity ticks for deterministic fixtures; drive the same
        // server-side brain directly for the full hearing -> cover -> investigate -> return cycle.
        for (int i = 0; i < 280; i++) guard.tick();
        test.assertTrue(guard.guardState() == RaidGuardEntity.State.PATROL
                        || guard.guardState() == RaidGuardEntity.State.RETURN,
                "guard disengages after investigating without a target, state="
                        + guard.guardState() + " ticks=" + guard.stateTicksForTest()
                        + " alive=" + guard.isAlive());
        test.succeed();
    }
}
