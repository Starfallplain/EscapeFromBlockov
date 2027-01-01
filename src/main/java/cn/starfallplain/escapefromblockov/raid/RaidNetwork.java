package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.client.debug.RaidAdminScreen;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class RaidNetwork {
    public static final int MAX_ROWS = 10;

    private RaidNetwork() {}

    public record Query(int page, int rows) implements CustomPacketPayload {
        static final Type<Query> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                EscapeFromBlockov.MODID, "raid_query"));
        static final StreamCodec<RegistryFriendlyByteBuf, Query> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Query::page, ByteBufCodecs.VAR_INT, Query::rows, Query::new);

        @Override
        public Type<Query> type() {
            return TYPE;
        }

        Page answer(ServerPlayer viewer) {
            if (!RaidManager.isAdmin(viewer)) return new Page(false, false, 0, 0, 0, List.of());
            return Page.slice(RaidManager.get(viewer.server).list(), page, rows, RaidReturn.pending(viewer));
        }
    }

    public record Page(boolean allowed, boolean inRaid, int total, int index, int pages, List<RaidManager.Summary> raids)
            implements CustomPacketPayload {
        static final Type<Page> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                EscapeFromBlockov.MODID, "raid_page"));
        private static final StreamCodec<RegistryFriendlyByteBuf, RaidManager.Summary> ROW = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RaidManager.Summary::id,
                ResourceLocation.STREAM_CODEC, RaidManager.Summary::dimension,
                ByteBufCodecs.VAR_INT, RaidManager.Summary::players,
                ByteBufCodecs.VAR_INT, RaidManager.Summary::extracting,
                ByteBufCodecs.VAR_INT, RaidManager.Summary::secondsLeft,
                RaidManager.Summary::new);
        static final StreamCodec<RegistryFriendlyByteBuf, Page> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Page::allowed, ByteBufCodecs.BOOL, Page::inRaid, ByteBufCodecs.VAR_INT, Page::total,
                ByteBufCodecs.VAR_INT, Page::index, ByteBufCodecs.VAR_INT, Page::pages,
                ROW.apply(ByteBufCodecs.list(MAX_ROWS)), Page::raids, Page::new);

        static Page slice(List<RaidManager.Summary> all, int requested, int rows, boolean inRaid) {
            int size = Math.clamp(rows, 1, MAX_ROWS);
            int pages = Math.max(1, Math.ceilDiv(all.size(), size));
            int index = Math.clamp(requested, 0, pages - 1);
            int start = index * size;
            return new Page(true, inRaid, all.size(), index, pages,
                    List.copyOf(all.subList(start, Math.min(start + size, all.size()))));
        }

        @Override
        public Type<Page> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Query.TYPE, Query.CODEC, (query, context) -> {
            if (context.player() instanceof ServerPlayer viewer) context.reply(query.answer(viewer));
        });
        registrar.playToClient(Page.TYPE, Page.CODEC, (page, context) -> RaidAdminScreen.receive(page));
    }
}
