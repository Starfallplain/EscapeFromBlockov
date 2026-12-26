package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.ModLootInterfaces.LootSearchCompleteEvent;
import cn.starfallplain.escapefromblockov.ModLootInterfaces.SearchStatusQuery;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class LootSearchHandler implements SearchStatusQuery {

    private static final int TOTAL_TICKS = 60;

    private static boolean clientSearching = false;
    private static int clientTicksLeft = -1;
    private static int clientTotalTicks = TOTAL_TICKS;

    private record SearchState(BlockPos pos, int ticksLeft) {}

    private static final Map<UUID, SearchState> SEARCHING = new HashMap<>();

    public static void startSearch(Player player, BlockPos pos) {
        UUID uuid = player.getUUID();
        if (SEARCHING.containsKey(uuid)) return;

        if (player.level().getBlockEntity(pos) instanceof LootCrateBlockEntity crate
                && !crate.isSearched()) {
            LootPool.fillHardware(crate.inventory, player.getRandom(), player.level());
            crate.markSearched();
        }

        SEARCHING.put(uuid, new SearchState(pos.immutable(), TOTAL_TICKS));
        setClientSearchState(true, TOTAL_TICKS, TOTAL_TICKS);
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

        if (left > 0) {
            SEARCHING.put(uuid, new SearchState(state.pos(), left));
            setClientSearchState(true, left, TOTAL_TICKS);
            return;
        }

        // 搜索完成
        SEARCHING.remove(uuid);
        setClientSearchState(false, -1, TOTAL_TICKS);

        BlockEntity be = player.level().getBlockEntity(state.pos());
        if (!(be instanceof LootCrateBlockEntity crate)) {
            player.displayClientMessage(Component.literal("方块实体丢失"), false);
            return;
        }

        if (player instanceof ServerPlayer sp) {
            NeoForge.EVENT_BUS.post(new LootSearchCompleteEvent(sp, state.pos(), crate));
        }

        boolean gotAny = false;
        for (int i = 0; i < crate.inventory.getSlots(); i++) {
            ItemStack stack = crate.inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                player.addItem(stack.copy());
                crate.inventory.setStackInSlot(i, ItemStack.EMPTY);
                gotAny = true;
            }
        }

        if (gotAny) {
            player.displayClientMessage(Component.literal("搜索完成"), false);
        } else {
            player.displayClientMessage(Component.literal("箱子是空的"), false);
        }
    }

    public static void setClientSearchState(boolean searching, int ticksLeft, int totalTicks) {
        clientSearching = searching;
        clientTicksLeft = ticksLeft;
        clientTotalTicks = totalTicks;
    }

    public static boolean isClientSearching() {
        return clientSearching;
    }

    public static int getClientTicksLeft() {
        return clientTicksLeft;
    }

    public static int getClientTotalTicks() {
        return clientTotalTicks;
    }

    @Override
    public boolean isSearching(Player player) {
        return SEARCHING.containsKey(player.getUUID());
    }

    @Override
    public int getTicksLeft(Player player) {
        SearchState state = SEARCHING.get(player.getUUID());
        return state == null ? -1 : state.ticksLeft();
    }

    @Override
    public int getTotalTicks() {
        return TOTAL_TICKS;
    }

    public static boolean isSearchingStatic(Player player) {
        return SEARCHING.containsKey(player.getUUID());
    }

    public static int getTicksLeftStatic(Player player) {
        SearchState state = SEARCHING.get(player.getUUID());
        return state == null ? -1 : state.ticksLeft();
    }

    public static int getTotalTicksStatic() {
        return TOTAL_TICKS;
    }
}