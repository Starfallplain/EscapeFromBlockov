package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.economy.EconomyApi;
import cn.starfallplain.escapefromblockov.economy.PlayerWallet;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class EconomyTests {
    @GameTest(template = "empty")
    public static void walletArithmeticAndClamp(GameTestHelper test) {
        PlayerWallet wallet = new PlayerWallet();
        test.assertTrue(wallet.getBalance() == 0L, "new wallet starts at zero");

        test.assertTrue(wallet.add(150_000L) == 150_000L, "add returns the new balance");
        test.assertTrue(wallet.canAfford(150_000L), "wallet affords its whole balance");
        test.assertTrue(!wallet.canAfford(150_001L), "wallet refuses an amount above balance");
        test.assertTrue(wallet.spend(120_000L), "spend succeeds with sufficient funds");
        test.assertTrue(wallet.getBalance() == 30_000L, "spend subtracts the exact amount");
        test.assertTrue(!wallet.spend(30_001L), "spend fails without changing the balance");
        test.assertTrue(wallet.getBalance() == 30_000L, "failed spend leaves balance untouched");
        test.assertTrue(wallet.spend(0L), "spending zero is a no-op success");

        PlayerWallet other = new PlayerWallet(5_000L);
        test.assertTrue(wallet.transferTo(other, 10_000L), "transfer succeeds when funded");
        test.assertTrue(wallet.getBalance() == 20_000L && other.getBalance() == 15_000L,
                "transfer moves the exact amount");
        test.assertTrue(!wallet.transferTo(other, 20_001L), "transfer fails when underfunded");
        test.assertTrue(!wallet.transferTo(other, 0L), "zero and negative transfers are rejected");

        wallet.setBalance(-5L);
        wallet.sanitize();
        test.assertTrue(wallet.getBalance() == 0L, "sanitize clamps negative balances");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void walletNbtAndAttachment(GameTestHelper test) {
        PlayerWallet wallet = new PlayerWallet(123_456L);
        PlayerWallet restored = new PlayerWallet();
        restored.deserializeNBT(test.getLevel().registryAccess(),
                wallet.serializeNBT(test.getLevel().registryAccess()));
        test.assertTrue(restored.getBalance() == 123_456L, "balance survives an NBT round trip");

        FakePlayer player = player(test, "eco");
        PlayerWallet attached = EconomyApi.get(player);
        attached.setBalance(77L);
        test.assertTrue(EconomyApi.getBalance(player) == 77L, "attachment reads back the same wallet");
        test.assertTrue(EconomyApi.get(player) == attached, "attachment returns a stable instance");
        test.succeed();
    }

    private static FakePlayer player(GameTestHelper test, String name) {
        return new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), name));
    }
}
