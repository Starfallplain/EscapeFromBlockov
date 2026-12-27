package cn.starfallplain.escapefromblockov.survival;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Public survival-state API for hydration and normalized hunger values.
 * Reads work on both sides after attachment sync; writes require a {@link ServerPlayer}.
 */
public final class SurvivalApi {
    public static final float DEFAULT_MAX_THIRST = PlayerSurvival.DEFAULT_MAX_THIRST;
    public static final int VANILLA_MAX_FOOD = 20;
    public static final float NORMALIZED_MAX_HUNGER = 100.0F;
    private static final float SYNC_STEP = 0.5F;
    private static final int SYNC_INTERVAL_TICKS = 10;

    private SurvivalApi() {}

    public static PlayerSurvival get(Player player) {
        return player.getData(SurvivalAttachments.PLAYER_SURVIVAL.get());
    }

    public static float getThirst(Player player) {
        return get(player).getCurrent();
    }

    public static float getMaxThirst(Player player) {
        return get(player).getMax();
    }

    public static float getThirstRatio(Player player) {
        return get(player).getRatio();
    }

    public static boolean isDehydrated(Player player) {
        return get(player).isDepleted();
    }

    /** Restores hydration and returns the amount actually restored. */
    public static float restoreThirst(ServerPlayer player, float amount) {
        PlayerSurvival survival = get(player);
        float restored = survival.restore(amount);
        if (restored > 0.0F) {
            sync(player);
        }
        return restored;
    }

    /** Consumes hydration and returns the amount actually consumed. */
    public static float consumeThirst(ServerPlayer player, float amount) {
        PlayerSurvival survival = get(player);
        float consumed = survival.consume(amount);
        if (consumed > 0.0F) {
            syncIfNeeded(player, survival.isDepleted());
        }
        return consumed;
    }

    public static void setThirst(ServerPlayer player, float current) {
        PlayerSurvival survival = get(player);
        float before = survival.getCurrent();
        survival.setCurrent(current);
        if (Float.compare(before, survival.getCurrent()) != 0) {
            sync(player);
        }
    }

    public static void refillThirst(ServerPlayer player) {
        get(player).refill();
        sync(player);
    }

    public static boolean setMaxThirst(ServerPlayer player, float max) {
        PlayerSurvival survival = get(player);
        boolean changed = survival.setMax(max);
        if (changed) {
            sync(player);
        }
        return changed;
    }

    /** Vanilla hunger points, 0..20. */
    public static int getHunger(Player player) {
        return player.getFoodData().getFoodLevel();
    }

    /** Normalized hunger, 0..100, used by the tabular status panel. */
    public static float getNormalizedHunger(Player player) {
        return getHunger(player) * (NORMALIZED_MAX_HUNGER / VANILLA_MAX_FOOD);
    }

    public static float getHungerRatio(Player player) {
        return Math.max(0.0F, Math.min(1.0F,
                player.getFoodData().getFoodLevel() / (float) VANILLA_MAX_FOOD));
    }

    /** Feeds the player in vanilla hunger points and returns the amount actually added. */
    public static int restoreHunger(ServerPlayer player, int foodPoints) {
        if (foodPoints <= 0) {
            return 0;
        }
        var food = player.getFoodData();
        int before = food.getFoodLevel();
        food.setFoodLevel(Math.min(VANILLA_MAX_FOOD, before + foodPoints));
        return food.getFoodLevel() - before;
    }

    public static void sync(ServerPlayer player) {
        player.syncData(SurvivalAttachments.PLAYER_SURVIVAL.get());
        get(player).markSynced(player.level().getGameTime());
    }

    public static void syncIfNeeded(ServerPlayer player, boolean force) {
        PlayerSurvival survival = get(player);
        long gameTime = player.level().getGameTime();
        if (survival.shouldSync(gameTime, SYNC_STEP, SYNC_INTERVAL_TICKS, force)) {
            sync(player);
        }
    }
}
