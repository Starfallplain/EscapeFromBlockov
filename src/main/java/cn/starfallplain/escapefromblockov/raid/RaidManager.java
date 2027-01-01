package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.dimension.DimensionApi;
import java.util.Collection;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Server-thread ownership of match state and disposal of empty instances between world ticks. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class RaidManager {
    public record Summary(int id, ResourceLocation dimension, int players, int extracting, int secondsLeft) {}
    public record StartResult(int id, String message) {}

    private static final Map<MinecraftServer, RaidManager> INSTANCES = new IdentityHashMap<>();
    private final MinecraftServer server;
    private final Map<Integer, DemoRaid> matches = new LinkedHashMap<>();
    private final Set<ResourceKey<Level>> pendingRemoval = new HashSet<>();
    private int nextId = 1;

    private RaidManager(MinecraftServer server) {
        this.server = server;
    }

    static RaidManager get(MinecraftServer server) {
        return INSTANCES.computeIfAbsent(server, RaidManager::new);
    }

    static boolean isAdmin(ServerPlayer player) {
        return player.hasPermissions(2) || player.server.isSingleplayerOwner(player.getGameProfile());
    }

    public static boolean inRaid(ServerPlayer player) {
        RaidManager manager = INSTANCES.get(player.server);
        return RaidReturn.pending(player) || manager != null && manager.matches.values().stream()
                .anyMatch(raid -> raid.level == player.level());
    }

    public static boolean canPrepare(CommandSourceStack source) {
        return !(source.getEntity() instanceof ServerPlayer player) || !inRaid(player);
    }

    List<Summary> list() {
        return matches.values().stream().filter(raid -> !raid.empty()).map(DemoRaid::summary).toList();
    }

    StartResult start(Collection<ServerPlayer> players) {
        return start(players, false, "default");
    }

    StartResult startFormal(Collection<ServerPlayer> players) {
        return start(players, true, "default");
    }

    private StartResult start(Collection<ServerPlayer> players, boolean formal, String spawnGroup) {
        if (players.isEmpty()) return new StartResult(0, "请选择至少一名玩家");
        Set<UUID> unique = new HashSet<>();
        for (ServerPlayer player : players) {
            if (player.server != server || !player.isAlive() || player.hasDisconnected()
                    || !unique.add(player.getUUID()) || RaidReturn.pending(player)
                    || matches.values().stream().anyMatch(raid -> raid.contains(player) || raid.level == player.level())) {
                return new StartResult(0, player.getScoreboardName() + " 已在对局中或暂时无法加入");
            }
        }
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "raid/" + UUID.randomUUID()));
        DemoRaid raid = null;
        try {
            raid = new DemoRaid(nextId++, formal, spawnGroup, DimensionApi.createVoid(server, key));
            matches.put(raid.id, raid);
            for (ServerPlayer player : players) {
                if (!raid.enter(player)) {
                    raid.end();
                    return new StartResult(0, "跨维度传送被阻止，本局取消");
                }
            }
            return new StartResult(raid.id, "已开启货场演示 #" + raid.id + "，共 " + players.size() + " 人");
        } catch (RuntimeException error) {
            EscapeFromBlockov.LOGGER.error("Could not start demo raid {}", key.location(), error);
            if (raid != null) raid.end();
            else if (DimensionApi.managedKeys().contains(key)) pendingRemoval.add(key);
            return new StartResult(0, "演示创建失败，请查看服务端日志");
        }
    }

    public static UUID activeRaid(ServerPlayer player) {
        return RaidLedger.activeRaid(player);
    }

    public static int aliveParticipants(ServerPlayer player) {
        RaidManager manager = INSTANCES.get(player.server);
        if (manager == null) return 0;
        for (DemoRaid raid : manager.matches.values()) {
            if (raid.contains(player)) {
                return (int) raid.level.players().stream().filter(ServerPlayer::isAlive).count();
            }
        }
        return 0;
    }

    boolean leave(ServerPlayer player) {
        return matches.values().stream().anyMatch(raid -> raid.leave(player));
    }

    boolean stop(int id) {
        DemoRaid raid = matches.get(id);
        if (raid == null) return false;
        raid.end();
        return true;
    }

    private void tick() {
        for (DemoRaid raid : List.copyOf(matches.values())) {
            raid.tick();
            // A dead player still belongs to the level until the respawn screen closes.
            if (raid.empty() && raid.level.players().stream().noneMatch(player -> !player.isAlive())) {
                matches.remove(raid.id);
                dispose(raid.level.dimension());
            }
        }
        if (server.getTickCount() % 100 == 0) {
            for (var key : Set.copyOf(pendingRemoval)) dispose(key);
        }
    }

    private void dispose(ResourceKey<Level> key) {
        var result = DimensionApi.remove(server, key);
        if (result.success() && result.dataDeleted()) pendingRemoval.remove(key);
        else pendingRemoval.add(key);
    }

    @SubscribeEvent
    public static void afterTick(ServerTickEvent.Post event) {
        RaidManager manager = INSTANCES.get(event.getServer());
        if (manager != null) manager.tick();
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            RaidManager manager = INSTANCES.get(player.server);
            if (manager != null) manager.matches.values().forEach(raid -> raid.logout(player));
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && RaidReturn.pending(player)) {
            if (RaidReturn.restore(player)) {
                player.sendSystemMessage(Component.literal("上次演示已结束，已返回入场位置"));
            }
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        RaidManager manager = INSTANCES.get(event.getServer());
        if (manager == null) return;
        manager.matches.values().forEach(DemoRaid::end);
        manager.tick();
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        INSTANCES.remove(event.getServer());
    }
}
