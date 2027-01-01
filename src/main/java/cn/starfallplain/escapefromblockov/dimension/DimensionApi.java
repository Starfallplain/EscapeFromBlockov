package cn.starfallplain.escapefromblockov.dimension;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.mixin.MinecraftServerAccessor;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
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
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WorldData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

/**
 * Server-side API for creating, querying and unloading custom {@link ServerLevel}s by
 * {@link ResourceKey}. All mutating methods must be called on the server thread.
 *
 * <p>The API intentionally keeps dynamic dimensions "derived" from the overworld: they reuse
 * the overworld's {@code DimensionType} and wrap the primary world
 * data in {@link DerivedLevelData}, so they share game time, game rules and difficulty and do
 * not persist their own {@code level.dat}.
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class DimensionApi {
    private static final Logger LOGGER = LogUtils.getLogger();

    // Retain ownership after unload so remove() can delete the same server's data later.
    private static final Map<MinecraftServer, Set<ResourceKey<Level>>> MANAGED = new ConcurrentHashMap<>();

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        MANAGED.remove(event.getServer());
    }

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
        return create(server, key, false);
    }

    /** A transient, structure-free level for a single match. Never add its key to level.dat. */
    public static ServerLevel createVoid(MinecraftServer server, ResourceKey<Level> key) {
        return create(server, key, true);
    }

    private static ServerLevel create(MinecraftServer server, ResourceKey<Level> key, boolean empty) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(key, "key");
        requireServerThread(server);
        validateKey(key);

        ServerLevel existing = server.getLevel(key);
        if (existing != null) {
            if (!empty && managedKeys(server).contains(key)) {
                return existing;
            }
            throw new IllegalStateException(
                    "Dimension already exists and is not managed by DimensionApi: " + key.location());
        }

        // ServerLevel only needs the stem instance. Registering each UUID would permanently
        // grow the global worldgen registry and persist finished matches across restarts.
        ServerLevel overworld = server.overworld();
        var generator = overworld.getChunkSource().getGenerator();
        if (empty) {
            var biome = server.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.THE_VOID);
            var settings = new FlatLevelGeneratorSettings(Optional.of(HolderSet.direct()), biome, List.of());
            settings.updateLayers();
            generator = new FlatLevelSource(settings);
        }
        LevelStem stem = new LevelStem(overworld.dimensionTypeRegistration(), generator);
        ServerLevel level = constructLevel(server, key, stem);
        ((MinecraftServerAccessor) server).escapefromblockov$levels().put(key, level);
        server.markWorldsDirty();
        MANAGED.computeIfAbsent(server, ignored -> ConcurrentHashMap.newKeySet()).add(key);
        try {
            NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        } catch (RuntimeException failure) {
            unload(server, key);
            throw failure;
        }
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

    private static Set<ResourceKey<Level>> managedKeys(MinecraftServer server) {
        return MANAGED.getOrDefault(server, Set.of());
    }

    /** Snapshot across running servers, including unloaded keys pending removal. */
    public static Set<ResourceKey<Level>> managedKeys() {
        return MANAGED.values().stream().flatMap(Set::stream).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    /**
     * Safely unloads a dynamic dimension. Players inside are moved to the overworld before the
     * level is closed and removed from the server. Returns {@code false} when the key is not one
     * created by this API or when closing the level fails.
     */
    public static boolean unload(MinecraftServer server, ResourceKey<Level> key) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(key, "key");
        requireServerThread(server);

        ServerLevel level = server.getLevel(key);
        if (level == null) {
            return managedKeys(server).contains(key);
        }
        if (!managedKeys(server).contains(key)) {
            LOGGER.warn("Refusing to unload a dimension not managed by DimensionApi: {}", key.location());
            return false;
        }

        migratePlayersToOverworld(server, level);
        if (!level.players().isEmpty()) {
            LOGGER.warn("Players are still in {}, deferring unload", key.location());
            return false;
        }
        NeoForge.EVENT_BUS.post(new LevelEvent.Unload(level));
        try {
            level.close();
        } catch (IOException e) {
            LOGGER.error("Failed to close dynamic dimension {}", key.location(), e);
            return false;
        }

        MinecraftServerAccessor access = (MinecraftServerAccessor) server;
        access.escapefromblockov$levels().remove(key);
        access.escapefromblockov$tickTimes().remove(key);
        server.markWorldsDirty();
        LOGGER.info("Unloaded dynamic dimension {}", key.location());
        return true;
    }

    /**
     * Unloads a dynamic dimension and best-effort deletes its on-disk data.
     */
    public static RemoveResult remove(MinecraftServer server, ResourceKey<Level> key) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(key, "key");
        requireServerThread(server);

        if (!unload(server, key)) {
            return RemoveResult.failed("unload failed");
        }
        boolean dataDeleted = deleteDimensionData(server, key);
        if (dataDeleted) managedKeys(server).remove(key);
        return new RemoveResult(true, dataDeleted, dataDeleted ? null : "dimension files still in use");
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
                ((MinecraftServerAccessor) server).escapefromblockov$executor(),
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
        for (ServerPlayer player : List.copyOf(closing.players())) {
            player.teleportTo(overworld, x, y, z, player.getYRot(), player.getXRot());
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
