package cn.starfallplain.escapefromblockov.ModPayload;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SearchStatusPayload(boolean searching, int ticksLeft, int totalTicks, BlockPos pos)
        implements CustomPacketPayload {

    public static final Type<SearchStatusPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "search_status"));

    public static final StreamCodec<FriendlyByteBuf, SearchStatusPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL, SearchStatusPayload::searching,
                    ByteBufCodecs.VAR_INT, SearchStatusPayload::ticksLeft,
                    ByteBufCodecs.VAR_INT, SearchStatusPayload::totalTicks,
                    BlockPos.STREAM_CODEC, SearchStatusPayload::pos,
                    SearchStatusPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
