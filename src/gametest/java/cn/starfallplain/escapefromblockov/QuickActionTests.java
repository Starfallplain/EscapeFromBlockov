package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.shortcut.QuickActionExecutor;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionSecurity;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionType;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class QuickActionTests {
    @GameTest(template = "empty")
    public static void securityGates(GameTestHelper test) {
        FakePlayer player = player(test, "gates");
        test.assertTrue(!QuickActionSecurity.alive(null), "null player is not alive");
        test.assertTrue(QuickActionSecurity.alive(player), "healthy fake player is alive");
        test.assertTrue(QuickActionSecurity.canOpenTactical(player), "tactical open allowed while alive");
        test.assertTrue(QuickActionSecurity.canOpenStash(player), "stash open allowed while alive");

        player.getInventory().setItem(0, new ItemStack(Items.STONE));
        test.assertTrue(QuickActionSecurity.resolveMedicalSlot(player) == -1, "stone is not a medical item");
        test.assertTrue(!QuickActionSecurity.canUseMedical(player), "no medical item means use is rejected");
        test.assertTrue(!QuickActionSecurity.validate(player, QuickActionType.USE_MEDICAL),
                "use_medical validation rejects without a medical item");
        test.assertTrue(QuickActionSecurity.validate(player, QuickActionType.OPEN_TACTICAL),
                "open_tactical validation passes while alive");

        player.setHealth(0.0F);
        test.assertTrue(!QuickActionSecurity.alive(player), "dead player is not alive");
        test.assertTrue(!QuickActionSecurity.canOpenTactical(player), "dead player cannot open tactical");
        test.assertTrue(!QuickActionSecurity.canOpenStash(player), "dead player cannot open stash");
        test.assertTrue(!QuickActionSecurity.canUseMedical(player), "dead player cannot use medical");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void medicalSlotResolution(GameTestHelper test) {
        FakePlayer player = player(test, "medical");
        Inventory inventory = player.getInventory();
        ItemStack medical = new ItemStack(ModItems.MEDICAL.get(0).get());

        inventory.setItem(inventory.selected, medical);
        test.assertTrue(QuickActionSecurity.resolveMedicalSlot(player) == inventory.selected,
                "main-hand medical resolves to the selected slot");
        test.assertTrue(QuickActionSecurity.canUseMedical(player), "main-hand medical can be used");
        test.assertTrue(QuickActionSecurity.validate(player, QuickActionType.USE_MEDICAL),
                "use_medical validation passes with a medical item in hand");

        inventory.setItem(inventory.selected, ItemStack.EMPTY);
        inventory.setItem(Inventory.SLOT_OFFHAND, medical.copy());
        test.assertTrue(QuickActionSecurity.resolveMedicalSlot(player) == Inventory.SLOT_OFFHAND,
                "offhand medical resolves to the offhand slot");
        test.assertTrue(QuickActionSecurity.canUseMedical(player), "offhand medical can be used");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void stashEntryAndRejection(GameTestHelper test) {
        FakePlayer player = player(test, "stash");
        test.assertTrue(QuickActionExecutor.execute(player, QuickActionType.OPEN_STASH),
                "open stash executes for an alive player");
        test.assertTrue(!QuickActionExecutor.execute(player, QuickActionType.USE_MEDICAL),
                "use medical is rejected without a medical item");

        player.setHealth(0.0F);
        test.assertTrue(!QuickActionExecutor.execute(player, QuickActionType.OPEN_STASH),
                "dead player cannot open stash");
        test.succeed();
    }

    private static FakePlayer player(GameTestHelper test, String name) {
        return new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), name));
    }
}
