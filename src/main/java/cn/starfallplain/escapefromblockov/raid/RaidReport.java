package cn.starfallplain.escapefromblockov.raid;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalGearSlot;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryAttachments;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryData;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Read-only item counts, never a second inventory that could be redeemed twice. */
public final class RaidReport {
    private static final String KEY = EscapeFromBlockov.MODID + ":last_raid";

    private RaidReport() {}

    static CompoundTag manifest(ServerPlayer player) {
        var items = new CompoundTag();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) count(items, inventory.getItem(i));
        var data = TacticalInventoryAttachments.getExistingOrNull(player);
        if (data != null) {
            for (var gear : TacticalGearSlot.values()) count(items, data.getGear(gear));
            for (var kind : TacticalContainerLayout.Kind.values()) {
                for (int i = 0; i < TacticalInventoryData.MAX_CONTAINER_SLOTS; i++) {
                    count(items, data.getContainer(kind, i));
                }
            }
        }
        return items;
    }

    private static void count(CompoundTag items, ItemStack stack) {
        if (stack.isEmpty()) return;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        items.putInt(id, items.getInt(id) + stack.getCount());
    }

    static void record(ServerPlayer player, DemoRaid raid, int ticks, String outcome, CompoundTag entry) {
        var root = player.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        var last = new CompoundTag();
        last.putString("dimension", raid.level.dimension().location().toString());
        last.putInt("id", raid.id);
        last.putInt("seconds", ticks / 20);
        last.putString("result", outcome);
        last.put("entry", entry);
        if (player.isAlive()) last.put("exit", manifest(player));
        persisted.put(KEY, last);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static int total(CompoundTag items) {
        return items.getAllKeys().stream().mapToInt(items::getInt).sum();
    }

    public static String latest(ServerPlayer player) {
        var last = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
        if (last.isEmpty()) return "尚无行动记录";
        int seconds = last.getInt("seconds");
        return String.format(Locale.ROOT, "%s %02d:%02d  %d→%d 件", last.getString("result"),
                seconds / 60, seconds % 60, total(last.getCompound("entry")), total(last.getCompound("exit")));
    }
}
