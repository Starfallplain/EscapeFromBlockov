package cn.starfallplain.escapefromblockov.item.medical;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public record MedicalRequest(int slot, String id, String part) implements CustomPacketPayload {
    public static final Type<MedicalRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            EscapeFromBlockov.MODID, "medical_request"));
    private static final StreamCodec<RegistryFriendlyByteBuf, MedicalRequest> CODEC = StreamCodec.of((buf, msg) -> {
        buf.writeVarInt(msg.slot);
        buf.writeUtf(msg.id, 64);
        buf.writeUtf(msg.part, 16);
    }, buf -> new MedicalRequest(buf.readVarInt(), buf.readUtf(64), buf.readUtf(16)));

    @Override
    public Type<MedicalRequest> type() { return TYPE; }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, MedicalRequest::handle);
    }

    private static void handle(MedicalRequest request, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        if (request.slot == -1) {
            if (ItemUseApi.current(player) != null) ItemUseApi.cancel(player);
            return;
        }
        if (request.slot < 0 || request.slot >= 36 && request.slot != Inventory.SLOT_OFFHAND
                || player.containerMenu != player.inventoryMenu || !player.inventoryMenu.getCarried().isEmpty()) return;
        var stack = player.getInventory().getItem(request.slot);
        if (stack.getItem() instanceof MedicalItem item && item.spec.id().equals(request.id))
            ItemUseApi.begin(player, request.slot, request.part);
    }
}
