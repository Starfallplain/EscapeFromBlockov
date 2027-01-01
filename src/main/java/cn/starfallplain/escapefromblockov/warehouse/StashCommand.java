package cn.starfallplain.escapefromblockov.warehouse;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.sound.InteractionSound;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * 调试命令：/efbstash list|deposit|withdraw|clear
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class StashCommand {
    private static final String KEY_PREFIX = "command.escapefromblockov.efbstash.";

    private StashCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("efbstash")
                .requires(cn.starfallplain.escapefromblockov.raid.RaidManager::canPrepare)
                .executes(ctx -> StashMenu.open(ctx.getSource().getPlayerOrException()) ? 1 : 0)
                .then(Commands.literal("list")
                        .executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("deposit")
                        .executes(ctx -> deposit(ctx.getSource())))
                .then(Commands.literal("withdraw")
                        .then(Commands.argument("item", StringArgumentType.word())
                                .then(Commands.argument("count", IntegerArgumentType.integer(1))
                                        .executes(ctx -> withdraw(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "item"),
                                                IntegerArgumentType.getInteger(ctx, "count"))))))
                .then(Commands.literal("pending")
                        .executes(ctx -> pending(ctx.getSource())))
                .then(Commands.literal("claim")
                        .executes(ctx -> claim(ctx.getSource())))
                .then(Commands.literal("clear")
                        .requires(source -> source.hasPermission(2))
                        .executes(ctx -> clear(ctx.getSource()))));
    }

    private static int list(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PlayerStash stash = StashApi.get(player);
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (int i = 0; i < stash.getSlots(); i++) {
            ItemStack stack = stash.getSlot(i);
            if (!stack.isEmpty()) {
                counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        if (counts.isEmpty()) {
            source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "empty"), false);
            return 1;
        }
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "list_header", counts.size(), stash.getCapacity()),
                false);
        for (Map.Entry<Item, Integer> entry : counts.entrySet()) {
            source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "list_entry",
                    new ItemStack(entry.getKey()).getHoverName(), entry.getValue()), false);
        }
        return 1;
    }

    private static int deposit(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            source.sendFailure(Component.translatable(KEY_PREFIX + "deposit_empty"));
            return 0;
        }
        int before = held.getCount();
        ItemStack leftover = StashApi.addItem(player, held);
        int deposited = before - leftover.getCount();
        player.setItemInHand(InteractionHand.MAIN_HAND, leftover);
        if (deposited > 0) {
            InteractionSound.play(player, SoundEvents.ITEM_PICKUP);
        }
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "deposit_ok", held.getHoverName(), deposited),
                false);
        return 1;
    }

    private static int withdraw(CommandSourceStack source, String itemId, int count) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Item item = resolveItem(itemId);
        if (item == null) {
            source.sendFailure(Component.translatable(KEY_PREFIX + "unknown_item", itemId));
            return 0;
        }
        int taken = StashMenu.withdraw(player, item, count);
        if (taken == 0) {
            source.sendFailure(Component.translatable(KEY_PREFIX + "withdraw_failed"));
            return 0;
        }
        InteractionSound.play(player, SoundEvents.ITEM_PICKUP);
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "withdraw_ok", item.getDescription(),
                taken), false);
        return 1;
    }

    private static int clear(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        StashApi.clear(player);
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "clear"), false);
        return 1;
    }

    private static int pending(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        var items = PendingDeliveryApi.snapshot(player);
        if (items.isEmpty()) {
            source.sendSuccess(() -> Component.literal("待领取队列为空"), false);
            return 1;
        }
        source.sendSuccess(() -> Component.literal("待领取 " + PendingDeliveryApi.count(player)
                + " 件，估值 " + PendingDeliveryApi.value(player) + " 卢布"), false);
        for (ItemStack stack : items) {
            source.sendSuccess(() -> Component.literal("  " + stack.getHoverName().getString()
                    + " ×" + stack.getCount()), false);
        }
        return 1;
    }

    private static int claim(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        int moved = PendingDeliveryApi.claim(player);
        if (moved == 0) {
            source.sendFailure(Component.literal("仓库没有空间或队列为空"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("已从待领取队列入仓 " + moved + " 件"), false);
        return 1;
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
