package cn.starfallplain.escapefromblockov.dimension;

import cn.starfallplain.escapefromblockov.mixin.MinecraftServerAccessor;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WorldData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.slf4j.Logger;

/**
 * Server-side API for creating, querying and unloading custom {@link ServerLevel}s by
 * {@link ResourceKey}. All mutating methods must be called on the server thread.
 *
 * <p>The API intentionally keeps dynamic dimensions "derived" from the overworld: they reuse
 * the overworld's {@code DimensionType} and {@code ChunkGenerator} and wrap the primary world
 * data in {@link DerivedLevelData}, so they share game time, game rules and difficulty and do
 * not persist their own {@code level.dat}.
 */
public final class DimensionApi {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Keys created through this API. Value is {@code true} while the level is loaded. */
    private static final Map<ResourceKey<Level>, Boolean> MANAGED = new ConcurrentHashMap<>();

    private static final ChunkProgressListener NOOP_PROGRESS_LISTENER = new ChunkProgressListener() {
        @Override
        public void updateSpawnPos(ChunkPos pos) {
        }

        @Override
        public void onStatusChange(ChunkPos pos, ChunkStatus status) {
        }

        @Override
        public void start() {
        }

        @Override
        public void stop() {
        }
    };

    private DimensionApi() {
    }

    /**
     * Creates and loads a dynamic dimension, returning the new level. Throws
     * {@link IllegalArgumentException} for reserved or unsafe keys and
     * {@link IllegalStateException} when the dimension already exists or the call is off-thread.
     */
    public static ServerLevel create(MinecraftServer server, ResourceKey<Level> key) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(key, "key");
        requireServerThread(server);
        validateKey(key);

        ServerLevel existing = server.getLevel(key);
        if (existing != null) {
            if (MANAGED.containsKey(key)) {
                return existing;
            }
            throw new IllegalStateException(
                    "Dimension already exists and is not managed by DimensionApi: " + key.location());
        }

        MappedRegistry<LevelStem> registry = levelStemRegistry(server);
        registry.unfreeze();

        ResourceKey<LevelStem> stemKey = Registries.levelToLevelStem(key);
        LevelStem stem = registry.get(stemKey);
        if (stem == null) {
            LevelStem overworld = registry.get(LevelStem.OVERWORLD);
            if (overworld == null) {
                throw new IllegalStateException("Overworld LevelStem is missing; cannot derive a dimension");
            }
            stem = new LevelStem(overworld.type(), overworld.generator());
            Registry.register(registry, stemKey, stem);
            LOGGER.info("Registered dynamic LevelStem {}", stemKey.location());
        }

        ServerLevel level = constructLevel(server, key, stem);
        ((MinecraftServerAccessor) server).escapefromblockov$levels().put(key, level);
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        MANAGED.put(key, true);
        LOGGER.info("Created dynamic dimension {}", key.location());
        return level;
    }

    /** Returns the loaded level for {@code key}, or {@code null} if it is not loaded. */
    @Nullable
    public static ServerLevel get(MinecraftServer server, ResourceKey<Level> key) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(key, "key");
        return server.getLevel(key);
    }

    /** Returns whether a level for {@code key} is currently loaded. */
    public static boolean isLoaded(MinecraftServer server, ResourceKey<Level> key) {
        return get(server, key) != null;
    }

    /** Returns a snapshot of every key ever created through this API. */
    public static Set<ResourceKey<Level>> managedKeys() {
        return Set.copyOf(MANAGED.keySet());
    }

    /**
     * Safely unloads a dynamic dimension. Players inside are moved to the overworld before the
     * level is closed and removed from the server. Returns {@code false} when the key is not one
     * created by this API, when it is already unloaded, or when closing the level fails.
     */
    public static boolean unload(MinecraftServer server, ResourceKey<Level> key) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(key, "key");
        requireServerThread(server);

        ServerLevel level = server.getLevel(key);
        if (level == null) {
            return MANAGED.containsKey(key);
        }
        if (!MANAGED.containsKey(key)) {
            LOGGER.warn("Refusing to unload a dimension not managed by DimensionApi: {}", key.location());
            return false;
        }

        migratePlayersToOverworld(server, level);
        try {
            level.close();
        } catch (IOException e) {
            LOGGER.error("Failed to close dynamic dimension {}", key.location(), e);
            return false;
        }

        ((MinecraftServerAccessor) server).escapefromblockov$levels().remove(key);
        NeoForge.EVENT_BUS.post(new LevelEvent.Unload(level));
        MANAGED.put(key, false);
        LOGGER.info("Unloaded dynamic dimension {}", key.location());
        return true;
    }

    /**
     * Unloads a dynamic dimension and best-effort deletes its on-disk data. The in-memory
     * {@code LevelStem} entry is left in place (it cannot be removed from a live registry
     * safely), which is reported in the returned note.
     */
    public static RemoveResult remove(MinecraftServer server, ResourceKey<Level> key) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(key, "key");
        requireServerThread(server);

        if (!unload(server, key)) {
            return RemoveResult.failed("unload failed");
        }
        boolean dataDeleted = deleteDimensionData(server, key);
        MANAGED.remove(key);
        return new RemoveResult(
                true,
                dataDeleted,
                "LevelStem entry remains in the in-memory LEVEL_STEM registry until the server restarts");
    }

    private static ServerLevel constructLevel(MinecraftServer server, ResourceKey<Level> key, LevelStem stem) {
        WorldData worldData = server.getWorldData();
        ServerLevelData overworldData = worldData.overworldData();
        DerivedLevelData levelData = new DerivedLevelData(worldData, overworldData);
        LevelStorageSource.LevelStorageAccess storage =
                ((MinecraftServerAccessor) server).escapefromblockov$storageSource();
        boolean isDebug = worldData.isDebugWorld();
        long biomeZoomSeed = BiomeManager.obfuscateSeed(worldData.worldGenOptions().seed());

        return new ServerLevel(
                server,
                java.util.concurrent.ForkJoinPool.commonPool(),
                storage,
                levelData,
                key,
                stem,
                NOOP_PROGRESS_LISTENER,
                isDebug,
                biomeZoomSeed,
                List.of(),
                false,
                null);
    }

    private static void migratePlayersToOverworld(MinecraftServer server, ServerLevel closing) {
        ServerLevel overworld = server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        double x = spawn.getX() + 0.5;
        double y = spawn.getY() + 0.5;
        double z = spawn.getZ() + 0.5;
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            if (player.level() == closing) {
                player.setRespawnPosition(Level.OVERWORLD, spawn, 0.0F, false, false);
                player.teleportTo(overworld, x, y, z, player.getYRot(), player.getXRot());
            }
        }
    }

    private static boolean deleteDimensionData(MinecraftServer server, ResourceKey<Level> key) {
        LevelStorageSource.LevelStorageAccess storage =
                ((MinecraftServerAccessor) server).escapefromblockov$storageSource();
        Path worldDir = storage.getWorldDir().toAbsolutePath().normalize();
        Path dimPath = storage.getDimensionPath(key).toAbsolutePath().normalize();
        if (!dimPath.startsWith(worldDir)) {
            LOGGER.warn("Refusing to delete dimension data outside the world directory: {}", dimPath);
            return false;
        }
        if (!Files.exists(dimPath)) {
            return true;
        }
        try {
            try (var stream = Files.walk(dimPath)) {
                List<Path> paths = stream.sorted(Comparator.reverseOrder()).toList();
                for (Path path : paths) {
                    Files.deleteIfExists(path);
                }
            }
            return true;
        } catch (IOException e) {
            LOGGER.error("Failed to delete dimension data at {}", dimPath, e);
            return false;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static MappedRegistry<LevelStem> levelStemRegistry(MinecraftServer server) {
        Registry<LevelStem> registry = server.registryAccess().registryOrThrow(Registries.LEVEL_STEM);
        if (!(registry instanceof MappedRegistry)) {
            throw new IllegalStateException(
                    "LEVEL_STEM registry is not a MappedRegistry; dynamic dimensions are unsupported here");
        }
        return (MappedRegistry<LevelStem>) registry;
    }

    private static void requireServerThread(MinecraftServer server) {
        if (!server.isSameThread()) {
            throw new IllegalStateException("DimensionApi must be called on the server thread");
        }
    }

    private static void validateKey(ResourceKey<Level> key) {
        ResourceLocation location = key.location();
        if (key == Level.OVERWORLD || key == Level.NETHER || key == Level.END) {
            throw new IllegalArgumentException("Reserved dimension key: " + location);
        }
        String namespace = location.getNamespace();
        if ("minecraft".equals(namespace)) {
            throw new IllegalArgumentException("The 'minecraft' namespace is reserved: " + location);
        }
        if (namespace.isEmpty() || namespace.equals(".") || namespace.equals("..")) {
            throw new IllegalArgumentException("Unsafe dimension namespace: " + location);
        }
        for (String segment : location.getPath().split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                throw new IllegalArgumentException("Unsafe dimension path: " + location);
            }
        }
    }
}
