package cn.starfallplain.escapefromblockov.client.shortcut;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/** Client mod-bus registration for the quick-action key mappings. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class QuickActionClientModEvents {
    private QuickActionClientModEvents() {}

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(QuickActionKeybinds.OPEN_TACTICAL);
        event.register(QuickActionKeybinds.USE_MEDICAL);
        event.register(QuickActionKeybinds.OPEN_STASH);
    }
}
