package cn.starfallplain.escapefromblockov.hideout;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** 调试命令：/efbhideout list|status|upgrade */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class HideoutCommand {
    private HideoutCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("efbhideout")
                .requires(cn.starfallplain.escapefromblockov.raid.RaidManager::canPrepare)
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("status").executes(ctx -> status(ctx.getSource())))
                .then(Commands.literal("upgrade")
                        .then(Commands.argument("facility", StringArgumentType.word())
                                .executes(ctx -> upgrade(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "facility"))))));
    }

    private static int list(CommandSourceStack source) {
        int count = 0;
        for (HideoutFacility facility : HideoutFacilityRegistry.all()) {
            source.sendSuccess(() -> Component.literal(facility.id() + " max=" + facility.maxLevel()), false);
            count++;
        }
        return count;
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        for (HideoutFacility facility : HideoutFacilityRegistry.all()) {
            int level = HideoutApi.getLevel(player, facility.id());
            source.sendSuccess(() -> Component.literal(facility.id() + " level=" + level
                    + " max=" + facility.maxLevel()), false);
        }
        return 1;
    }

    private static int upgrade(CommandSourceStack source, String facilityId) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        HideoutApi.UpgradeResult result = HideoutApi.upgrade(player, facilityId);
        if (result == HideoutApi.UpgradeResult.SUCCESS) {
            source.sendSuccess(() -> Component.literal("upgraded " + facilityId
                    + " to " + HideoutApi.getLevel(player, facilityId)), false);
            return 1;
        }
        source.sendFailure(Component.literal(result.name()));
        return 0;
    }
}
