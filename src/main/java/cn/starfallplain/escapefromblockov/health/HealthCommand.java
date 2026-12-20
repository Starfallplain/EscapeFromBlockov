package cn.starfallplain.escapefromblockov.health;

import cn.starfallplain.escapefromblockov.Config;
import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import com.mojang.brigadier.arguments.FloatArgumentType;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * 调试命令：/efbhealth get|reset|heal|set|damage|status
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class HealthCommand {
    private static final String KEY_PREFIX = "command.escapefromblockov.efbhealth.";
    private static final List<String> PART_IDS = Arrays.stream(BodyPart.all()).map(BodyPart::getId).toList();
    private static final List<String> STATUS_IDS = Arrays.stream(StatusType.values()).map(StatusType::getId).toList();
    private static final List<String> PART_IDS_WITH_ALL = withAll(PART_IDS);
    private static final List<String> STATUS_IDS_WITH_ALL = withAll(STATUS_IDS);

    private HealthCommand() {}

    private static List<String> withAll(List<String> ids) {
        List<String> result = new ArrayList<>(ids);
        result.add("all");
        return result;
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("efbhealth")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("effect")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> suggest(builder, Arrays.stream(DrugEffect.values())
                                        .map(e -> e.name().toLowerCase(Locale.ROOT)).toList()))
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(0, 3600))
                                        .executes(ctx -> setEffect(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "id"),
                                                IntegerArgumentType.getInteger(ctx, "seconds"), 1))
                                        .then(Commands.argument("strength", IntegerArgumentType.integer(1, 100))
                                                .executes(ctx -> setEffect(ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "id"),
                                                        IntegerArgumentType.getInteger(ctx, "seconds"),
                                                        IntegerArgumentType.getInteger(ctx, "strength")))))))
                .then(Commands.literal("get")
                        .executes(ctx -> show(ctx.getSource())))
                .then(Commands.literal("reset")
                        .executes(ctx -> reset(ctx.getSource())))
                .then(Commands.literal("heal")
                        .then(Commands.literal("all")
                                .executes(ctx -> healAll(ctx.getSource())))
                        .then(Commands.argument("part", StringArgumentType.word())
                                .suggests((ctx, builder) -> suggest(builder, PART_IDS))
                                .executes(ctx -> healPart(ctx.getSource(), StringArgumentType.getString(ctx, "part")))))
                .then(Commands.literal("set")
                        .then(Commands.argument("part", StringArgumentType.word())
                                .suggests((ctx, builder) -> suggest(builder, PART_IDS))
                                .then(Commands.argument("hp", FloatArgumentType.floatArg(0.0F, 10000.0F))
                                        .executes(ctx -> setPart(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "part"),
                                                FloatArgumentType.getFloat(ctx, "hp"))))))
                .then(Commands.literal("damage")
                        .then(Commands.argument("part", StringArgumentType.word())
                                .suggests((ctx, builder) -> suggest(builder, PART_IDS))
                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0.0F, 10000.0F))
                                        .executes(ctx -> damagePart(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "part"),
                                                FloatArgumentType.getFloat(ctx, "amount"))))))
                .then(Commands.literal("status")
                        .then(Commands.literal("add")
                                .then(Commands.argument("part", StringArgumentType.word())
                                        .suggests((ctx, builder) -> suggest(builder, PART_IDS))
                                        .then(Commands.argument("status", StringArgumentType.word())
                                                .suggests((ctx, builder) -> suggest(builder, STATUS_IDS))
                                                .executes(ctx -> addStatus(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "part"),
                                                        StringArgumentType.getString(ctx, "status"))))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("part", StringArgumentType.word())
                                        .suggests((ctx, builder) -> suggest(builder, PART_IDS_WITH_ALL))
                                        .then(Commands.argument("status", StringArgumentType.word())
                                                .suggests((ctx, builder) -> suggest(builder, STATUS_IDS_WITH_ALL))
                                                .executes(ctx -> clearStatus(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "part"),
                                                        StringArgumentType.getString(ctx, "status"))))))));
    }

    private static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder, List<String> options) {
        for (String option : options) {
            builder.suggest(option);
        }
        return builder.buildFuture();
    }

    // ---------------------------------------------------------------- 子命令实现

    private static int setEffect(CommandSourceStack source, String id, int seconds, int strength)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        for (DrugEffect effect : DrugEffect.values()) {
            if (!effect.name().equalsIgnoreCase(id)) continue;
            if (seconds == 0) HealthApi.removeEffect(player, effect);
            else HealthApi.applyEffect(player, new DrugEffect.Dose(effect, strength, 20 * seconds, 0), "command");
            return show(source);
        }
        return 0;
    }

    private static int show(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PlayerHealth health = HealthManager.getHealth(player);
        StringBuilder builder = new StringBuilder();
        for (BodyPart part : BodyPart.all()) {
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(part.getId()).append('=')
                    .append(String.format(Locale.ROOT, "%.1f/%.0f", health.getHp(part), health.getMaxHp(part)));
            List<String> statuses = new ArrayList<>();
            for (StatusType type : StatusType.values()) {
                if (health.hasStatus(part, type)) {
                    statuses.add(type.getId());
                }
            }
            if (!statuses.isEmpty()) {
                builder.append(statuses);
            }
        }
        builder.append(" effects=").append(health.medication().entries());
        builder.append(" pain=").append(health.isInPain());
        builder.append(" painTicks=").append(health.getPainTicks());
        String data = builder.toString();
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "get", data), false);
        return 1;
    }

    private static int reset(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PlayerHealth health = HealthManager.getHealth(player);
        health.reset();
        applyAndSync(player, health);
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "reset"), false);
        return 1;
    }

    private static int healAll(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PlayerHealth health = HealthManager.getHealth(player);
        for (BodyPart part : BodyPart.all()) {
            health.healPart(part, health.getMaxHp(part));
        }
        applyAndSync(player, health);
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "heal_all"), false);
        return 1;
    }

    private static int healPart(CommandSourceStack source, String partId) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BodyPart part = BodyPart.byId(partId);
        if (part == null) {
            return unknownPart(source, partId);
        }
        PlayerHealth health = HealthManager.getHealth(player);
        health.healPart(part, health.getMaxHp(part));
        applyAndSync(player, health);
        Component label = Component.translatable(part.getShortTranslationKey());
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "heal_part", label), false);
        return 1;
    }

    private static int setPart(CommandSourceStack source, String partId, float hp) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BodyPart part = BodyPart.byId(partId);
        if (part == null) {
            return unknownPart(source, partId);
        }
        PlayerHealth health = HealthManager.getHealth(player);
        health.setHp(part, hp);
        if (health.isBlackedOut(part)) {
            for (StatusType type : StatusType.values()) {
                if (type.isWoundOrBleeding()) {
                    health.removeStatus(part, type);
                }
            }
        }
        applyAndSync(player, health);
        String hpText = String.format(Locale.ROOT, "%.1f", health.getHp(part));
        Component label = Component.translatable(part.getShortTranslationKey());
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "set_part", hpText, label), false);
        return 1;
    }

    private static int damagePart(CommandSourceStack source, String partId, float amount) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BodyPart part = BodyPart.byId(partId);
        if (part == null) {
            return unknownPart(source, partId);
        }
        boolean lethal = HealthManager.debugDamage(player, part, amount);
        String amountText = String.format(Locale.ROOT, "%.1f", amount);
        Component label = Component.translatable(part.getShortTranslationKey());
        source.sendSuccess(
                () -> Component.translatable(KEY_PREFIX + (lethal ? "damage_part_lethal" : "damage_part"), amountText, label),
                false);
        return 1;
    }

    private static int addStatus(CommandSourceStack source, String partId, String statusId) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BodyPart part = BodyPart.byId(partId);
        if (part == null) {
            return unknownPart(source, partId);
        }
        StatusType status = StatusType.byId(statusId);
        if (status == null) {
            return unknownStatus(source, statusId);
        }
        PlayerHealth health = HealthManager.getHealth(player);
        health.addStatus(part, status);
        if (status == StatusType.FRACTURE) {
            health.addPainTicks(Config.PAIN_TICKS_ON_FRACTURE.get());
        }
        applyAndSync(player, health);
        Component statusLabel = Component.translatable(status.getTranslationKey());
        Component partLabel = Component.translatable(part.getShortTranslationKey());
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "status_added", statusLabel, partLabel), false);
        return 1;
    }

    private static int clearStatus(CommandSourceStack source, String partId, String statusId) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        StatusType status = "all".equalsIgnoreCase(statusId) ? null : StatusType.byId(statusId);
        if (status == null && !"all".equalsIgnoreCase(statusId)) {
            return unknownStatus(source, statusId);
        }
        boolean allParts = "all".equalsIgnoreCase(partId);
        BodyPart part = allParts ? null : BodyPart.byId(partId);
        if (part == null && !allParts) {
            return unknownPart(source, partId);
        }
        PlayerHealth health = HealthManager.getHealth(player);
        if (allParts && status == null) {
            health.clearAllStatuses();
            health.setPainTicks(0);
        } else if (status == null) {
            health.clearStatusOnPart(part);
        } else if (allParts) {
            health.clearStatus(status);
        } else {
            health.removeStatus(part, status);
        }
        applyAndSync(player, health);
        Component partLabel = partIdLabel(partId);
        Component statusLabel = statusIdLabel(statusId);
        source.sendSuccess(() -> Component.translatable(KEY_PREFIX + "status_cleared", partLabel, statusLabel), false);
        return 1;
    }

    private static int unknownPart(CommandSourceStack source, String partId) {
        source.sendFailure(Component.translatable(KEY_PREFIX + "unknown_part", partId, PART_IDS.toString()));
        return 0;
    }

    private static int unknownStatus(CommandSourceStack source, String statusId) {
        source.sendFailure(Component.translatable(KEY_PREFIX + "unknown_status", statusId, STATUS_IDS.toString()));
        return 0;
    }

    private static Component partIdLabel(String partId) {
        if ("all".equalsIgnoreCase(partId)) {
            return Component.translatable(KEY_PREFIX + "all");
        }
        BodyPart part = BodyPart.byId(partId);
        return part != null ? Component.translatable(part.getShortTranslationKey()) : Component.literal(partId);
    }

    private static Component statusIdLabel(String statusId) {
        if ("all".equalsIgnoreCase(statusId)) {
            return Component.translatable(KEY_PREFIX + "all");
        }
        StatusType status = StatusType.byId(statusId);
        return status != null ? Component.translatable(status.getTranslationKey()) : Component.literal(statusId);
    }

    private static void applyAndSync(ServerPlayer player, PlayerHealth health) {
        HealthManager.applyVanillaHealth(player, health);
        HealthManager.applyPenalties(player, health);
        HealthManager.sync(player);
    }
}
