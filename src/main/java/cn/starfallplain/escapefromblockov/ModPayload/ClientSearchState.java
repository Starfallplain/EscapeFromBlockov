package cn.starfallplain.escapefromblockov.ModPayload;

import net.minecraft.core.BlockPos;

public class ClientSearchState {
    public static boolean searching = false;
    public static int ticksLeft = -1;
    public static int totalTicks = 60;
    public static BlockPos pos = null;

    public static void start(int total, BlockPos p) {
        searching = true;
        totalTicks = total;
        ticksLeft = total;
        pos = p;
        cn.starfallplain.escapefromblockov.EscapeFromBlockov.LOGGER.info(
                "[ClientSearchState] start total={} pos={}", total, p);
    }

    public static void update(int left) {
        ticksLeft = left;
        cn.starfallplain.escapefromblockov.EscapeFromBlockov.LOGGER.info(
                "[ClientSearchState] update left={}", left);
    }

    public static void stop() {
        searching = false;
        ticksLeft = -1;
        pos = null;
        cn.starfallplain.escapefromblockov.EscapeFromBlockov.LOGGER.info(
                "[ClientSearchState] stop");
    }
}