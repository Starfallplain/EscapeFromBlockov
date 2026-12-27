package cn.starfallplain.escapefromblockov.mixin;

import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the private {@code levels} map and the protected {@code storageSource} of
 * {@link MinecraftServer} so the dimension API can register and unregister dynamic
 * {@link ServerLevel} instances without touching the main mod class.
 */
@Mixin(MinecraftServer.class)
public interface MinecraftServerAccessor {
    @Accessor("levels")
    Map<ResourceKey<Level>, ServerLevel> escapefromblockov$levels();

    @Accessor("storageSource")
    LevelStorageSource.LevelStorageAccess escapefromblockov$storageSource();
}
