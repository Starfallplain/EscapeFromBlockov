package cn.starfallplain.escapefromblockov.extraction;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Server-side entry point for registering and using extraction points. */
public final class ExtractionApi {
    private ExtractionApi() {}

    public static ExtractionManager get(ServerLevel level) {
        return ExtractionManager.get(level);
    }

    public static void register(ServerLevel level, ExtractionPoint point) {
        get(level).register(point);
    }

    public static boolean remove(ServerLevel level, String id) {
        return get(level).remove(id);
    }

    public static ExtractionPoint point(ServerLevel level, String id) {
        return get(level).getPoint(id);
    }

    public static List<ExtractionPoint> points(ServerLevel level) {
        return get(level).points();
    }

    public static ExtractionResult attempt(ServerLevel level, ServerPlayer player, String pointId,
                                           ExtractionWallet wallet, ExtractionLootSink sink) {
        return get(level).attempt(level, player, pointId, wallet, sink);
    }
}
