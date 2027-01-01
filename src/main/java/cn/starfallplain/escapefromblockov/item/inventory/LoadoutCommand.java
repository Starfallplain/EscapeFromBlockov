package cn.starfallplain.escapefromblockov.item.inventory;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.minecraft.commands.SharedSuggestionProvider;
import java.util.List;

/** Commands for named armor/gear presets: /efbloadout list|save|apply|delete <name>. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class LoadoutCommand {
    private LoadoutCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("efbloadout")
                .requires(cn.starfallplain.escapefromblockov.raid.RaidManager::canPrepare)
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("save")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(ctx -> save(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                .then(Commands.literal("apply")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        ctx.getSource().getPlayer() == null ? List.of()
                                                : LoadoutPresets.names(ctx.getSource().getPlayer()), builder))
                                .executes(ctx -> apply(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                .then(Commands.literal("delete")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        ctx.getSource().getPlayer() == null ? List.of()
                                                : LoadoutPresets.names(ctx.getSource().getPlayer()), builder))
                                .executes(ctx -> delete(ctx.getSource(), StringArgumentType.getString(ctx, "name"))))));
    }

    private static int list(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<String> names = LoadoutPresets.names(player);
        if (names.isEmpty()) {
            source.sendSuccess(() -> Component.literal("尚无配装预设"), false);
        } else {
            source.sendSuccess(() -> Component.literal("配装预设：" + String.join("、", names)), false);
        }
        return names.isEmpty() ? 1 : names.size();
    }

    private static int save(CommandSourceStack source, String name)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        LoadoutPresets.Status status = LoadoutPresets.save(player, name);
        if (status != LoadoutPresets.Status.SUCCESS) {
            source.sendFailure(Component.literal(new LoadoutPresets.ApplyResult(status, name, List.of()).message()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("已保存配装「" + name.trim() + "」"), false);
        return 1;
    }

    private static int apply(CommandSourceStack source, String name)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        LoadoutPresets.ApplyResult result = LoadoutPresets.apply(player, name);
        if (!result.success()) {
            source.sendFailure(Component.literal(result.message()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(result.message()), false);
        return 1;
    }

    private static int delete(CommandSourceStack source, String name)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!LoadoutPresets.delete(player, name)) {
            source.sendFailure(Component.literal("找不到配装「" + name.trim() + "」"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("已删除配装「" + name.trim() + "」"), false);
        return 1;
    }
}
