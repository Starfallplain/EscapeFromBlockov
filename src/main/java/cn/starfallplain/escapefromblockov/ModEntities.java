package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.raid.RaidGuardEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, EscapeFromBlockov.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<RaidGuardEntity>> RAID_GUARD =
            ENTITIES.register("raid_guard", () -> EntityType.Builder
                    .of(RaidGuardEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .build(EscapeFromBlockov.MODID + ":raid_guard"));

    private ModEntities() {}

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
    }
}
