package cn.starfallplain.escapefromblockov.item.medical;

import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.StatusType;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import cn.starfallplain.escapefromblockov.health.api.Treatment;
import cn.starfallplain.escapefromblockov.item.api.ItemInspectApi;
import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import cn.starfallplain.escapefromblockov.item.client.MedicalRenderer;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class MedicalItem extends Item implements ItemUseApi.Action, ItemInspectApi.Provider, GeoItem {
    private static final String SYSTEMIC = "systemic";
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    public final MedicalCatalog spec;

    public MedicalItem(MedicalCatalog spec) {
        super(new Properties().durability(spec.capacity()).setNoRepair());
        this.spec = spec;
        GeoItem.registerSyncedAnimatable(this);
    }

    public int remaining(ItemStack stack) {
        return Math.max(0, spec.capacity() - stack.getDamageValue());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND;
            if (!ItemUseApi.begin(server, slot, "")) return InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public ItemUseApi.Plan prepare(ServerPlayer player, ItemStack stack, String requested) {
        BodyPart target = BodyPart.byId(requested);
        if (target == null && !requested.isEmpty()) return null;
        var result = HealthApi.preview(player, spec.treatment(), target, remaining(stack));
        if (!result.valid()) return null;
        return new ItemUseApi.Plan(result.part() == null ? SYSTEMIC : result.part().getId(),
                spec.ticks(), MedicalCatalog.COOLDOWN);
    }

    @Override
    public boolean finish(ServerPlayer player, ItemStack stack, ItemUseApi.Plan plan) {
        int available = remaining(stack);
        var result = HealthApi.treat(player, spec.treatment(), BodyPart.byId(plan.target()), available, spec.id());
        if (!result.valid()) return false;
        if (!player.getAbilities().instabuild) {
            if (result.cost() >= available) stack.shrink(1);
            else stack.setDamageValue(stack.getDamageValue() + result.cost());
        }
        return true;
    }

    @Override
    public boolean interruptOnHit() { return spec.treatment().repair() > 0; }

    private static Component line(String key, Object... args) {
        return Component.translatable("inspect.escapefromblockov." + key, args).withStyle(ChatFormatting.GRAY);
    }

    @Override
    public List<Component> details(ItemStack stack, Player viewer) {
        var lines = new ArrayList<Component>();
        Treatment treatment = spec.treatment();
        String category = switch (spec.model()) {
            case "injector" -> "inject";
            case "wrap" -> "bandage";
            case "strap" -> "tourniquet";
            case "pouch" -> "kit";
            case "surgery" -> "surgery";
            case "splint" -> "splint";
            case "blister" -> "tablets";
            case "salve" -> "salve";
            default -> "bleed";
        };
        lines.add(line(category));
        lines.add(line("market", spec.grid(), String.format(Locale.ROOT, "%.2f", spec.weight()),
                spec.price(), spec.pricePerSlot()));
        lines.add(line("trade", spec.traderBuy(), spec.unlockLevel()));
        lines.add(line(treatment.heal() > 0 ? "points" : "uses", remaining(stack), spec.capacity(),
                spec.ticks() / 20f, MedicalCatalog.COOLDOWN / 20f));
        if (treatment.heal() > 0) lines.add(line("heal", treatment.heal()));
        if (treatment.repair() > 0) lines.add(line("repair", treatment.repair(), treatment.maxHpPenalty()));
        for (StatusType type : StatusType.values()) {
            Integer cost = treatment.fees().get(type);
            if (cost != null) lines.add(line(cost == 0 ? "clear" : "cost", Component.translatable(type.getTranslationKey()), cost));
        }
        for (var dose : treatment.doses()) {
            String amount = switch (dose.effect()) {
                case PAIN_RELIEF, CLOTTING -> "";
                case REGEN -> " +" + dose.strength() + " HP/s";
                case FATIGUE, SLOWNESS -> " −" + dose.strength() + "%";
                default -> " +" + dose.strength() + "%";
            };
            var text = Component.translatable(dose.effect().key()).append(amount + " · " + dose.ticks() / 20 + "s");
            if (dose.delay() > 0) text.append(Component.translatable("inspect.escapefromblockov.delay", dose.delay() / 20));
            lines.add(text.withStyle(switch (dose.effect()) {
                case FATIGUE, SLOWNESS -> ChatFormatting.RED;
                default -> ChatFormatting.GREEN;
            }));
        }
        if (viewer != null && !treatment.systemic()) {
            var preview = HealthApi.preview(viewer, treatment, null, remaining(stack));
            if (preview.valid()) lines.add(line("preview", Component.translatable(preview.part().getTranslationKey()), preview.cost()));
        }
        lines.add(line(treatment.systemic() ? "direct" : "controls"));
        return lines;
    }

    @Override
    public void animate(ServerPlayer player, ItemStack stack, boolean start) {
        if (start) triggerAnim(player, GeoItem.getOrAssignId(stack, player.serverLevel()), "medical", "use");
        else stopTriggeredAnim(player, GeoItem.getId(stack), "medical", "use");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "medical", 0, state -> PlayState.STOP)
                .setAnimationSpeed(40.0 / spec.ticks()).triggerableAnim("use", RawAnimation.begin().thenPlay("use")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new MedicalRenderer.Provider());
    }
}
