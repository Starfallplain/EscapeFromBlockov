package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.dimension.DimensionApi;
import cn.starfallplain.escapefromblockov.dimension.RemoveResult;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class DimensionApiTests {
    @GameTest(template = "empty")
    public static void transientLevelsTickWithoutRegistryEntries(GameTestHelper test) {
        MinecraftServer server = test.getLevel().getServer();
        ResourceKey<Level> key = key("dimension_api_void_test");
        var registry = server.registryAccess().registryOrThrow(Registries.LEVEL_STEM);
        ServerLevel level = DimensionApi.createVoid(server, key);
        test.runAfterDelay(3, () -> {
            try {
                test.assertTrue(server.getTickTime(key) != null, "new levels enter the world tick loop");
                test.assertTrue(!registry.containsKey(key.location()), "no persistent worldgen registration");
                test.assertTrue(level.isEmptyBlock(new net.minecraft.core.BlockPos(0, 1, 0)), "empty terrain");
            } finally {
                test.assertTrue(DimensionApi.remove(server, key).dataDeleted(), "temporary level removed");
            }
            test.runAfterDelay(2, () -> {
                test.assertTrue(server.getTickTime(key) == null, "removed levels stop ticking");
                test.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void createQueryUnload(GameTestHelper test) {
        MinecraftServer server = test.getLevel().getServer();
        ResourceKey<Level> key = key("dimension_api_create_test");
        try {
            ServerLevel created = DimensionApi.create(server, key);
            test.assertTrue(created != null, "create returns a level");
            test.assertTrue(created.dimension() == key, "level uses the requested key");
            test.assertTrue(DimensionApi.get(server, key) == created, "get returns the same instance");
            test.assertTrue(DimensionApi.isLoaded(server, key), "isLoaded reports true");
            test.assertTrue(server.getLevel(key) == created, "server map contains the dimension");
            test.assertTrue(DimensionApi.managedKeys().contains(key), "key is tracked as managed");
        } finally {
            DimensionApi.unload(server, key);
        }
        test.assertTrue(DimensionApi.get(server, key) == null, "get returns null after unload");
        test.assertTrue(!DimensionApi.isLoaded(server, key), "isLoaded reports false after unload");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void removeUnloadsAndDeletesData(GameTestHelper test) {
        MinecraftServer server = test.getLevel().getServer();
        ResourceKey<Level> key = key("dimension_api_remove_test");
        DimensionApi.create(server, key);
        RemoveResult result = DimensionApi.remove(server, key);
        test.assertTrue(result.success(), "remove succeeds");
        test.assertTrue(result.dataDeleted(), "remove clears on-disk data");
        test.assertTrue(DimensionApi.get(server, key) == null, "level is gone after remove");
        test.assertTrue(!DimensionApi.managedKeys().contains(key), "key is no longer tracked after remove");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void rejectReservedAndUnsafeKeys(GameTestHelper test) {
        MinecraftServer server = test.getLevel().getServer();

        expectRejected(test, server, ResourceLocation.parse("minecraft:overworld"));
        expectRejected(test, server, ResourceLocation.parse("minecraft:custom_room"));
        expectRejected(test, server, ResourceLocation.fromNamespaceAndPath("escapefromblockov", "a/../escape"));
        expectRejected(test, server, ResourceLocation.fromNamespaceAndPath("escapefromblockov", "a//b"));

        ResourceKey<Level> unsafe = ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath("escapefromblockov", "a/../escape"));
        test.assertTrue(server.getLevel(unsafe) == null, "unsafe key creates no level");
        test.assertTrue(!DimensionApi.managedKeys().contains(unsafe), "unsafe key is not tracked");
        test.succeed();
    }

    private static void expectRejected(GameTestHelper test, MinecraftServer server, ResourceLocation location) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, location);
        boolean thrown = false;
        try {
            DimensionApi.create(server, key);
        } catch (IllegalArgumentException expected) {
            thrown = true;
        }
        test.assertTrue(thrown, "create rejects " + location);
    }

    private static ResourceKey<Level> key(String path) {
        return ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, path));
    }
}
