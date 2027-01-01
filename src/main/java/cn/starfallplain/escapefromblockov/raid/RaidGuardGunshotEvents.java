package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.LogicalSide;

/** Routes successful TaCZ shots into the same-dimension guard hearing system. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class RaidGuardGunshotEvents {
    private RaidGuardGunshotEvents() {}

    @SubscribeEvent
    public static void onGunFire(GunFirePostEvent event) {
        if (event.getLogicalSide() == LogicalSide.SERVER
                && event.getShooter() instanceof ServerPlayer shooter) {
            RaidGuardEntity.notifyGunshot(shooter);
        }
    }
}
