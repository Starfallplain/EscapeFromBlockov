package cn.starfallplain.escapefromblockov.stamina;

import cn.starfallplain.escapefromblockov.Config;
import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.HealthAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 服务端体力核心：冲刺消耗、非冲刺恢复、耗尽禁跑以及与伤情禁跑共同生效。
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class StaminaManager {
    private StaminaManager() {}

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            preparePlayer(player, true);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            preparePlayer(player, true);
        }
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            StaminaApi.sync(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isDeadOrDying()) {
            return;
        }

        PlayerStamina stamina = StaminaApi.get(player);
        boolean maxChanged = adjustMaxToConfig(stamina);
        if (player.isCreative() || player.isSpectator()) {
            float before = stamina.getCurrent();
            stamina.refill();
            if (maxChanged || Float.compare(before, stamina.getCurrent()) != 0) {
                StaminaApi.sync(player);
            }
            return;
        }

        boolean changed = maxChanged;
        if (player.isSprinting()
                && player.getData(HealthAttachments.PLAYER_HEALTH.get()).blocksSprint()) {
            player.setSprinting(false);
        }

        // The client mixin blocks normal restart attempts. Keep the server authoritative
        // when a sprint packet arrives while stamina is below the restart threshold.
        if (player.isSprinting()
                && !stamina.canStartSprinting(Config.STAMINA_RESTART_THRESHOLD.get().floatValue())) {
            player.setSprinting(false);
        }

        if (player.isSprinting()) {
            float drain = Config.STAMINA_DRAIN_PER_SECOND.get().floatValue() / 20.0F;
            float before = stamina.getCurrent();
            stamina.consume(drain);
            changed |= Float.compare(before, stamina.getCurrent()) != 0;
            if (stamina.isDepleted()) {
                player.setSprinting(false);
                StaminaApi.syncIfNeeded(player, true);
                return;
            }
        } else {
            boolean standing = player.onGround()
                    && player.getDeltaMovement().horizontalDistanceSqr() < 0.0025D;
            float perSecond = standing
                    ? Config.STAMINA_STANDING_RECOVERY_PER_SECOND.get().floatValue()
                    : Config.STAMINA_RECOVERY_PER_SECOND.get().floatValue();
            float before = stamina.getCurrent();
            stamina.restore(perSecond / 20.0F);
            changed |= Float.compare(before, stamina.getCurrent()) != 0;
        }

        if (changed) {
            StaminaApi.syncIfNeeded(player, maxChanged);
        }
    }

    private static void preparePlayer(ServerPlayer player, boolean forceSync) {
        PlayerStamina stamina = StaminaApi.get(player);
        boolean maxChanged = adjustMaxToConfig(stamina);
        stamina.sanitize();
        StaminaApi.syncIfNeeded(player, forceSync || maxChanged);
    }

    private static boolean adjustMaxToConfig(PlayerStamina stamina) {
        boolean wasFull = stamina.getCurrent() >= stamina.getMax();
        boolean changed = stamina.setMax(Config.STAMINA_MAX.get().floatValue());
        if (changed && wasFull) {
            stamina.refill();
        }
        return changed;
    }
}
