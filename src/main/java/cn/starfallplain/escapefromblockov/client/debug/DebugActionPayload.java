package cn.starfallplain.escapefromblockov.client.debug;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.StatusType;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import cn.starfallplain.escapefromblockov.stamina.StaminaApi;
import cn.starfallplain.escapefromblockov.survival.SurvivalApi;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server actions used by the local Alt+V debug menu.
 *
 * <p>The server re-validates permission and body-part names. The action set is intentionally
 * limited to repeatable diagnostics so the menu stays useful without exposing arbitrary player
 * mutation to normal multiplayer clients.</p>
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public record DebugActionPayload(String action, String part) implements CustomPacketPayload {
    public static final Type<DebugActionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "debug_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DebugActionPayload> STREAM_CODEC =
            StreamCodec.of((buf, payload) -> {
                buf.writeUtf(payload.action, 32);
                buf.writeUtf(payload.part, 16);
            }, buf -> new DebugActionPayload(buf.readUtf(32), buf.readUtf(16)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum Action {
        RESET_HEALTH("reset_health"),
        HEAL_ALL("heal_all"),
        DAMAGE_PART("damage_part"),
        FRACTURE_PART("fracture_part"),
        MAJOR_BLEED_PART("major_bleed_part"),
        MINOR_BLEED_PART("minor_bleed_part"),
        CLEAR_STATUSES("clear_statuses"),
        REDUCE_MAX_HP("reduce_max_hp"),
        RESTORE_MAX_HP("restore_max_hp"),
        REFILL_STAMINA("refill_stamina"),
        DEPLETE_STAMINA("deplete_stamina"),
        REFILL_SURVIVAL("refill_survival"),
        DEPLETE_SURVIVAL("deplete_survival");

        private final String id;

        Action(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        public static Action byId(String id) {
            for (Action action : values()) {
                if (action.id.equals(id)) return action;
            }
            return null;
        }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, STREAM_CODEC, DebugActionPayload::handle);
    }

    private static void handle(DebugActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;

        boolean allowed = player.server.isSingleplayerOwner(player.getGameProfile())
                || player.hasPermissions(2);
        if (!allowed) {
            player.displayClientMessage(Component.literal("EFB 调试动作需要 OP 权限"), true);
            return;
        }

        Action action = Action.byId(payload.action());
        if (action == null) return;

        BodyPart part = payload.part().isBlank() ? null : BodyPart.byId(payload.part());
        boolean needsPart = action == Action.DAMAGE_PART
                || action == Action.FRACTURE_PART
                || action == Action.MAJOR_BLEED_PART
                || action == Action.MINOR_BLEED_PART
                || action == Action.REDUCE_MAX_HP
                || action == Action.RESTORE_MAX_HP;
        if (needsPart && part == null) return;

        switch (action) {
            case RESET_HEALTH -> HealthApi.reset(player);
            case HEAL_ALL -> HealthApi.healAll(player);
            case DAMAGE_PART -> HealthApi.damagePart(player, part, 30.0F, null);
            case FRACTURE_PART -> HealthApi.addStatus(player, part, StatusType.FRACTURE);
            case MAJOR_BLEED_PART -> HealthApi.addStatus(player, part, StatusType.MAJOR_BLEEDING);
            case MINOR_BLEED_PART -> HealthApi.addStatus(player, part, StatusType.MINOR_BLEEDING);
            case CLEAR_STATUSES -> {
                HealthApi.clearAllStatuses(player);
                HealthApi.clearPain(player);
            }
            case REDUCE_MAX_HP -> HealthApi.reduceMaxHp(player, part, 20.0F);
            case RESTORE_MAX_HP -> HealthApi.restoreMaxHp(player, part, 20.0F);
            case REFILL_STAMINA -> StaminaApi.refill(player);
            case DEPLETE_STAMINA -> StaminaApi.setCurrent(player, 0.0F);
            case REFILL_SURVIVAL -> {
                SurvivalApi.refillThirst(player);
                SurvivalApi.restoreHunger(player, SurvivalApi.VANILLA_MAX_FOOD);
                player.getFoodData().setSaturation(5.0F);
            }
            case DEPLETE_SURVIVAL -> {
                SurvivalApi.setThirst(player, 0.0F);
                player.getFoodData().setFoodLevel(0);
                player.getFoodData().setSaturation(0.0F);
            }
        }
    }
}
