package cn.starfallplain.escapefromblockov.item.inventory;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Empty client-to-server request to open the server-owned tactical inventory menu. */
public record OpenTacticalInventoryPayload() implements CustomPacketPayload {
    public static final OpenTacticalInventoryPayload INSTANCE = new OpenTacticalInventoryPayload();
    public static final Type<OpenTacticalInventoryPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "open_tactical_inventory"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenTacticalInventoryPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
