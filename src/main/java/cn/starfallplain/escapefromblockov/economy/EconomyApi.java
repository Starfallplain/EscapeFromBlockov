package cn.starfallplain.escapefromblockov.economy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Public currency API. Reads work on both sides after attachment sync; writes require a
 * {@link ServerPlayer} and push the updated balance to the client.
 */
public final class EconomyApi {
    private EconomyApi() {}

    public static PlayerWallet get(Player player) {
        return player.getData(EconomyAttachments.PLAYER_WALLET.get());
    }

    public static long getBalance(Player player) {
        return get(player).getBalance();
    }

    public static boolean canAfford(Player player, long amount) {
        return get(player).canAfford(amount);
    }

    /** Sets the balance to an absolute non-negative value and returns it. */
    public static long setBalance(ServerPlayer player, long balance) {
        PlayerWallet wallet = get(player);
        wallet.setBalance(balance);
        sync(player);
        return wallet.getBalance();
    }

    /** Adds a non-negative amount and returns the new balance. */
    public static long add(ServerPlayer player, long amount) {
        PlayerWallet wallet = get(player);
        long result = wallet.add(amount);
        if (result != 0L || amount > 0L) {
            sync(player);
        }
        return result;
    }

    /** Spends a non-negative amount and returns whether the wallet could afford it. */
    public static boolean spend(ServerPlayer player, long amount) {
        PlayerWallet wallet = get(player);
        boolean spent = wallet.spend(amount);
        if (spent && amount != 0L) {
            sync(player);
        }
        return spent;
    }

    /** Transfers rubles between two players. Returns {@code false} for a self-transfer or insufficient funds. */
    public static boolean transfer(ServerPlayer from, ServerPlayer to, long amount) {
        if (from.getUUID().equals(to.getUUID())) {
            return false;
        }
        boolean transferred = get(from).transferTo(get(to), amount);
        if (transferred) {
            sync(from);
            sync(to);
        }
        return transferred;
    }

    public static void sync(ServerPlayer player) {
        player.syncData(EconomyAttachments.PLAYER_WALLET.get());
    }
}
