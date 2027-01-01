package cn.starfallplain.escapefromblockov.raid;

import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;

/** Read-only summary of the latest settlement receipt, never a second inventory. */
public final class RaidReport {
    private RaidReport() {}

    static void record(ServerPlayer player, RaidLedger.Settlement settlement) {
        // Receipts are persisted by RaidLedger.settle; this hook keeps call sites readable.
    }

    public static String latest(ServerPlayer player) {
        RaidLedger.Receipt receipt = RaidLedger.latestReceipt(player);
        if (receipt == null) return "尚无行动记录";
        String result = switch (receipt.outcome()) {
            case SUCCESS -> "撤离";
            case DEATH -> "阵亡";
            case TIMEOUT -> "超时";
            case LEAVE -> "退出";
            case DISCONNECT -> "断线";
        };
        return String.format(Locale.ROOT, "%s %02d:%02d  %d→%d 件  %s  ₽%d",
                result, receipt.seconds() / 60, receipt.seconds() % 60,
                receipt.entryCount(), receipt.exitCount(),
                receipt.formal() ? "正式" : "练习", receipt.netValue());
    }

    public static RaidLedger.Receipt latestReceipt(ServerPlayer player) {
        return RaidLedger.latestReceipt(player);
    }
}
