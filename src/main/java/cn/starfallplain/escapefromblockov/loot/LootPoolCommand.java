package cn.starfallplain.escapefromblockov.loot;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.LootCrateBlockEntity;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Server entry for assigning container/location tags to a loot crate.
 *
 * <p>{@code /efbloot set <container> [location]} applies the tags to the crate the player is
 * looking at. The crate then resolves its pool from {@link LootPoolCatalog} on the next search.</p>
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class LootPoolCommand {
    private LootPoolCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("efbloot")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("set")
                        .then(Commands.argument("container", StringArgumentType.word())
                                .executes(ctx -> set(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "container"), ""))
                                .then(Commands.argument("location", StringArgumentType.greedyString())
                                        .executes(ctx -> set(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "container"),
                                                StringArgumentType.getString(ctx, "location")))))));
    }

    private static int set(CommandSourceStack source, String container, String location)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        HitResult hit = player.pick(5.0, 1.0F, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            source.sendFailure(Component.literal("Look at a loot crate first."));
            return 0;
        }
        BlockPos pos = ((BlockHitResult) hit).getBlockPos();
        BlockEntity blockEntity = player.level().getBlockEntity(pos);
        if (!(blockEntity instanceof LootCrateBlockEntity crate)) {
            source.sendFailure(Component.literal("That block is not a loot crate."));
            return 0;
        }
        crate.setPoolTags(container, location);
        source.sendSuccess(() -> Component.literal(
                "Loot pool tags set: container=" + crate.containerTag() + ", location=" + crate.locationTag()), false);
        return 1;
    }
}
