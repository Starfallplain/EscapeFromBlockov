package cn.starfallplain.escapefromblockov;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class LootCrateBlock extends BaseEntityBlock {

    public static final MapCodec<LootCrateBlock> CODEC = simpleCodec(LootCrateBlock::new);

    public LootCrateBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LootCrateBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                   BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.LOOT_CRATE.get()) return null;
        return (lvl, pos, blockState, blockEntity) -> {
            if (blockEntity instanceof LootCrateBlockEntity crate) crate.serverTick();
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
                                              BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof LootCrateBlockEntity crate
                    && crate.isSearchReady(level.getGameTime())) {
                if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                    cn.starfallplain.escapefromblockov.loot.LootTransferMenu.open(serverPlayer, crate);
                }
            } else {
                LootSearchHandler.startSearch(player, pos);
            }
        }
        return ItemInteractionResult.SUCCESS;
    }
}
