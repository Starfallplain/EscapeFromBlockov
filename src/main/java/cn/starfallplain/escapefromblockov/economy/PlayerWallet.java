package cn.starfallplain.escapefromblockov.economy;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * Per-player currency balance. Rubles are stored as a non-negative {@code long}.
 *
 * <p>The balance persists with the player and is synchronized to the client so a HUD or
 * trade UI can read it through {@link EconomyApi}.</p>
 */
public final class PlayerWallet implements INBTSerializable<CompoundTag> {
    public static final long DEFAULT_STARTING_BALANCE = 0L;

    private long balance = DEFAULT_STARTING_BALANCE;

    public PlayerWallet() {
        this(DEFAULT_STARTING_BALANCE);
    }

    public PlayerWallet(long balance) {
        this.balance = balance;
    }

    public long getBalance() {
        return this.balance;
    }

    /** Clamps the balance to a non-negative value. */
    public void setBalance(long balance) {
        this.balance = Math.max(0L, balance);
    }

    /** Adds a non-negative amount and returns the new balance, saturating at {@link Long#MAX_VALUE}. */
    public long add(long amount) {
        if (amount <= 0L) {
            return this.balance;
        }
        this.balance = Long.MAX_VALUE - this.balance < amount ? Long.MAX_VALUE : this.balance + amount;
        return this.balance;
    }

    public boolean canAfford(long amount) {
        return amount >= 0L && amount <= this.balance;
    }

    /**
     * Spends a non-negative amount.
     *
     * @return {@code true} when the balance was sufficient (or the amount was zero), otherwise {@code false}.
     */
    public boolean spend(long amount) {
        if (amount < 0L) {
            return false;
        }
        if (amount == 0L) {
            return true;
        }
        if (this.balance < amount) {
            return false;
        }
        this.balance -= amount;
        return true;
    }

    /** Transfers a non-negative amount from this wallet to the target when affordable. */
    public boolean transferTo(PlayerWallet target, long amount) {
        if (target == null || amount <= 0L) {
            return false;
        }
        if (!spend(amount)) {
            return false;
        }
        target.add(amount);
        return true;
    }

    public void sanitize() {
        if (this.balance < 0L) {
            this.balance = 0L;
        }
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("balance", this.balance);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        this.balance = tag.getLong("balance");
        sanitize();
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerWallet> STREAM_CODEC = StreamCodec.of(
            (buf, wallet) -> buf.writeLong(wallet.balance),
            buf -> new PlayerWallet(buf.readLong()));
}
