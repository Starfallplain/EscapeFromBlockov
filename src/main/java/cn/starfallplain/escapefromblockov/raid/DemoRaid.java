package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.economy.EconomyApi;
import cn.starfallplain.escapefromblockov.extraction.ExtractionPoint;
import cn.starfallplain.escapefromblockov.extraction.ExtractionManager;
import cn.starfallplain.escapefromblockov.extraction.ExtractionOutcome;
import cn.starfallplain.escapefromblockov.extraction.ExtractionResult;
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
        final ServerBossEvent bar = new ServerBossEvent(Component.literal("沿白色箭头前往南门绿区，停留 5 秒"),
                BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        int held;

        Participant(ServerPlayer player) {
            this.player = player;
        }
    }

    final int id;
    final UUID raidId = UUID.randomUUID();
    final ServerLevel level;
    final boolean formal;
    final String spawnGroup;
    private final ExtractionPoint gate;
    private final Map<UUID, Participant> players = new LinkedHashMap<>();
    private int elapsed;
    private int stopAt = LIMIT_TICKS;

    DemoRaid(int id, ServerLevel level) {
        this(id, false, "default", level);
    }

    DemoRaid(int id, boolean formal, String spawnGroup, ServerLevel level) {
        this.id = id;
        this.formal = formal;
        this.spawnGroup = spawnGroup == null || spawnGroup.isBlank() ? "default" : spawnGroup;
        this.level = level;
        this.gate = new DemoYard(level)
                .build(formal ? "south_gate_" + raidId : "south_gate")
                .requiredSpawnGroup(this.spawnGroup)
                .outcome(ExtractionOutcome.NONE);
        if (formal) {
            this.gate.oneShot(true);
            ExtractionManager.get(level).register(this.gate);
        }
        RaidGuardManager.spawnForRaid(level, raidId, DemoYard.GUARD_HOME,
                DemoYard.GUARD_PATROL_A, DemoYard.GUARD_PATROL_B);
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
        RaidLedger.begin(player, raidId, id, formal, spawnGroup, level.getGameTime());
        Participant member = new Participant(player);
        players.put(player.getUUID(), member);
        player.teleportTo(level, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0, 0);
        if (player.serverLevel() != level) {
            players.remove(player.getUUID());
            RaidReturn.forget(player);
            RaidLedger.cancel(player);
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
            if (!player.isAlive()) {
                RaidLedger.settle(player, raidId, RaidLedger.Outcome.DEATH, formal, elapsed / 20);
            } else {
                RaidLedger.settle(player, raidId, RaidLedger.Outcome.DISCONNECT, formal, elapsed / 20);
            }
            member.bar.removePlayer(player);
        }
    }

    boolean leave(ServerPlayer player) {
        if (!contains(player) || !player.isAlive() || player.serverLevel() != level) return false;
        if (!finish(player, RaidLedger.Outcome.LEAVE, "已退出演示")) return false;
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
            RaidLedger.settle(player, raidId, RaidLedger.Outcome.DISCONNECT, formal, elapsed / 20);
            return true;
        }
        if (!player.isAlive() || player.serverLevel() != level) {
            if (!player.isAlive()) {
                RaidLedger.settle(player, raidId, RaidLedger.Outcome.DEATH, formal, elapsed / 20);
            } else if (formal) {
                RaidLedger.settle(player, raidId, RaidLedger.Outcome.LEAVE, true, elapsed / 20);
            }
            RaidReturn.forget(player);
            return true;
        }
        if (elapsed >= stopAt) {
            return (elapsed - stopAt) % 20 == 0
                    && finish(player, stopAt == LIMIT_TICKS ? RaidLedger.Outcome.TIMEOUT : RaidLedger.Outcome.LEAVE,
                    "演示结束，已返回");
        }
        if (player.getY() < DemoYard.ENTRY.getY() - 3) {
            return finish(player, RaidLedger.Outcome.LEAVE, "已离开演示场地，自动返回");
        }

        BlockPos feet = player.blockPosition();
        BlockPos center = gate.pos();
        boolean spatial = Math.abs(feet.getX() - center.getX()) <= DemoYard.RADIUS
                && Math.abs(feet.getZ() - center.getZ()) <= DemoYard.RADIUS
                && feet.getY() == center.getY();
        ExtractionResult gateCheck = formal
                ? ExtractionManager.get(level).validate(level, player, gate.id(),
                level.getGameTime(), level.getDayTime())
                : ExtractionResult.SUCCESS;
        boolean inside = spatial && gateCheck.isSuccess();
        if (!inside) {
            boolean interrupted = member.held > 0;
            if (interrupted) {
                hint(player, "已离开绿色区域，撤离中断", ChatFormatting.YELLOW);
                member.held = 0;
            } else if (spatial && formal && elapsed % 20 == 1) {
                hint(player, "无法撤离：" + gateCheck.message(), ChatFormatting.YELLOW);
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
            return finish(player, RaidLedger.Outcome.SUCCESS, "撤离成功！物品已带回");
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

    private boolean finish(ServerPlayer player, RaidLedger.Outcome outcome, String message) {
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        if (outcome == RaidLedger.Outcome.SUCCESS && formal) {
            ExtractionResult result = ExtractionManager.get(level).attempt(level, player, gate.id(),
                    amount -> EconomyApi.spend(player, amount), null,
                    level.getGameTime(), level.getDayTime());
            if (!result.isSuccess()) {
                hint(player, "无法撤离：" + result.message(), ChatFormatting.RED);
                return false;
            }
        }
        if (!RaidReturn.restore(player)) {
            hint(player, "返回被阻止，请重试或联系管理员", ChatFormatting.RED);
            return false;
        }
        RaidLedger.Settlement settlement = RaidLedger.settle(player, raidId, outcome, formal, elapsed / 20);
        RaidReport.record(player, settlement);
        hint(player, message + (outcome == RaidLedger.Outcome.SUCCESS && formal ? "（物资已送达仓库）" : ""),
                ChatFormatting.GREEN);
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
