package cn.starfallplain.escapefromblockov.extraction;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.economy.EconomyApi;
import cn.starfallplain.escapefromblockov.warehouse.StashApi;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Debug/server command for extraction points.
 *
 * <p>{@code /efbextract list|add <id> <x> <y> <z>|remove <id>|use <id>}. Advanced configuration
 * (conditions, open windows, fees, cooldowns and one-shot flags) is exposed through
 * {@link ExtractionApi} instead of a wall of command flags.</p>
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class ExtractionCommand {
    private ExtractionCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("efbextract")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("add")
                        .then(Commands.argument("id", StringArgumentType.string())
                                .then(Commands.argument("x", IntegerArgumentType.integer())
                                        .then(Commands.argument("y", IntegerArgumentType.integer())
                                                .then(Commands.argument("z", IntegerArgumentType.integer())
                                                        .executes(ctx -> add(ctx.getSource(),
                                                                StringArgumentType.getString(ctx, "id"),
                                                                IntegerArgumentType.getInteger(ctx, "x"),
                                                                IntegerArgumentType.getInteger(ctx, "y"),
                                                                IntegerArgumentType.getInteger(ctx, "z"))))))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("id", StringArgumentType.string())
                                .executes(ctx -> remove(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "id")))))
                .then(Commands.literal("use")
                        .then(Commands.argument("id", StringArgumentType.string())
                                .executes(ctx -> use(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "id"))))));
    }

    private static int list(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<ExtractionPoint> points = ExtractionApi.points(player.serverLevel());
        if (points.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No extraction points registered."), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal(
                "Extraction points: " + points.stream().map(ExtractionPoint::id).toList()), false);
        return points.size();
    }

    private static int add(CommandSourceStack source, String id, int x, int y, int z)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ExtractionPoint point = new ExtractionPoint(id, player.blockPosition())
                .destination(new BlockPos(x, y, z));
        ExtractionApi.register(player.serverLevel(), point);
        source.sendSuccess(() -> Component.literal("Registered extraction point " + id), false);
        return 1;
    }

    private static int remove(CommandSourceStack source, String id) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        boolean removed = ExtractionApi.remove(player.serverLevel(), id);
        source.sendSuccess(() -> Component.literal(
                removed ? "Removed extraction point " + id : "Unknown extraction point " + id), false);
        return removed ? 1 : 0;
    }

    private static int use(CommandSourceStack source, String id) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ExtractionResult result = ExtractionApi.attempt(player.serverLevel(), player, id,
                economyWallet(player), stashSink());
        source.sendSuccess(() -> Component.literal("Extraction " + id + ": " + result.name()), false);
        return result.isSuccess() ? 1 : 0;
    }

    private static ExtractionWallet economyWallet(ServerPlayer player) {
        return amount -> amount <= 0L || EconomyApi.spend(player, amount);
    }

    private static ExtractionLootSink stashSink() {
        return (player, loot) -> {
            for (ItemStack stack : loot) {
                ItemStack leftover = StashApi.addItem(player, stack);
                if (!leftover.isEmpty()) {
                    player.drop(leftover, false);
                }
            }
        };
    }
}
