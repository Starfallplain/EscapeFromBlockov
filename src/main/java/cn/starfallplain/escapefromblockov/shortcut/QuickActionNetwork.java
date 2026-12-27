package cn.starfallplain.escapefromblockov.shortcut;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Common network registration for the quick-action payload. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class QuickActionNetwork {
    private QuickActionNetwork() {}

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(
                QuickActionRequest.TYPE,
                QuickActionRequest.STREAM_CODEC,
                (request, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        QuickActionType action = QuickActionType.byId(request.action());
                        if (action != null) QuickActionExecutor.execute(player, action);
                    }
                });
    }
}
