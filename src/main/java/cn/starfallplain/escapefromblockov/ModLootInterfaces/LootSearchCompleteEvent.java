package cn.starfallplain.escapefromblockov.ModLootInterfaces;

import cn.starfallplain.escapefromblockov.LootCrateBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

public class LootSearchCompleteEvent extends Event {
    public final ServerPlayer player;
    public final BlockPos pos;
    public final LootCrateBlockEntity crate;

    public LootSearchCompleteEvent(ServerPlayer player, BlockPos pos, LootCrateBlockEntity crate) {
        this.player = player;
        this.pos = pos;
        this.crate = crate;
    }
}