package cn.starfallplain.escapefromblockov.survival;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-authoritative hydration drain on time, movement and sprinting. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class SurvivalManager {
    private static final double MOVING_SPEED_SQR = 2.5E-4D;

    private SurvivalManager() {}

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            preparePlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            preparePlayer(player);
        }
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SurvivalApi.sync(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isDeadOrDying()) {
            return;
        }
        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        boolean moving = player.getVehicle() != null
                || player.getDeltaMovement().horizontalDistanceSqr() > MOVING_SPEED_SQR;
        float drain = PlayerSurvival.drainPerTick(moving, player.isSprinting());
        PlayerSurvival survival = SurvivalApi.get(player);
        float before = survival.getCurrent();
        survival.consume(drain);
        if (Float.compare(before, survival.getCurrent()) != 0) {
            SurvivalApi.syncIfNeeded(player, survival.isDepleted());
        }
    }

    private static void preparePlayer(ServerPlayer player) {
        PlayerSurvival survival = SurvivalApi.get(player);
        survival.sanitize();
        SurvivalApi.sync(player);
    }
}
