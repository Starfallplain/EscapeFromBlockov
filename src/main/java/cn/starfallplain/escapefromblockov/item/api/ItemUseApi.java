package cn.starfallplain.escapefromblockov.item.api;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.*;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** One transient action per player. All target selection, validation and consumption run on the server. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class ItemUseApi {
    private ItemUseApi() {}

    public interface Action {
        /** Return null to reject. The returned target is locked until completion. */
        Plan prepare(ServerPlayer player, ItemStack stack, String requested);
        boolean finish(ServerPlayer player, ItemStack stack, Plan plan);
        default void animate(ServerPlayer player, ItemStack stack, boolean start) {}
        default boolean interruptOnHit() { return false; }
    }

    public record Plan(String target, int duration, int cooldown) {
        public Plan {
            if (target == null || duration <= 0 || cooldown < 0) throw new IllegalArgumentException();
        }
    }

    public record Session(ItemStack stack, Plan plan, long start, int slot, int selected) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Session> CODEC = StreamCodec.of((buf, session) -> {
            ItemStack.STREAM_CODEC.encode(buf, session.stack);
            buf.writeUtf(session.plan.target);
            buf.writeVarInt(session.plan.duration);
            buf.writeLong(session.start);
            buf.writeVarInt(session.slot);
        }, buf -> new Session(ItemStack.STREAM_CODEC.decode(buf),
                new Plan(buf.readUtf(), buf.readVarInt(), 0), buf.readLong(), buf.readVarInt(), -1));

        public float progress(Player player, float partialTick) {
            long now = player.level().getGameTime();
            long origin = start;
            if (player.level().isClientSide) {
                var timing = CLIENT_TIMING.compute(player.getUUID(), (id, old) ->
                        old != null && old.serverStart() == start && old.slot() == slot
                                ? old : new ClientTiming(start, now, slot));
                origin = timing.localStart();
            }
            return Math.clamp((now - origin + partialTick) / plan.duration, 0f, 1f);
        }
    }

    private record ClientTiming(long serverStart, long localStart, int slot) {}
    private static final Map<UUID, ClientTiming> CLIENT_TIMING = new ConcurrentHashMap<>();

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EscapeFromBlockov.MODID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Session>> ACTIVE =
            TYPES.register("item_use", () -> AttachmentType.<Session>builder(() -> {
                throw new IllegalStateException("Read optional item uses through ItemUseApi.current");
            }).sync(Session.CODEC).build());

    public static void register(IEventBus bus) { TYPES.register(bus); }

    public static Session current(Player player) { return player.getExistingDataOrNull(ACTIVE); }

    public static boolean begin(ServerPlayer player, int slot, String requested) {
        if (player.isDeadOrDying() || player.isSpectator() || player.isUsingItem() || current(player) != null
                || slot < 0 || slot >= 36 && slot != Inventory.SLOT_OFFHAND) return false;
        Inventory inventory = player.getInventory();
        ItemStack stack = inventory.getItem(slot);
        if (!(stack.getItem() instanceof Action action) || player.getCooldowns().isOnCooldown(stack.getItem())) return false;
        Plan plan = action.prepare(player, stack, requested);
        if (plan == null) {
            player.displayClientMessage(Component.translatable("use.escapefromblockov.invalid"), true);
            return false;
        }
        player.setSprinting(false);
        action.animate(player, stack, true);
        player.setData(ACTIVE, new Session(stack, plan, player.level().getGameTime(), slot, inventory.selected));
        return true;
    }

    public static void cancel(ServerPlayer player) {
        Session active = player.removeData(ACTIVE);
        if (active != null && active.stack.getItem() instanceof Action action)
            action.animate(player, active.stack, false);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Session active = current(player);
        if (active == null) return;
        var inventory = player.getInventory();
        var stack = active.stack;
        if (player.isDeadOrDying() || player.isSpectator() || player.isSprinting() || player.isUsingItem()
                || inventory.selected != active.selected || inventory.getItem(active.slot) != stack
                || !(stack.getItem() instanceof Action action) || player.getCooldowns().isOnCooldown(stack.getItem())) {
            cancel(player);
            return;
        }
        if (active.progress(player, 0) < 1) return;
        var item = stack.getItem();
        cancel(player);
        if (action.finish(player, stack, active.plan)) {
            inventory.setChanged();
            if (active.plan.cooldown > 0) player.getCooldowns().addCooldown(item, active.plan.cooldown);
        } else {
            player.displayClientMessage(Component.translatable("use.escapefromblockov.invalid"), true);
        }
    }

    @SubscribeEvent(receiveCanceled = true)
    public static void onHit(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getAmount() > 0) {
            Session active = current(player);
            if (active != null && active.stack.getItem() instanceof Action action && action.interruptOnHit())
                cancel(player);
        }
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && current(player) != null) cancel(player);
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && current(player) != null) cancel(player);
    }
}
