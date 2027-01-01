package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.extraction.ExtractionPoint;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

/** One live match. Only the server measures continuous time inside the marked area. */
final class DemoRaid {
    static final int HOLD_TICKS = 5 * 20;
    static final int LIMIT_TICKS = 10 * 60 * 20;

    private static final class Participant {
        final ServerPlayer player;
        final net.minecraft.nbt.CompoundTag entry;
        final ServerBossEvent bar = new ServerBossEvent(Component.literal("沿白色箭头前往南门绿区，停留 5 秒"),
                BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        int held;

        Participant(ServerPlayer player) {
            this.player = player;
            this.entry = RaidReport.manifest(player);
        }
    }

    final int id;
    final ServerLevel level;
    private final ExtractionPoint gate;
    private final Map<UUID, Participant> players = new LinkedHashMap<>();
    private int elapsed;
    private int stopAt = LIMIT_TICKS;

    DemoRaid(int id, ServerLevel level) {
        this.id = id;
        this.level = level;
        this.gate = new DemoYard(level).build();
    }

    boolean contains(ServerPlayer player) {
        return players.containsKey(player.getUUID());
    }

    boolean empty() {
        return players.isEmpty();
    }

    boolean enter(ServerPlayer player) {
        int slot = players.size() % 15;
        BlockPos spawn = DemoYard.ENTRY.offset((slot + 2) % 5 - 2, 0, -(slot / 5));
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        RaidReturn.remember(player);
        Participant member = new Participant(player);
        players.put(player.getUUID(), member);
        player.teleportTo(level, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0, 0);
        if (player.serverLevel() != level) {
            players.remove(player.getUUID());
            RaidReturn.forget(player);
            return false;
        }
        player.fallDistance = 0;
        member.bar.addPlayer(player);
        hint(player, "/efbraid leave 可提前退出", ChatFormatting.AQUA);
        return true;
    }

    void logout(ServerPlayer player) {
        // Keep the return marker in the player's save until the next login.
        Participant member = players.remove(player.getUUID());
        if (member != null) {
            RaidReport.record(player, this, elapsed, player.isAlive() ? "断线" : "阵亡", member.entry);
            member.bar.removePlayer(player);
        }
    }

    boolean leave(ServerPlayer player) {
        if (!contains(player) || !player.isAlive() || player.serverLevel() != level) return false;
        if (!finish(player, "退出", "已退出演示")) return false;
        players.remove(player.getUUID()).bar.removePlayer(player);
        return true;
    }

    void end() {
        stopAt = elapsed + 1;
    }

    void tick() {
        elapsed++;
        players.values().removeIf(member -> {
            if (!tickPlayer(member)) return false;
            member.bar.removePlayer(member.player);
            return true;
        });
    }

    private boolean tickPlayer(Participant member) {
        ServerPlayer player = member.player;
        if (player.hasDisconnected()) {
            RaidReport.record(player, this, elapsed, "断线", member.entry);
            return true;
        }
        if (!player.isAlive() || player.serverLevel() != level) {
            RaidReport.record(player, this, elapsed, player.isAlive() ? "离场" : "阵亡", member.entry);
            RaidReturn.forget(player);
            return true;
        }
        if (elapsed >= stopAt) {
            return (elapsed - stopAt) % 20 == 0 && finish(player, stopAt == LIMIT_TICKS ? "超时" : "终止", "演示结束，已返回");
        }
        if (player.getY() < DemoYard.ENTRY.getY() - 3) {
            return finish(player, "越界", "已离开演示场地，自动返回");
        }

        BlockPos feet = player.blockPosition();
        BlockPos center = gate.pos();
        boolean inside = Math.abs(feet.getX() - center.getX()) <= DemoYard.RADIUS
                && Math.abs(feet.getZ() - center.getZ()) <= DemoYard.RADIUS
                && feet.getY() == center.getY() && gate.allows(player) && gate.isOpenAt(level.getDayTime());
        if (!inside) {
            boolean interrupted = member.held > 0;
            if (interrupted) {
                hint(player, "已离开绿色区域，撤离中断", ChatFormatting.YELLOW);
                member.held = 0;
            }
            if (interrupted || elapsed % 20 == 1) {
                int distance = (int) Math.ceil(Math.sqrt(feet.distSqr(center)));
                int seconds = secondsLeft();
                String label = elapsed <= 100 ? "沿白色箭头前往南门绿区，停留 5 秒"
                        : String.format(Locale.ROOT, "货场 #%d  ·  南门绿区 %d m  ·  剩余 %02d:%02d",
                                id, distance, seconds / 60, seconds % 60);
                member.bar.setColor(BossEvent.BossBarColor.BLUE);
                member.bar.setName(Component.literal(label));
                member.bar.setProgress(1.0F - (float) elapsed / LIMIT_TICKS);
            }
            return false;
        }

        member.held++;
        if (member.held >= HOLD_TICKS) {
            member.held = 0;
            return finish(player, "撤离", "撤离成功！物品已带回");
        }
        if (member.held % 20 == 1) {
            member.bar.setColor(BossEvent.BossBarColor.GREEN);
            member.bar.setName(Component.literal("正在撤离  ·  " + ((HOLD_TICKS - member.held + 19) / 20) + " 秒"));
        }
        member.bar.setProgress((float) member.held / HOLD_TICKS);
        return false;
    }

    private static void hint(ServerPlayer player, String text, ChatFormatting color) {
        player.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    private boolean finish(ServerPlayer player, String outcome, String message) {
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        if (!RaidReturn.restore(player)) {
            hint(player, "返回被阻止，请重试或联系管理员", ChatFormatting.RED);
            return false;
        }
        RaidReport.record(player, this, elapsed, outcome, players.get(player.getUUID()).entry);
        hint(player, message, ChatFormatting.GREEN);
        return true;
    }

    private int secondsLeft() {
        return Math.max(0, LIMIT_TICKS - elapsed + 19) / 20;
    }

    RaidManager.Summary summary() {
        int extracting = (int) players.values().stream().filter(member -> member.held > 0).count();
        return new RaidManager.Summary(id, level.dimension().location(), players.size(), extracting, secondsLeft());
    }
}
