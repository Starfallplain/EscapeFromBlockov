package cn.starfallplain.escapefromblockov.stamina;

import cn.starfallplain.escapefromblockov.Config;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 体力系统的只读与服务器写入入口。
 *
 * <p>客户端可通过 getter 和 canStartSprinting 读取同步后的状态；consume、restore、
 * setCurrent 和 sync 只应由服务端调用。</p>
 */
public final class StaminaApi {
    private StaminaApi() {}

    public static PlayerStamina get(Player player) {
        return player.getData(StaminaAttachments.PLAYER_STAMINA.get());
    }

    public static float getCurrent(Player player) {
        return get(player).getCurrent();
    }

    public static float getMax(Player player) {
        return get(player).getMax();
    }

    public static float getRatio(Player player) {
        return get(player).getRatio();
    }

    public static boolean canStartSprinting(Player player) {
        return get(player).canStartSprinting(Config.STAMINA_RESTART_THRESHOLD.get().floatValue());
    }

    public static boolean isDepleted(Player player) {
        return get(player).isDepleted();
    }

    /** 消耗体力，返回实际扣除量。耗尽时会立刻停止当前冲刺。 */
    public static float consume(ServerPlayer player, float amount) {
        PlayerStamina stamina = get(player);
        float consumed = stamina.consume(amount);
        if (consumed > 0.0F) {
            if (stamina.isDepleted() && player.isSprinting()) {
                player.setSprinting(false);
            }
            syncIfNeeded(player, stamina.isDepleted());
        }
        return consumed;
    }

    /** 恢复体力，返回实际恢复量。 */
    public static float restore(ServerPlayer player, float amount) {
        PlayerStamina stamina = get(player);
        float restored = stamina.restore(amount);
        if (restored > 0.0F) {
            syncIfNeeded(player, false);
        }
        return restored;
    }

    /** 直接设置当前体力，并按节流规则同步客户端。 */
    public static void setCurrent(ServerPlayer player, float current) {
        PlayerStamina stamina = get(player);
        float before = stamina.getCurrent();
        stamina.setCurrent(current);
        if (Float.compare(before, stamina.getCurrent()) != 0) {
            if (stamina.isDepleted() && player.isSprinting()) {
                player.setSprinting(false);
            }
            syncIfNeeded(player, stamina.isDepleted());
        }
    }

    public static void refill(ServerPlayer player) {
        PlayerStamina stamina = get(player);
        stamina.refill();
        syncIfNeeded(player, true);
    }

    public static void sync(ServerPlayer player) {
        player.syncData(StaminaAttachments.PLAYER_STAMINA.get());
        get(player).markSynced(player.level().getGameTime());
    }

    public static void syncIfNeeded(ServerPlayer player, boolean force) {
        PlayerStamina stamina = get(player);
        long gameTime = player.level().getGameTime();
        if (stamina.shouldSync(gameTime,
                Config.STAMINA_SYNC_STEP.get().floatValue(),
                Config.STAMINA_SYNC_INTERVAL_TICKS.get(),
                force)) {
            sync(player);
        }
    }
}
