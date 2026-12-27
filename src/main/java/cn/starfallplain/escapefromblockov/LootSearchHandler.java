package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.sound.InteractionSound;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public class LootSearchHandler {

    private record SearchState(BlockPos pos, int ticksLeft) {}

    private static final Map<UUID, SearchState> SEARCHING = new HashMap<>();

    public static void startSearch(Player player, BlockPos pos) {
        UUID uuid = player.getUUID();
        if (SEARCHING.containsKey(uuid)) return;

        SEARCHING.put(uuid, new SearchState(pos.immutable(), 60));
        InteractionSound.play(player, SoundEvents.EXPERIENCE_ORB_PICKUP);
        player.displayClientMessage(Component.literal("搜索中..."), true);
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SEARCHING.remove(event.getEntity().getUUID());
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
                    InteractionSound.play(player, SoundEvents.ITEM_PICKUP);
                    player.displayClientMessage(Component.literal("搜索完成"), false);
                } else {
                    InteractionSound.play(player, SoundEvents.ITEM_PICKUP, 0.5F);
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
