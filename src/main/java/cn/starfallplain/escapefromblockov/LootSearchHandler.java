package cn.starfallplain.escapefromblockov;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class LootSearchHandler {

    private record SearchState(BlockPos pos, int ticksLeft) {}

    private static final Map<UUID, SearchState> SEARCHING = new HashMap<>();

    public static void startSearch(Player player, BlockPos pos) {
        UUID uuid = player.getUUID();
        if (SEARCHING.containsKey(uuid)) return;

        SEARCHING.put(uuid, new SearchState(pos.immutable(), 60));
        player.displayClientMessage(Component.literal("搜索中..."), true);
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;

        UUID uuid = player.getUUID();
        SearchState state = SEARCHING.get(uuid);
        if (state == null) return;

        int left = state.ticksLeft() - 1;
        if (left <= 0) {
            SEARCHING.remove(uuid);

            BlockEntity be = player.level().getBlockEntity(state.pos());
            if (be instanceof LootCrateBlockEntity crate) {
                ItemStack loot = crate.extractOne();
                if (!loot.isEmpty()) {
                    player.addItem(loot);
                    player.displayClientMessage(Component.literal("搜索完成"), false);
                } else {
                    player.displayClientMessage(Component.literal("箱子是空的"), false);
                }
            } else {
                player.displayClientMessage(Component.literal("方块实体丢失"), false);
            }
        } else {
            SEARCHING.put(uuid, new SearchState(state.pos(), left));
        }
    }
}