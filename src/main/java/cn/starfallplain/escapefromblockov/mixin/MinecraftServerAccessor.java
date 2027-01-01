package cn.starfallplain.escapefromblockov.mixin;

import java.util.Map;
import java.util.concurrent.Executor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Server resources used to load and release dynamic levels.
 */
@Mixin(MinecraftServer.class)
public interface MinecraftServerAccessor {
    @Accessor("levels")
    Map<ResourceKey<Level>, ServerLevel> escapefromblockov$levels();

    @Accessor(value = "perWorldTickTimes", remap = false)
    Map<ResourceKey<Level>, long[]> escapefromblockov$tickTimes();

    @Accessor("executor")
    Executor escapefromblockov$executor();

    @Accessor("storageSource")
    LevelStorageSource.LevelStorageAccess escapefromblockov$storageSource();
}
