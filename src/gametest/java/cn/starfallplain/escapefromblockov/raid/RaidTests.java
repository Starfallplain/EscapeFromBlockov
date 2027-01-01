package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.dimension.DimensionApi;
import cn.starfallplain.escapefromblockov.economy.EconomyApi;
import cn.starfallplain.escapefromblockov.economy.trader.TraderApi;
import cn.starfallplain.escapefromblockov.extraction.ExtractionCondition;
import cn.starfallplain.escapefromblockov.extraction.ExtractionManager;
import cn.starfallplain.escapefromblockov.extraction.ExtractionPoint;
import cn.starfallplain.escapefromblockov.extraction.ExtractionResult;
import cn.starfallplain.escapefromblockov.hideout.HideoutAttachments;
import cn.starfallplain.escapefromblockov.warehouse.StashApi;
import cn.starfallplain.escapefromblockov.warehouse.StashMenu;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionExecutor;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionType;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class RaidTests {
    // Like GameTestHelper.makeMockServerPlayerInLevel, with the NeoForge attachment channels enabled.
    private static ServerPlayer player(ServerLevel level, String name) {
        return connect(level, new GameProfile(UUID.randomUUID(), name));
    }

    private static ServerPlayer connect(ServerLevel level, GameProfile profile) {
        var player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player,
                CommonListenerCookie.createInitial(profile, false));
        return player;
    }

    private static void disconnect(ServerPlayer player) {
        player.server.getPlayerList().remove(player);
        ((EmbeddedChannel) player.connection.getConnection().channel()).finishAndReleaseAll();
    }

    @GameTest(template = "empty", timeoutTicks = 220)
    public static void concurrentMatchesAndContinuousExit(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var manager = RaidManager.get(server);
        var first = player(test.getLevel(), "alpha");
        var second = player(test.getLevel(), "bravo");
        var teammate = player(test.getLevel(), "charlie");
        var origin = first.position();
        first.getInventory().setItem(0, new ItemStack(Items.EMERALD, 3));

        var a = manager.start(List.of(first, teammate));
        var b = manager.start(List.of(second));
        test.assertTrue(a.id() > 0 && b.id() > 0 && a.id() != b.id(), "two matches start");
        var keyA = first.level().dimension();
        var keyB = second.level().dimension();
        test.assertTrue(keyA != keyB && teammate.level() == first.level(), "unique level per match");
        test.assertTrue(first.blockPosition().equals(DemoYard.ENTRY), "entry spawn");
        test.assertTrue(manager.list().size() == 2, "both raids visible");
        var denied = new RaidNetwork.Query(0, 5).answer(first);
        test.assertTrue(!denied.allowed() && denied.raids().isEmpty() && denied.total() == 0,
                "regular players receive no raid details or counts");
        test.assertTrue(manager.start(List.of(first)).id() == 0, "no double entry");
        test.assertTrue(!cn.starfallplain.escapefromblockov.shortcut.QuickActionSecurity.canOpenStash(first)
                && !RaidManager.canPrepare(first.createCommandSourceStack())
                && TraderApi.buy(first, "fence", Items.IRON_INGOT, 1) == TraderApi.TradeResult.LOCKED,
                "no stash, trade or preparation commands during a raid");

        first.moveTo(DemoYard.EXIT, 0, 0);
        test.runAfterDelay(25, () -> {
            test.assertTrue(manager.list().getFirst().extracting() == 1, "exit timer active");
            first.moveTo(DemoYard.ENTRY, 0, 0);
            test.assertTrue(manager.stop(b.id()), "stop one match");
        });
        test.runAfterDelay(30, () -> {
            test.assertTrue(manager.list().size() == 1 && manager.list().getFirst().extracting() == 0,
                    "leaving the pad resets the countdown");
            test.assertTrue(second.level() == test.getLevel() && server.getLevel(keyB) == null,
                    "stopping returns participants and removes the right dimension");
            first.moveTo(DemoYard.EXIT, 0, 0);
        });
        test.runAfterDelay(120, () ->
                test.assertTrue(first.level().dimension() == keyA, "interrupted time does not count"));
        test.runAfterDelay(135, () -> {
            test.assertTrue(first.level() == test.getLevel() && first.position().distanceTo(origin) < 0.1,
                    "continuous extraction returns player to original position");
            test.assertTrue(first.getInventory().getItem(0).getCount() == 3, "extraction preserves inventory");
            test.assertTrue(!RaidReturn.pending(first) && !manager.leave(first), "return exactly once");
            test.assertTrue(RaidReport.latest(first).startsWith("撤离") && RaidReport.latest(first).contains("3→3"),
                    "report shows carried items before and after extraction");
            test.assertTrue(manager.list().getFirst().players() == 1, "teammate can stay");
            test.assertTrue(manager.leave(teammate), "leave works");
        });
        test.runAfterDelay(140, () -> {
            test.assertTrue(manager.list().isEmpty() && server.getLevel(keyA) == null
                    && !DimensionApi.managedKeys().contains(keyA), "last exit disposes the level");
            for (var player : List.of(first, second, teammate)) disconnect(player);
            test.succeed();
        });
    }

    // FakePlayer.openMenu always returns empty, so exercise the real network-backed menu here.
    @GameTest(template = "empty", batch = "stash")
    public static void stashEntryAndRejection(GameTestHelper test) {
        var player = player(test.getLevel(), "stash");
        try {
            StashApi.addItem(player, new ItemStack(Items.EMERALD, 23));
            test.assertTrue(QuickActionExecutor.execute(player, QuickActionType.OPEN_STASH)
                    && player.containerMenu instanceof StashMenu, "open the authoritative stash");
            var menu = (StashMenu) player.containerMenu;
            test.assertTrue(!QuickActionExecutor.execute(player, QuickActionType.USE_MEDICAL),
                    "use medical is rejected without a medical item");
            menu.quickMoveStack(player, StashMenu.START);
            test.assertTrue(StashApi.isEmpty(player) && player.getInventory().countItem(Items.EMERALD) == 23,
                    "withdraw once");
            menu.quickMoveStack(player, StashMenu.MAIN_INVENTORY_START);
            menu.quickMoveStack(player, StashMenu.MAIN_INVENTORY_START);
            test.assertTrue(StashApi.countItem(player, Items.EMERALD) == 23
                    && player.getInventory().countItem(Items.EMERALD) == 0, "double deposit cannot duplicate");
            for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
            menu.quickMoveStack(player, StashMenu.START);
            test.assertTrue(StashApi.countItem(player, Items.EMERALD) == 23, "full inventory retains items");
            player.closeContainer();
            player.setHealth(0.0F);
            test.assertTrue(!QuickActionExecutor.execute(player, QuickActionType.OPEN_STASH),
                    "dead player cannot open stash");
        } finally {
            disconnect(player);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "profile")
    public static void profileSurvivesRespawn(GameTestHelper test) {
        var player = player(test.getLevel(), "profile");
        EconomyApi.setBalance(player, 520);
        TraderApi.getState(player).setLevel("fence", 3);
        player.getData(HideoutAttachments.PLAYER_HIDEOUT).setLevel("workbench", 2);
        StashApi.addItem(player, new ItemStack(Items.EMERALD, 12));
        var revived = player.server.getPlayerList().respawn(player, false,
                net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        try {
            test.assertTrue(EconomyApi.getBalance(revived) == 520 && TraderApi.getLevel(revived, "fence") == 3
                    && revived.getData(HideoutAttachments.PLAYER_HIDEOUT).getLevel("workbench") == 2
                    && StashApi.countItem(revived, Items.EMERALD) == 12, "profile survives death");
        } finally {
            disconnect(revived);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "raid_logout")
    public static void reconnectAfterDisposal(GameTestHelper test) {
        var level = test.getLevel();
        var manager = RaidManager.get(level.getServer());
        var player = player(level, "delta");
        var origin = player.position();
        test.assertTrue(manager.start(List.of(player)).id() > 0, "start before logout");
        var key = player.level().dimension();
        disconnect(player);
        test.runAfterDelay(5, () -> {
            test.assertTrue(level.getServer().getLevel(key) == null, "logout disposes the last player's raid");
            var rejoined = connect(level, player.getGameProfile());
            test.assertTrue(RaidReport.latest(rejoined).startsWith("断线"), "disconnect outcome is persistent");
            test.assertTrue(rejoined.level() == level && rejoined.position().distanceTo(origin) < 0.1
                    && !RaidReturn.pending(rejoined), "reconnect recovers saved return point");
            disconnect(rejoined);
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void raidPageBoundsAndCodec(GameTestHelper test) {
        var entries = IntStream.rangeClosed(1, 23).mapToObj(id -> new RaidManager.Summary(
                id, test.getLevel().dimension().location(), 3, 1, 599)).toList();
        var page = RaidNetwork.Page.slice(entries, Integer.MAX_VALUE, Integer.MAX_VALUE, true);
        test.assertTrue(page.index() == 2 && page.pages() == 3 && page.raids().size() == 3
                && page.raids().getLast().id() == 23, "last page is reachable and bounded");
        test.assertTrue(RaidNetwork.Page.slice(entries, -1, 0, false).raids().size() == 1,
                "invalid page sizes are clamped");
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), test.getLevel().registryAccess());
        try {
            RaidNetwork.Page.CODEC.encode(buf, page);
            test.assertTrue(RaidNetwork.Page.CODEC.decode(buf).equals(page), "page survives network round trip");
        } finally {
            buf.release();
        }
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 180, batch = "formal_raid")
    public static void formalRaidConditionsAndSettlement(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var manager = RaidManager.get(server);
        var alpha = player(test.getLevel(), "formal-alpha");
        var bravo = player(test.getLevel(), "formal-bravo");
        var origin = alpha.position();
        alpha.getInventory().setItem(0, new ItemStack(Items.EMERALD, 2));

        var started = manager.startFormal(List.of(alpha, bravo));
        test.assertTrue(started.id() > 0 && RaidLedger.activeFormal(alpha),
                "formal raid starts and creates a persistent ledger");
        var level = alpha.serverLevel();
        test.assertTrue(level == bravo.serverLevel(), "formal teammates share the same dimension");
        UUID raidId = RaidLedger.activeRaid(alpha);
        ItemStack loot = new ItemStack(Items.GOLD_INGOT, 2);
        RaidItemTags.markLoot(loot, raidId, "crate");
        alpha.getInventory().setItem(1, loot);

        var extractions = ExtractionManager.get(level);
        extractions.register(new ExtractionPoint("beta_only", DemoYard.EXIT).requiredSpawnGroup("beta"));
        extractions.register(new ExtractionPoint("coop_only", DemoYard.EXIT)
                .condition(ExtractionCondition.COOP));
        test.assertTrue(extractions.validate(level, alpha, "beta_only",
                        level.getGameTime(), level.getDayTime()) == ExtractionResult.WRONG_GROUP,
                "spawn group rejects an exit assigned to another group");
        test.assertTrue(extractions.validate(level, alpha, "coop_only",
                        level.getGameTime(), level.getDayTime()) == ExtractionResult.SUCCESS,
                "coop exit works when another teammate is alive in the same raid");
        test.assertTrue(manager.leave(bravo), "teammate can leave formal raid");
        test.assertTrue(extractions.validate(level, alpha, "coop_only",
                        level.getGameTime(), level.getDayTime()) == ExtractionResult.COOP_NOT_MET,
                "after teammate leaves, coop exit is no longer available");

        alpha.moveTo(DemoYard.EXIT, 0, 0);
        test.runAfterDelay(115, () -> {
            var receipt = RaidReport.latestReceipt(alpha);
            test.assertTrue(receipt != null && receipt.formal()
                            && receipt.outcome() == RaidLedger.Outcome.SUCCESS
                            && receipt.netValue() == 400L,
                    "formal extraction records a once-settled detailed report");
            test.assertTrue(alpha.level() == test.getLevel() && alpha.position().distanceTo(origin) < 0.1,
                    "formal success returns the player to preparation world");
            test.assertTrue(alpha.getInventory().isEmpty()
                            && (StashApi.countItem(alpha, Items.EMERALD)
                            + StashApi.countItem(alpha, Items.GOLD_INGOT) >= 4),
                    "formal extracted items are delivered to the stash");
            for (var p : List.of(alpha, bravo)) disconnect(p);
            test.succeed();
        });
    }
}
