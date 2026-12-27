package cn.starfallplain.escapefromblockov.item.inventory;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Player attachment registration for authoritative tactical inventory data. */
public final class TacticalInventoryAttachments {
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EscapeFromBlockov.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<TacticalInventoryData>> DATA =
            TYPES.register("tactical_inventory", () -> AttachmentType.<CompoundTag, TacticalInventoryData>serializable(
                    TacticalInventoryData::new).build());

    private TacticalInventoryAttachments() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    public static TacticalInventoryData get(Player player) {
        return player.getData(DATA);
    }

    public static TacticalInventoryData getExistingOrNull(Player player) {
        return player.getExistingDataOrNull(DATA);
    }
}
