package cn.starfallplain.escapefromblockov.economy;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * 调试命令：/efbmoney get|set|add|take|pay
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class EconomyCommand {
    private static final String KEY_PREFIX = "command.escapefromblockov.efbmoney.";

    private EconomyCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("efbmoney")
                .requires(cn.starfallplain.escapefromblockov.raid.RaidManager::canPrepare)
                .then(Commands.literal("get")
                        .executes(ctx -> show(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> show(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))))
                .then(Commands.literal("set")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("amount", LongArgumentType.longArg(0L))
                                .executes(ctx -> set(ctx.getSource(), LongArgumentType.getLong(ctx, "amount")))))
                .then(Commands.literal("add")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("amount", LongArgumentType.longArg(0L))
                                .executes(ctx -> add(ctx.getSource(), LongArgumentType.getLong(ctx, "amount")))))
                .then(Commands.literal("take")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("amount", LongArgumentType.longArg(0L))
                                .executes(ctx -> take(ctx.getSource(), LongArgumentType.getLong(ctx, "amount")))))
                .then(Commands.literal("pay")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("amount", LongArgumentType.longArg(1L))
                                        .executes(ctx -> pay(ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "target"),
                                                LongArgumentType.getLong(ctx, "amount")))))));
    }

    private static int show(CommandSourceStack source, ServerPlayer target) {
        long balance = EconomyApi.getBalance(target);
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "get", target.getDisplayName(), balance), false);
        return 1;
    }

    private static int set(CommandSourceStack source, long amount) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        long balance = EconomyApi.setBalance(player, amount);
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "set", balance), false);
        return 1;
    }

    private static int add(CommandSourceStack source, long amount) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        long balance = EconomyApi.add(player, amount);
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "add", balance), false);
        return 1;
    }

    private static int take(CommandSourceStack source, long amount) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        boolean ok = EconomyApi.spend(player, amount);
        long balance = EconomyApi.getBalance(player);
        source.sendSuccess(() -> Component.translatable(ok ? KEY_PREFIX + "take" : KEY_PREFIX + "take_failed", balance),
                false);
        return 1;
    }

    private static int pay(CommandSourceStack source, ServerPlayer target, long amount) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (EconomyApi.transfer(player, target, amount)) {
            source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "pay", target.getDisplayName(), amount), false);
            return 1;
        }
        source.sendFailure(Component.translatable(KEY_PREFIX + "pay_failed"));
        return 0;
    }
}
