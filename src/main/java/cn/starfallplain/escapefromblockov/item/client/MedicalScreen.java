package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.StatusType;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import cn.starfallplain.escapefromblockov.item.api.ItemInspectApi;
import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import cn.starfallplain.escapefromblockov.item.medical.MedicalRequest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class MedicalScreen extends Screen {
    private final InventoryScreen parent;
    private final int slot;
    private final MedicalItem item;
    private boolean choosing;

    private MedicalScreen(InventoryScreen parent, Slot source, MedicalItem item) {
        super(source.getItem().getHoverName());
        this.parent = parent;
        this.slot = source.getSlotIndex();
        this.item = item;
    }

    @SubscribeEvent
    public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen screen) || event.getButton() != GLFW.GLFW_MOUSE_BUTTON_RIGHT
                || !screen.getMenu().getCarried().isEmpty() || Screen.hasShiftDown()) return;
        Slot source = screen.getSlotUnderMouse();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || source == null || source.container != mc.player.getInventory()
                || !(source.getItem().getItem() instanceof MedicalItem item)) return;
        event.setCanceled(true);
        if (ItemUseApi.current(mc.player) != null) PacketDistributor.sendToServer(new MedicalRequest(-1, "", ""));
        else mc.setScreen(new MedicalScreen(screen, source, item));
    }

    private Component label(String key) {
        return Component.translatable("inspect.escapefromblockov." + key);
    }

    private void send(String part) {
        PacketDistributor.sendToServer(new MedicalRequest(slot, item.spec.id(), part));
        minecraft.setScreen(null);
    }

    @Override
    protected void init() {
        var player = minecraft.player;
        if (player == null) return;
        ItemStack stack = player.getInventory().getItem(slot);
        int x = width / 2 - 108;
        int y = height / 2 - (choosing ? 80 : 21);
        if (!choosing) {
            addRenderableWidget(Button.builder(label("use"), button -> {
                if (item.spec.treatment().systemic()) send("");
                else {
                    choosing = true;
                    rebuildWidgets();
                }
            }).bounds(x, y, 216, 20).build());
            y += 22;
        } else {
            for (BodyPart part : BodyPart.all()) {
                var preview = HealthApi.preview(player, item.spec.treatment(), part, item.remaining(stack));
                var text = Component.translatable(part.getTranslationKey()).append("  "
                        + (int) Math.ceil(HealthApi.getPartHp(player, part)) + "/" + (int) part.getMaxHp());
                var info = Component.empty();
                if (HealthApi.isBlackedOut(player, part)) info.append(Component.translatable("health.escapefromblockov.status.damaged"));
                for (var type : StatusType.values()) {
                    if (HealthApi.hasStatus(player, part, type)) info.append(" ").append(Component.translatable(type.getTranslationKey()));
                }
                if (preview.valid()) text.append("   +" + (int) Math.ceil(preview.restored()) + " HP   −" + preview.cost());
                else info.append(" ").append(label("unavailable"));
                var button = Button.builder(text, b -> send(part.getId())).bounds(x, y, 216, 18).build();
                button.active = preview.valid();
                if (!info.getString().isBlank()) button.setTooltip(Tooltip.create(info));
                addRenderableWidget(button);
                y += 20;
            }
            addRenderableWidget(Button.builder(label("auto"), b -> send("")).bounds(x, y, 106, 20).build());
            x += 110;
        }
        addRenderableWidget(Button.builder(label("cancel"), b -> onClose()).bounds(x, y, choosing ? 106 : 216, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, choosing ? label("select") : title, width / 2, height / 2 - (choosing ? 96 : 40), 0xFFFFFF);
        if (!choosing && minecraft.player != null) {
            var stack = minecraft.player.getInventory().getItem(slot);
            int y = height / 2 + 30;
            for (var line : ItemInspectApi.inspect(stack, minecraft.player).lines()) {
                if (y > height - 10) break;
                graphics.drawCenteredString(font, line, width / 2, y, 0xFFFFFF);
                y += 10;
            }
        }
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
