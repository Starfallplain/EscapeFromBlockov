package cn.starfallplain.escapefromblockov.client.menu;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.mixin.IntegratedServerAccessor;
import cn.starfallplain.escapefromblockov.mixin.ServerConnectionAccessor;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionRequest;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionType;
import cn.starfallplain.escapefromblockov.ui.ClientUiContext;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

/** The save is the profile boundary. A temporary listener must never imply a temporary character. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public enum LocalCampaign {
    PVE("efb_pve", "Blockov PvE"),
    DEBUG("efb_pvp_debug", "Blockov PvP Debug");

    final String folder;
    private final String name;
    private static boolean awaitingLobby;

    LocalCampaign(String folder, String name) {
        this.folder = folder;
        this.name = name;
    }

    void open(Minecraft mc, Screen parent) {
        if (mc.isDemo() || mc.level != null || mc.getSingleplayerServer() != null) return;
        if (this == DEBUG && (FMLEnvironment.production || !mc.allowsMultiplayer())) return;
        var flows = mc.createWorldOpenFlows();
        if (Files.exists(mc.getLevelSource().getLevelPath(folder))) {
            // Never replace an existing save, even if the previous launch was interrupted.
            flows.openWorld(folder, () -> mc.setScreen(parent));
            return;
        }
        var rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        var settings = new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.NORMAL,
                this == DEBUG, rules, WorldDataConfiguration.DEFAULT);
        flows.createFreshLevel(folder, settings, new WorldOptions(1L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET)
                        .getOrThrow(WorldPresets.FLAT).createWorldDimensions(), parent);
    }

    private static LocalCampaign identify(IntegratedServer server) {
        String folder = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
        for (var mode : values()) if (mode.folder.equals(folder)) return mode;
        return null;
    }

    @SubscribeEvent
    public static void starting(ServerStartingEvent event) {
        if (!(event.getServer() instanceof IntegratedServer server)) return;
        LocalCampaign mode = identify(server);
        if (mode == null) return;
        server.setPvpAllowed(mode == DEBUG);
        if (mode != DEBUG || FMLEnvironment.production || !Minecraft.getInstance().allowsMultiplayer()) return;

        // Port zero lets the OS reserve an available port atomically. The server owns and
        // closes the listener. Avoid publishServer(), which binds all interfaces and advertises on LAN.
        var connection = server.getConnection();
        try {
            connection.startTcpServerListener(InetAddress.getByName("127.0.0.1"), 0);
            var channels = ((ServerConnectionAccessor) connection).escapefromblockov$channels();
            int port = ((InetSocketAddress) channels.getLast().channel().localAddress()).getPort();
            ((IntegratedServerAccessor) server).escapefromblockov$setPublishedPort(port);
            EscapeFromBlockov.LOGGER.info("PvP debug server listening at 127.0.0.1:{}", port);
        } catch (IOException | RuntimeException error) {
            EscapeFromBlockov.LOGGER.error("Failed to bind PvP debug server on loopback", error);
        }
    }

    public static String label(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) return "多人服务器";
        LocalCampaign mode = identify(server);
        if (mode == null) return "本地世界";
        if (mode == PVE) return "PvE   /   本地行动";
        return server.isPublished() ? "PvP   /   127.0.0.1:" + server.getPort() : "PvP 调试端口未开启";
    }

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        awaitingLobby = server != null && identify(server) != null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        awaitingLobby = false;
    }

    @SubscribeEvent
    public static void ready(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!awaitingLobby || !ClientUiContext.isUnobstructedGameplay(mc) || mc.getOverlay() != null) return;
        awaitingLobby = false;
        PacketDistributor.sendToServer(new QuickActionRequest(QuickActionType.OPEN_STASH.id()));
    }
}
