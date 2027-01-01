package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.Collection;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class RaidCommand {
    private RaidCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("efbraid")
                .then(Commands.literal("start").requires(RaidCommand::admin)
                        .executes(ctx -> start(ctx.getSource(), List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> start(ctx.getSource(), EntityArgument.getPlayers(ctx, "players")))))
                .then(Commands.literal("startformal").requires(RaidCommand::admin)
                        .executes(ctx -> startFormal(ctx.getSource(), List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> startFormal(ctx.getSource(), EntityArgument.getPlayers(ctx, "players")))))
                .then(Commands.literal("list").requires(RaidCommand::admin)
                        .executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("stop").requires(RaidCommand::admin)
                        .then(Commands.argument("id", IntegerArgumentType.integer(1))
                                .executes(ctx -> stop(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id")))))
                .then(Commands.literal("leave")
                        .executes(ctx -> leave(ctx.getSource().getPlayerOrException()))));
    }

    private static boolean admin(CommandSourceStack source) {
        return source.hasPermission(2) || source.getEntity() instanceof ServerPlayer player && RaidManager.isAdmin(player);
    }

    private static int start(CommandSourceStack source, Collection<ServerPlayer> players) {
        var result = RaidManager.get(source.getServer()).start(players);
        if (result.id() == 0) source.sendFailure(Component.literal(result.message()));
        else if (!(source.getEntity() instanceof ServerPlayer player) || !players.contains(player)) {
            source.sendSuccess(() -> Component.literal(result.message()), false);
        }
        return result.id();
    }

    private static int startFormal(CommandSourceStack source, Collection<ServerPlayer> players) {
        var result = RaidManager.get(source.getServer()).startFormal(players);
        if (result.id() == 0) source.sendFailure(Component.literal(result.message()));
        else if (!(source.getEntity() instanceof ServerPlayer player) || !players.contains(player)) {
            source.sendSuccess(() -> Component.literal(result.message()), false);
        }
        return result.id();
    }

    private static int list(CommandSourceStack source) {
        var raids = RaidManager.get(source.getServer()).list();
        source.sendSuccess(() -> Component.literal("进行中对局 " + raids.size()), false);
        for (var raid : raids) {
            source.sendSuccess(() -> Component.literal("#" + raid.id() + " 货场 · " + raid.players()
                    + " 人 · 撤离中 " + raid.extracting() + " · 剩余 " + raid.secondsLeft()
                    + " 秒 · " + raid.dimension()), false);
        }
        return raids.size();
    }

    private static int stop(CommandSourceStack source, int id) {
        if (!RaidManager.get(source.getServer()).stop(id)) {
            source.sendFailure(Component.literal("找不到对局 #" + id));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("正在结束对局 #" + id), false);
        return 1;
    }

    private static int leave(ServerPlayer player) {
        if (RaidManager.get(player.server).leave(player)) return 1;
        player.sendSystemMessage(Component.literal("当前无法退出演示"));
        return 0;
    }
}
