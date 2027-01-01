package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.ModLootInterfaces.LootSearchCompleteEvent;
import cn.starfallplain.escapefromblockov.ModLootInterfaces.SearchStatusQuery;
import cn.starfallplain.escapefromblockov.ModPayload.ClientSearchState;
import cn.starfallplain.escapefromblockov.ModPayload.SearchStatusPayload;
import cn.starfallplain.escapefromblockov.sound.InteractionSound;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public class LootSearchHandler implements SearchStatusQuery {
    private record SearchState(ResourceKey<Level> dimension, BlockPos pos, int ticksLeft) {}

    private static final Map<UUID, SearchState> SEARCHING = new HashMap<>();
    private static final int TOTAL_TICKS = 60;

    public static void startSearch(Player player, BlockPos pos) {
        UUID uuid = player.getUUID();
        SearchState existing = SEARCHING.get(uuid);
        if (existing != null && existing.dimension().equals(player.level().dimension())
                && existing.pos().equals(pos)) return;
        if (!(player.level().getBlockEntity(pos) instanceof LootCrateBlockEntity crate)) {
            return;
        }
        if (!player.level().isClientSide && crate.isSearchReady(player.level().getGameTime())) {
            if (player instanceof ServerPlayer serverPlayer) {
                cn.starfallplain.escapefromblockov.loot.LootTransferMenu.open(serverPlayer, crate);
            }
            return;
        }
        int total = crate.beginSearch(player.level().getGameTime());
        if (player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer,
                    new SearchStatusPayload(true, total, TOTAL_TICKS, pos.immutable()));
        }
        SEARCHING.put(uuid, new SearchState(player.level().dimension(), pos.immutable(), total));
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
        if (!player.level().dimension().equals(state.dimension())
                || player.blockPosition().distSqr(state.pos()) > 36.0D) {
            cancelSearch(player instanceof ServerPlayer serverPlayer ? serverPlayer : null, uuid, state);
            return;
        }
        int left = state.ticksLeft() - 1;
        if (left <= 0) {
            SEARCHING.remove(uuid);
            if (player instanceof ServerPlayer serverPlayer) {
                PacketDistributor.sendToPlayer(serverPlayer,
                        new SearchStatusPayload(false, -1, TOTAL_TICKS, state.pos()));
            }

            BlockEntity blockEntity = player.level().getBlockEntity(state.pos());
            if (blockEntity instanceof LootCrateBlockEntity crate) {
                if (player instanceof ServerPlayer serverPlayer) {
                    NeoForge.EVENT_BUS.post(new LootSearchCompleteEvent(serverPlayer, state.pos(), crate));
                    cn.starfallplain.escapefromblockov.loot.LootTransferMenu.open(serverPlayer, crate);
                }
                InteractionSound.play(player, SoundEvents.ITEM_PICKUP, 0.5F);
                player.displayClientMessage(Component.literal("搜索完成"), false);
            } else {
                player.displayClientMessage(Component.literal("方块实体丢失"), false);
            }
        } else {
            SEARCHING.put(uuid, new SearchState(state.dimension(), state.pos(), left));
            if (left % 10 == 0 && player instanceof ServerPlayer serverPlayer) {
                PacketDistributor.sendToPlayer(serverPlayer,
                        new SearchStatusPayload(true, left, TOTAL_TICKS, state.pos()));
            }
        }
    }

    private static void cancelSearch(ServerPlayer serverPlayer, UUID uuid, SearchState state) {
        SEARCHING.remove(uuid);
        if (serverPlayer != null) {
            PacketDistributor.sendToPlayer(serverPlayer,
                    new SearchStatusPayload(false, -1, TOTAL_TICKS, state.pos()));
            serverPlayer.displayClientMessage(Component.literal("搜索中断"), true);
        }
    }

    @Override
    public boolean isSearching(Player player) {
        if (player.level().isClientSide()) {
            return ClientSearchState.searching;
        }
        return SEARCHING.containsKey(player.getUUID());
    }

    @Override
    public int getTicksLeft(Player player) {
        if (player.level().isClientSide()) {
            return ClientSearchState.ticksLeft;
        }
        SearchState state = SEARCHING.get(player.getUUID());
        return state == null ? -1 : state.ticksLeft();
    }

    @Override
    public int getTotalTicks() {
        return TOTAL_TICKS;
    }
}
