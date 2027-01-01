package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.extraction.ExtractionCondition;
import cn.starfallplain.escapefromblockov.extraction.ExtractionLootSink;
import cn.starfallplain.escapefromblockov.extraction.ExtractionManager;
import cn.starfallplain.escapefromblockov.extraction.ExtractionOutcome;
import cn.starfallplain.escapefromblockov.extraction.ExtractionPoint;
import cn.starfallplain.escapefromblockov.extraction.ExtractionResult;
import cn.starfallplain.escapefromblockov.extraction.ExtractionWallet;
import cn.starfallplain.escapefromblockov.raid.RaidLedger;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class ExtractionTests {
    @GameTest(template = "empty")
    public static void timeWindowAndConditionLogic(GameTestHelper test) {
        ExtractionPoint daytime = new ExtractionPoint("daytime", BlockPos.ZERO)
                .openWindow(false, 1000, 2000);
        test.assertTrue(daytime.isOpenAt(1500) && daytime.isOpenAt(1000) && daytime.isOpenAt(2000),
                "a daytime window includes its bounds");
        test.assertTrue(!daytime.isOpenAt(999) && !daytime.isOpenAt(2001),
                "a daytime window excludes times outside its bounds");

        ExtractionPoint overnight = new ExtractionPoint("overnight", BlockPos.ZERO)
                .openWindow(false, 22000, 2000);
        test.assertTrue(overnight.isOpenAt(23000) && overnight.isOpenAt(0) && overnight.isOpenAt(2000),
                "an overnight window wraps across midnight");
        test.assertTrue(!overnight.isOpenAt(5000), "an overnight window is closed mid-day");

        FakePlayer player = player(test, "condition");
        test.assertTrue(new ExtractionPoint("all", BlockPos.ZERO).allows(player),
                "the default ALL condition allows anyone");
        test.assertTrue(!new ExtractionPoint("none", BlockPos.ZERO)
                        .condition(ExtractionCondition.NONE).allows(player),
                "the NONE condition rejects everyone");
        test.assertTrue(!new ExtractionPoint("whitelist", BlockPos.ZERO)
                        .addAllowedPlayer(UUID.randomUUID()).allows(player),
                "a player allow-list rejects an unlisted player");
        test.assertTrue(new ExtractionPoint("whitelist", BlockPos.ZERO)
                        .addAllowedPlayer(player.getUUID()).allows(player),
                "a player allow-list admits a listed player");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void attemptRejectsConditionTimeAndFee(GameTestHelper test) {
        FakePlayer player = player(test, "reject");
        ExtractionManager manager = new ExtractionManager();

        test.assertTrue(manager.attempt(test.getLevel(), player, "missing",
                ExtractionWallet.NO_COST, null) == ExtractionResult.UNKNOWN_POINT,
                "an unknown point reports UNKNOWN_POINT");

        manager.register(new ExtractionPoint("blocked", BlockPos.ZERO)
                .condition(ExtractionCondition.NONE));
        test.assertTrue(manager.attempt(test.getLevel(), player, "blocked",
                ExtractionWallet.NO_COST, null) == ExtractionResult.CONDITION_REJECTED,
                "a disabled point reports CONDITION_REJECTED");

        manager.register(new ExtractionPoint("timed", BlockPos.ZERO)
                .openWindow(false, 1000, 2000));
        test.assertTrue(manager.attempt(test.getLevel(), player, "timed",
                ExtractionWallet.NO_COST, null, 0L, 500L) == ExtractionResult.NOT_OPEN,
                "a closed point reports NOT_OPEN");
        test.assertTrue(manager.attempt(test.getLevel(), player, "timed",
                ExtractionWallet.NO_COST, null, 0L, 1500L) == ExtractionResult.SUCCESS,
                "an open point succeeds with no fee");

        manager.register(new ExtractionPoint("paid", BlockPos.ZERO).fee(50L));
        long[] balance = {30L};
        ExtractionWallet wallet = amount -> {
            if (balance[0] < amount) {
                return false;
            }
            balance[0] -= amount;
            return true;
        };
        test.assertTrue(manager.attempt(test.getLevel(), player, "paid",
                wallet, null) == ExtractionResult.INSUFFICIENT_FUNDS,
                "an underfunded wallet reports INSUFFICIENT_FUNDS");
        test.assertTrue(balance[0] == 30L, "a refused fee leaves the wallet untouched");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void feeChargedAndSuccessState(GameTestHelper test) {
        FakePlayer player = player(test, "success");
        ExtractionManager manager = new ExtractionManager();
        manager.register(new ExtractionPoint("paid", BlockPos.ZERO).fee(30L));

        long[] balance = {100L};
        ExtractionWallet wallet = amount -> {
            if (balance[0] < amount) {
                return false;
            }
            balance[0] -= amount;
            return true;
        };
        test.assertTrue(manager.attempt(test.getLevel(), player, "paid",
                wallet, null) == ExtractionResult.SUCCESS, "a funded fee succeeds");
        test.assertTrue(balance[0] == 70L, "a successful fee charges the exact amount");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void formalGatesAndOneShotFeeAreAuthoritative(GameTestHelper test) {
        FakePlayer player = player(test, "formal");
        RaidLedger.begin(player, UUID.randomUUID(), 1, true, "alpha", 0L);
        ExtractionManager manager = new ExtractionManager();
        manager.register(new ExtractionPoint("beta", BlockPos.ZERO).requiredSpawnGroup("beta"));
        manager.register(new ExtractionPoint("coop", BlockPos.ZERO).condition(ExtractionCondition.COOP));

        test.assertTrue(manager.validate(test.getLevel(), player, "beta", 0L, 0L)
                        == ExtractionResult.WRONG_GROUP,
                "wrong spawn group is rejected with a specific reason");
        test.assertTrue(manager.validate(test.getLevel(), player, "coop", 0L, 0L)
                        == ExtractionResult.COOP_NOT_MET,
                "coop gate rejects a player without a living teammate");

        manager.register(new ExtractionPoint("once", BlockPos.ZERO).oneShot(true).fee(30L));
        long[] balance = {100L};
        ExtractionWallet wallet = amount -> {
            if (balance[0] < amount) return false;
            balance[0] -= amount;
            return true;
        };
        test.assertTrue(manager.attempt(test.getLevel(), player, "once", wallet, null,
                        1000L, 0L) == ExtractionResult.SUCCESS && balance[0] == 70L,
                "one-shot formal fee is charged once");
        test.assertTrue(manager.attempt(test.getLevel(), player, "once", wallet, null,
                        1001L, 0L) == ExtractionResult.ALREADY_USED && balance[0] == 70L,
                "repeating a consumed one-shot exit cannot charge twice");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void cooldownAndOneShotEnforcement(GameTestHelper test) {
        FakePlayer player = player(test, "cooldown");
        ExtractionManager manager = new ExtractionManager();
        manager.register(new ExtractionPoint("cooldown", BlockPos.ZERO).cooldownTicks(100L));
        manager.register(new ExtractionPoint("once", BlockPos.ZERO).oneShot(true));

        test.assertTrue(manager.attempt(test.getLevel(), player, "cooldown",
                ExtractionWallet.NO_COST, null, 1000L, 0L) == ExtractionResult.SUCCESS,
                "first cooldown use succeeds");
        test.assertTrue(manager.attempt(test.getLevel(), player, "cooldown",
                ExtractionWallet.NO_COST, null, 1050L, 0L) == ExtractionResult.ON_COOLDOWN,
                "a use inside the cooldown window reports ON_COOLDOWN");
        test.assertTrue(manager.attempt(test.getLevel(), player, "cooldown",
                ExtractionWallet.NO_COST, null, 1100L, 0L) == ExtractionResult.SUCCESS,
                "a use after the cooldown window succeeds");

        test.assertTrue(manager.attempt(test.getLevel(), player, "once",
                ExtractionWallet.NO_COST, null) == ExtractionResult.SUCCESS,
                "first one-shot use succeeds");
        test.assertTrue(manager.attempt(test.getLevel(), player, "once",
                ExtractionWallet.NO_COST, null) == ExtractionResult.ALREADY_USED,
                "a consumed one-shot point reports ALREADY_USED");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void recoverLootOutcomeHandsInventoryToSink(GameTestHelper test) {
        FakePlayer player = player(test, "loot");
        player.getInventory().setItem(0, new ItemStack(Items.STONE, 5));
        player.getInventory().setItem(1, new ItemStack(Items.APPLE, 3));

        List<ItemStack> recovered = new ArrayList<>();
        ExtractionLootSink sink = (p, loot) -> recovered.addAll(loot);
        ExtractionManager manager = new ExtractionManager();
        manager.register(new ExtractionPoint("recover", BlockPos.ZERO)
                .outcome(ExtractionOutcome.RECOVER_LOOT));

        test.assertTrue(manager.attempt(test.getLevel(), player, "recover",
                ExtractionWallet.NO_COST, sink) == ExtractionResult.SUCCESS,
                "a recover-loot extraction succeeds");
        test.assertTrue(recovered.stream().anyMatch(s -> s.is(Items.STONE) && s.getCount() == 5)
                        && recovered.stream().anyMatch(s -> s.is(Items.APPLE) && s.getCount() == 3),
                "the sink receives copies of the carried loot");
        test.assertTrue(player.getInventory().countItem(Items.STONE) == 0
                        && player.getInventory().countItem(Items.APPLE) == 0,
                "recovered loot is cleared from the player inventory");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void pointsAndUsageSurvivePersistence(GameTestHelper test) {
        FakePlayer player = player(test, "persist");
        ExtractionManager manager = new ExtractionManager();
        manager.register(new ExtractionPoint("once", BlockPos.ZERO)
                .oneShot(true)
                .fee(10L)
                .openWindow(false, 0, 12000)
                .destination(new BlockPos(1, 2, 3)));
        test.assertTrue(manager.attempt(test.getLevel(), player, "once",
                ExtractionWallet.NO_COST, null, 500L, 6000L) == ExtractionResult.SUCCESS,
                "seed a successful one-shot use");

        CompoundTag tag = manager.save(new CompoundTag(), test.getLevel().registryAccess());
        ExtractionManager restored = ExtractionManager.load(tag, test.getLevel().registryAccess());

        ExtractionPoint point = restored.getPoint("once");
        test.assertTrue(point != null, "the point survives persistence");
        test.assertTrue(point.oneShot() && point.fee() == 10L
                        && point.destination().equals(new BlockPos(1, 2, 3)),
                "point configuration survives persistence");
        test.assertTrue(restored.attempt(test.getLevel(), player, "once",
                ExtractionWallet.NO_COST, null) == ExtractionResult.ALREADY_USED,
                "one-shot usage survives persistence");
        test.succeed();
    }

    private static FakePlayer player(GameTestHelper test, String name) {
        return new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), name));
    }
}
