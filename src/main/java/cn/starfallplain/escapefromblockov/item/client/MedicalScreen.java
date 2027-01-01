package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.StatusType;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import cn.starfallplain.escapefromblockov.health.client.HealthHudLayer;
import cn.starfallplain.escapefromblockov.item.api.ItemInspectApi;
import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import cn.starfallplain.escapefromblockov.item.medical.MedicalRequest;
import cn.starfallplain.escapefromblockov.ui.PixelUi;
import java.util.EnumSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class MedicalScreen extends Screen {
    private final InventoryScreen parent;
    private final int slot;
    private final MedicalItem item;
    private boolean choosing;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    // 一次左键拿取可以直接拖放，也可以松开后再点部位。只有首次拿取能触发拖放。
    private static Pickup pickup;
    private static boolean dragging;
    private static int consumedButton = -1;

    private record Pickup(AbstractContainerScreen<?> screen, Slot source, ItemStack stack) {}

    private MedicalScreen(InventoryScreen parent, Slot source, MedicalItem item) {
        super(source.getItem().getHoverName());
        this.parent = parent;
        this.slot = source.getSlotIndex();
        this.item = item;
    }

    @SubscribeEvent
    public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        int button = event.getButton();
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || !isInventory(screen) || button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack carried = screen.getMenu().getCarried();
        dragging = false;
        // The panel is outside the vanilla menu. Consume both halves of the click even
        // over gaps and ineligible parts, otherwise vanilla drops the cursor stack.
        if (carried.getItem() instanceof MedicalItem
                && HealthHudLayer.inInventoryPanel(screen, event.getMouseX(), event.getMouseY())) {
            event.setCanceled(true);
            consumedButton = button;
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !Screen.hasShiftDown()) {
                useAt(screen, event.getMouseX(), event.getMouseY());
            }
            return;
        }
        pickup = null;
        if (!carried.isEmpty() || Screen.hasShiftDown()) return;
        Slot source = screen.getSlotUnderMouse();
        if (source == null || source.container != mc.player.getInventory()
                || !(source.getItem().getItem() instanceof MedicalItem item)) return;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            pickup = new Pickup(screen, source, source.getItem().copy());
            dragging = true;
            return;
        }
        if (!(screen instanceof InventoryScreen inventory)) return;
        event.setCanceled(true);
        if (ItemUseApi.current(mc.player) != null) PacketDistributor.sendToServer(new MedicalRequest(-1, "", ""));
        else mc.setScreen(new MedicalScreen(inventory, source, item));
    }

    @SubscribeEvent
    public static void release(ScreenEvent.MouseButtonReleased.Pre event) {
        if (event.getButton() == consumedButton) {
            consumedButton = -1;
            event.setCanceled(true);
            return;
        }
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT || !dragging) return;
        dragging = false;
        if (pickup == null || event.getScreen() != pickup.screen()) return;
        var screen = pickup.screen();
        if (!(screen.getMenu().getCarried().getItem() instanceof MedicalItem)
                || !HealthHudLayer.inInventoryPanel(screen, event.getMouseX(), event.getMouseY())) return;
        event.setCanceled(true);
        if (!Screen.hasShiftDown()) useAt(screen, event.getMouseX(), event.getMouseY());
    }

    @SubscribeEvent
    public static void close(ScreenEvent.Closing event) {
        pickup = null;
        dragging = false;
        consumedButton = -1;
    }

    private static boolean isInventory(AbstractContainerScreen<?> screen) {
        return screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen;
    }

    private static int returnIndex(AbstractContainerScreen<?> screen) {
        var player = Minecraft.getInstance().player;
        if (player == null || pickup == null || pickup.screen() != screen
                || !screen.getMenu().slots.contains(pickup.source()) || pickup.source().container != player.getInventory()
                || !ItemStack.matches(pickup.stack(), screen.getMenu().getCarried())) return -1;
        var menu = player.inventoryMenu;
        int index = menu.findSlot(player.getInventory(), pickup.source().getSlotIndex()).orElse(-1);
        return index >= 0 && !menu.getSlot(index).hasItem() && menu.getSlot(index).mayPlace(pickup.stack()) ? index : -1;
    }

    private static EnumSet<BodyPart> targets(MedicalItem item, ItemStack stack) {
        var player = Minecraft.getInstance().player;
        var parts = EnumSet.noneOf(BodyPart.class);
        if (player == null || player.isDeadOrDying() || player.isUsingItem() || ItemUseApi.current(player) != null
                || player.getCooldowns().isOnCooldown(item)) return parts;
        var treatment = item.spec.treatment();
        int remaining = item.remaining(stack);
        if (treatment.systemic()) {
            if (HealthApi.preview(player, treatment, null, remaining).valid()) return EnumSet.allOf(BodyPart.class);
        } else {
            for (BodyPart part : BodyPart.all()) {
                if (HealthApi.preview(player, treatment, part, remaining).valid()) parts.add(part);
            }
        }
        return parts;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void highlight(ContainerScreenEvent.Render.Foreground event) {
        var screen = event.getContainerScreen();
        if (!isInventory(screen)) return;
        ItemStack stack = screen.getMenu().getCarried();
        if (!(stack.getItem() instanceof MedicalItem item)) return;
        boolean canReturn = returnIndex(screen) >= 0;
        var parts = canReturn ? targets(item, stack) : EnumSet.noneOf(BodyPart.class);
        var hovered = HealthHudLayer.partAt(screen, event.getMouseX(), event.getMouseY());
        String hint = !canReturn ? "store" : parts.isEmpty() ? "no_target"
                : hovered != null && !parts.contains(hovered) ? "invalid_target"
                : item.spec.treatment().systemic() ? "systemic" : "target";
        HealthHudLayer.renderTargets(event.getGuiGraphics(), screen, parts, hovered,
                Component.translatable("health.escapefromblockov.hud." + hint));
    }

    private static void useAt(AbstractContainerScreen<?> screen, double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gameMode == null) return;
        BodyPart target = HealthHudLayer.partAt(screen, x, y);
        int index = returnIndex(screen);
        ItemStack carried = screen.getMenu().getCarried();
        if (index < 0 || target == null || !(carried.getItem() instanceof MedicalItem item)
                || !targets(item, carried).contains(target)) return;
        // Put the stack back through the same vanilla menu that picked it up. Creative
        // syncs slot edits through its listener and has no server-side cursor stack.
        int sourceSlot = pickup.source().getSlotIndex();
        var menu = mc.player.inventoryMenu;
        if (screen instanceof CreativeModeInventoryScreen) {
            menu.clicked(index, 0, ClickType.PICKUP, mc.player);
            menu.broadcastChanges();
        } else {
            mc.gameMode.handleInventoryMouseClick(menu.containerId, index, 0, ClickType.PICKUP, mc.player);
        }
        if (!menu.getCarried().isEmpty() || !ItemStack.matches(menu.getSlot(index).getItem(), pickup.stack())) return;
        pickup = null;
        String requested = item.spec.treatment().systemic() ? "" : target.getId();
        PacketDistributor.sendToServer(new MedicalRequest(sourceSlot, item.spec.id(), requested));
        mc.setScreen(null);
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
        this.panelWidth = Math.min(236, Math.max(120, this.width - 8));
        int buttonWidth = Math.max(80, this.panelWidth - 20);
        if (!choosing) {
            this.panelHeight = Math.min(128, Math.max(88, this.height - 8));
            this.panelX = (this.width - this.panelWidth) / 2;
            this.panelY = (this.height - this.panelHeight) / 2;
            int x = this.panelX + 10;
            int y = this.panelY + 24;
            addRenderableWidget(Button.builder(label("use"), button -> {
                if (item.spec.treatment().systemic()) send("");
                else {
                    choosing = true;
                    rebuildWidgets();
                }
            }).bounds(x, y, buttonWidth, 20).build());
        } else {
            int partCount = BodyPart.all().length;
            int rowHeight = Math.max(12, Math.min(18, (this.height - 88) / partCount));
            int actionHeight = Math.max(16, rowHeight);
            int contentHeight = partCount * (rowHeight + 2) + 2 + actionHeight;
            this.panelHeight = Math.min(214, Math.max(150, contentHeight + 36));
            this.panelHeight = Math.min(this.panelHeight, Math.max(120, this.height - 8));
            this.panelX = (this.width - this.panelWidth) / 2;
            this.panelY = (this.height - this.panelHeight) / 2;
            int x = this.panelX + 10;
            int y = Math.max(this.panelY + 22, this.panelY + (this.panelHeight - contentHeight) / 2);
            for (BodyPart part : BodyPart.all()) {
                var preview = HealthApi.preview(player, item.spec.treatment(), part, item.remaining(stack));
                var text = Component.translatable(part.getTranslationKey()).append("  "
                        + (int) Math.ceil(HealthApi.getPartHp(player, part)) + "/"
                        + (int) Math.ceil(HealthApi.getPartMaxHp(player, part)));
                var info = Component.empty();
                if (HealthApi.isBlackedOut(player, part)) info.append(Component.translatable("health.escapefromblockov.status.damaged"));
                for (var type : StatusType.values()) {
                    if (HealthApi.hasStatus(player, part, type)) info.append(" ").append(Component.translatable(type.getTranslationKey()));
                }
                if (preview.valid()) {
                    if (item.spec.treatment().repair() > 0) {
                        float loss = Math.min(item.spec.treatment().maxHpPenalty(), HealthApi.getPartMaxHp(player, part) - 1);
                        text.append(Component.translatable("inspect.escapefromblockov.surgery_preview",
                                (int) preview.restored(), (int) Math.ceil(loss)));
                    } else {
                        text.append("   +" + (int) Math.ceil(preview.restored()) + " HP");
                    }
                    text.append("   −" + preview.cost());
                }
                else info.append(" ").append(label("unavailable"));
                var button = Button.builder(text, b -> send(part.getId()))
                        .bounds(x, y, buttonWidth, rowHeight).build();
                button.active = preview.valid();
                if (!info.getString().isBlank()) button.setTooltip(Tooltip.create(info));
                addRenderableWidget(button);
                y += rowHeight + 2;
            }
            int halfWidth = Math.max(40, (buttonWidth - 4) / 2);
            addRenderableWidget(Button.builder(label("auto"), b -> send(""))
                    .bounds(x, y, halfWidth, actionHeight).build());
            x += halfWidth + 4;
            addRenderableWidget(Button.builder(label("cancel"), b -> onClose())
                    .bounds(x, y, Math.max(40, buttonWidth - halfWidth - 4), actionHeight).build());
            return;
        }
        addRenderableWidget(Button.builder(label("cancel"), b -> onClose())
                .bounds(this.panelX + 10, this.panelY + 46, buttonWidth, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, choosing ? label("select") : title,
                this.width / 2, this.panelY + 9, 0xFFFFFF);
        if (!choosing && minecraft.player != null) {
            var stack = minecraft.player.getInventory().getItem(slot);
            int y = this.panelY + 70;
            for (var line : ItemInspectApi.inspect(stack, minecraft.player).lines()) {
                if (y > this.panelY + this.panelHeight - 10) break;
                graphics.drawCenteredString(font, line, this.width / 2, y, 0xFFFFFF);
                y += 10;
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        PixelUi.panel(graphics, this.panelX, this.panelY, this.panelWidth, this.panelHeight);
        graphics.fill(this.panelX + 8, this.panelY + 20,
                this.panelX + this.panelWidth - 8, this.panelY + 21, PixelUi.BORDER);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
