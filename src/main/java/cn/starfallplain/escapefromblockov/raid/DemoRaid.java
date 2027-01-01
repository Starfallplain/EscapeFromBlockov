package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.extraction.ExtractionPoint;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** One live match. Only the server measures continuous time inside the marked area. */
final class DemoRaid {
    static final int HOLD_TICKS = 5 * 20;
    static final int LIMIT_TICKS = 10 * 60 * 20;

    private static final class Participant {
        final ServerPlayer player;
        int held;

        Participant(ServerPlayer player) {
            this.player = player;
        }
    }

    final int id;
    final ServerLevel level;
    private final ExtractionPoint gate;
    private final Map<UUID, Participant> players = new LinkedHashMap<>();
    private int elapsed;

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
        RaidReturn.remember(player);
        players.put(player.getUUID(), new Participant(player));
        player.teleportTo(level, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0, 0);
        if (player.serverLevel() != level) {
            players.remove(player.getUUID());
            RaidReturn.forget(player);
            return false;
        }
        player.fallDistance = 0;
        player.sendSystemMessage(Component.literal("货场演示 #" + id + "  ·  沿白色箭头前进，在绿色区域停留 5 秒撤离。"
                + "  /efbraid leave 可提前离开。").withStyle(ChatFormatting.AQUA));
        return true;
    }

    void logout(ServerPlayer player) {
        // Keep the return marker in the player's save until the next login.
        players.remove(player.getUUID());
    }

    boolean leave(ServerPlayer player) {
        if (!contains(player) || !player.isAlive() || player.serverLevel() != level) return false;
        if (!finish(player, "已退出演示")) return false;
        players.remove(player.getUUID());
        return true;
    }

    void end() {
        elapsed = LIMIT_TICKS - 1;
    }

    void tick() {
        elapsed++;
        players.values().removeIf(this::tickPlayer);
    }

    private boolean tickPlayer(Participant member) {
        ServerPlayer player = member.player;
        if (player.hasDisconnected()) return true;
        if (!player.isAlive() || player.serverLevel() != level) {
            RaidReturn.forget(player);
            return true;
        }
        if (elapsed >= LIMIT_TICKS) {
            return elapsed % 20 == 0 && finish(player, "演示结束，已返回");
        }
        if (player.getY() < DemoYard.ENTRY.getY() - 3) {
            return finish(player, "已离开演示场地，自动返回");
        }

        BlockPos feet = player.blockPosition();
        BlockPos center = gate.pos();
        boolean inside = Math.abs(feet.getX() - center.getX()) <= DemoYard.RADIUS
                && Math.abs(feet.getZ() - center.getZ()) <= DemoYard.RADIUS
                && feet.getY() == center.getY() && gate.allows(player) && gate.isOpenAt(level.getDayTime());
        if (!inside) {
            if (member.held > 0) {
                hint(player, "已离开绿色区域，撤离中断", ChatFormatting.YELLOW);
                member.held = 0;
            } else if (elapsed % 20 == 1) {
                int distance = (int) Math.ceil(Math.sqrt(feet.distSqr(center)));
                hint(player, "南门撤离点  ·  " + distance + " m    剩余 " + secondsLeft() + " 秒", ChatFormatting.AQUA);
            }
            return false;
        }

        member.held++;
        if (member.held >= HOLD_TICKS) {
            member.held = 0;
            return finish(player, "撤离成功！已携带随身物品返回");
        }
        if (member.held % 20 == 1) {
            hint(player, "正在撤离  ·  " + ((HOLD_TICKS - member.held + 19) / 20) + " 秒", ChatFormatting.GREEN);
        }
        return false;
    }

    private static void hint(ServerPlayer player, String text, ChatFormatting color) {
        player.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    private boolean finish(ServerPlayer player, String message) {
        if (!RaidReturn.restore(player)) {
            hint(player, "返回被阻止，请重试或联系管理员", ChatFormatting.RED);
            return false;
        }
        hint(player, message, ChatFormatting.GREEN);
        player.sendSystemMessage(Component.literal("货场 #" + id + "  ·  " + message).withStyle(ChatFormatting.GREEN));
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
