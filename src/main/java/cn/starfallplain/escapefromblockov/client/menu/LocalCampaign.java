package cn.starfallplain.escapefromblockov.client.menu;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.mixin.IntegratedServerAccessor;
import cn.starfallplain.escapefromblockov.mixin.ServerConnectionAccessor;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

/** The save is the profile boundary. A temporary listener must never imply a temporary character. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public enum LocalCampaign {
    PVE("efb_pve", "Blockov PvE"),
    DEBUG("efb_pvp_debug", "Blockov PvP Debug");

    final String folder;
    private final String name;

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

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(player.server instanceof IntegratedServer server)) return;
        LocalCampaign mode = identify(server);
        if (mode == null) return;
        String label = mode == PVE ? "PvE" : server.isPublished()
                ? "PvP  ·  127.0.0.1:" + server.getPort() : "PvP 调试端口未开启";
        player.displayClientMessage(Component.literal(label + "    K 整备仓库    B 战术装备"), true);
    }
}
