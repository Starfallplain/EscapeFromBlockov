package cn.starfallplain.escapefromblockov.shortcut;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-to-server quick-action intent. Carries only the action id; the server resolves every
 * slot and re-runs validation, so a forged client cannot skip any check.
 */
public record QuickActionRequest(String action) implements CustomPacketPayload {
    public static final Type<QuickActionRequest> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "quick_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, QuickActionRequest> STREAM_CODEC =
            StreamCodec.of((buf, request) -> buf.writeUtf(request.action, 32),
                    buf -> new QuickActionRequest(buf.readUtf(32)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
