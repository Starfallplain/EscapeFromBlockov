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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public class LootSearchHandler implements SearchStatusQuery {
    private record SearchState(BlockPos pos, int ticksLeft) {}

    private static final Map<UUID, SearchState> SEARCHING = new HashMap<>();
    private static final int TOTAL_TICKS = 60;

    public static void startSearch(Player player, BlockPos pos) {
        UUID uuid = player.getUUID();
        if (SEARCHING.containsKey(uuid)) return;
        if (player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer,
                    new SearchStatusPayload(true, TOTAL_TICKS, TOTAL_TICKS, pos.immutable()));
        }
        if (player.level().getBlockEntity(pos) instanceof LootCrateBlockEntity crate
                && !crate.isSearched() && crate.isEmpty()) {
            LootPool.fillHardware(crate.inventory, player.getRandom(), player.level());
            crate.markSearched();
        }
        SEARCHING.put(uuid, new SearchState(pos.immutable(), TOTAL_TICKS));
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
            if (player instanceof ServerPlayer serverPlayer) {
                PacketDistributor.sendToPlayer(serverPlayer,
                        new SearchStatusPayload(false, -1, TOTAL_TICKS, state.pos()));
            }

            BlockEntity blockEntity = player.level().getBlockEntity(state.pos());
            if (blockEntity instanceof LootCrateBlockEntity crate) {
                boolean gotAny = false;
                for (int i = 0; i < crate.inventory.getSlots(); i++) {
                    ItemStack stack = crate.inventory.getStackInSlot(i);
                    if (!stack.isEmpty()) {
                        player.addItem(stack.copy());
                        gotAny = true;
                    }
                }
                crate.clearInventory();
                if (player instanceof ServerPlayer serverPlayer) {
                    NeoForge.EVENT_BUS.post(new LootSearchCompleteEvent(serverPlayer, state.pos(), crate));
                }
                if (gotAny) {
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
            if (left % 10 == 0 && player instanceof ServerPlayer serverPlayer) {
                PacketDistributor.sendToPlayer(serverPlayer,
                        new SearchStatusPayload(true, left, TOTAL_TICKS, state.pos()));
            }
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
