package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.ModEntities;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class RaidGuardAttributes {
    private RaidGuardAttributes() {}

    @SubscribeEvent
    public static void create(EntityAttributeCreationEvent event) {
        event.put(ModEntities.RAID_GUARD.get(), Zombie.createAttributes().build());
    }
}
