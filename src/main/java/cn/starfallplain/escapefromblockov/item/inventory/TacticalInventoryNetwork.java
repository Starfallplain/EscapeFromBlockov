package cn.starfallplain.escapefromblockov.item.inventory;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Common network registration. The client sends only an intent to open; the server chooses the menu. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class TacticalInventoryNetwork {
    private TacticalInventoryNetwork() {}

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(
                OpenTacticalInventoryPayload.TYPE,
                OpenTacticalInventoryPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        TacticalInventoryMenu.open(player);
                    }
                });
    }
}
