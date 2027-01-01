package cn.starfallplain.escapefromblockov.economy.trader;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** 调试命令：/efbtrader list|buy|sell|restock */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class TraderCommand {
    private TraderCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("efbtrader")
                .requires(cn.starfallplain.escapefromblockov.raid.RaidManager::canPrepare)
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("restock")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("trader", StringArgumentType.word())
                                .executes(ctx -> restock(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "trader")))))
                .then(Commands.literal("buy")
                        .then(Commands.argument("trader", StringArgumentType.word())
                                .then(Commands.argument("item", StringArgumentType.word())
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1))
                                                .executes(ctx -> buy(ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "trader"),
                                                        StringArgumentType.getString(ctx, "item"),
                                                        IntegerArgumentType.getInteger(ctx, "count")))))))
                .then(Commands.literal("sell")
                        .then(Commands.argument("trader", StringArgumentType.word())
                                .then(Commands.argument("item", StringArgumentType.word())
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1))
                                                .executes(ctx -> sell(ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "trader"),
                                                        StringArgumentType.getString(ctx, "item"),
                                                        IntegerArgumentType.getInteger(ctx, "count"))))))));
    }

    private static int list(CommandSourceStack source) {
        int count = 0;
        for (Trader trader : TraderRegistry.all()) {
            source.sendSuccess(() -> Component.literal(trader.id()
                    + " unlock=" + trader.unlockLevel()), false);
            for (TradeOffer offer : trader.offers()) {
                source.sendSuccess(() -> Component.literal("  " + offer.getItem()
                        + " buy=" + offer.getBuyPrice() + " sell=" + offer.getSellPrice()
                        + " stock=" + TraderStock.get(source.getServer()).available(trader, offer)), false);
            }
            count++;
        }
        return count;
    }

    private static int restock(CommandSourceStack source, String traderId) {
        TraderApi.restock(traderId);
        source.sendSuccess(() -> Component.literal("restocked " + traderId), false);
        return 1;
    }

    private static int buy(CommandSourceStack source, String traderId, String itemId, int count)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Item item = resolveItem(itemId);
        if (item == null) {
            source.sendFailure(Component.literal("unknown item: " + itemId));
            return 0;
        }
        TraderApi.TradeResult result = TraderApi.buy(player, traderId, item, count);
        if (result == TraderApi.TradeResult.SUCCESS) {
            source.sendSuccess(() -> Component.literal("bought " + count + "x " + itemId
                    + " from " + traderId), false);
            return 1;
        }
        source.sendFailure(Component.literal(result.name()));
        return 0;
    }

    private static int sell(CommandSourceStack source, String traderId, String itemId, int count)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Item item = resolveItem(itemId);
        if (item == null) {
            source.sendFailure(Component.literal("unknown item: " + itemId));
            return 0;
        }
        TraderApi.TradeResult result = TraderApi.sell(player, traderId, item, count);
        if (result == TraderApi.TradeResult.SUCCESS) {
            source.sendSuccess(() -> Component.literal("sold " + count + "x " + itemId
                    + " to " + traderId), false);
            return 1;
        }
        source.sendFailure(Component.literal(result.name()));
        return 0;
    }

    private static Item resolveItem(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) {
            return null;
        }
        Item item = BuiltInRegistries.ITEM.get(key);
        return item == Items.AIR ? null : item;
    }
}
