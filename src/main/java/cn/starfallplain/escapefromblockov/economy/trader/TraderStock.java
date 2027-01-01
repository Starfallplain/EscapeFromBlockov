package cn.starfallplain.escapefromblockov.economy.trader;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Only offer definitions are shared. All dimensions of one server use that save's stock. */
final class TraderStock extends SavedData {
    private final CompoundTag counts;

    private TraderStock(CompoundTag counts) {
        this.counts = counts;
    }

    static TraderStock get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(
                () -> new TraderStock(new CompoundTag()), (tag, registries) -> new TraderStock(tag)),
                "escapefromblockov_trader_stock");
    }

    private String key(Trader trader, TradeOffer offer) {
        return trader.id() + "/" + BuiltInRegistries.ITEM.getKey(offer.getItem());
    }

    int available(Trader trader, TradeOffer offer) {
        String key = key(trader, offer);
        return counts.contains(key) ? counts.getInt(key) : offer.getStock();
    }

    void update(Trader trader, TradeOffer offer, int amount) {
        counts.putInt(key(trader, offer), Math.max(0, amount));
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return tag.merge(counts);
    }
}
