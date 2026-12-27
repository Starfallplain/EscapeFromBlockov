package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.client.InventoryHealthPanel;
import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
import cn.starfallplain.escapefromblockov.ui.PixelUi;
import cn.starfallplain.escapefromblockov.ui.SlotPositionAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;

/**
 * Full-screen EFT-style equipment page for the real vanilla inventory menu.
 *
 * <p>The class still extends {@link InventoryScreen}. Every armour, crafting, main-inventory
 * and hotbar slot is only moved with {@link SlotPositionAccessor}; menu indexes, click
 * handling, shift-click, drag placement and the medical drag target flow are unchanged.</p>
 */
public final class TacticalInventoryScreen extends InventoryScreen implements InventoryHealthPanel {
    private static final int MARGIN = 4;
    private static final int PANEL_GAP = 3;
    private static final int CONTAINER_HEADER = 14;
    private static final int CONTAINER_CELL = 18;
    private static final int EQUIPMENT_SLOT = 20;
    private static final int HOTBAR_SLOT = 20;
    private static final int HOTBAR_GAP = 2;

    private static final EquipmentSpec[] EQUIPMENT = {
            new EquipmentSpec("耳机", "EARPIECE", 1, Glyph.EARPIECE),
            new EquipmentSpec("头", "HEAD", 5, Glyph.HEAD),
            new EquipmentSpec("面", "FACE", 2, Glyph.FACE),
            new EquipmentSpec("护甲", "ARMOR", 6, Glyph.ARMOR),
            new EquipmentSpec("眼", "EYES", 0, Glyph.EYES),
            new EquipmentSpec("腰带", "BELT", 3, Glyph.BELT),
            new EquipmentSpec("主武器", "PRIMARY", 4, Glyph.PRIMARY),
            new EquipmentSpec("副武器", "SECONDARY", 45, Glyph.SECONDARY),
            new EquipmentSpec("枪套", "HOLSTER", 7, Glyph.HOLSTER),
            new EquipmentSpec("刀鞘", "SHEATH", 8, Glyph.SHEATH)
    };

    private static final TacticalContainerLayout.Kind[] CONTAINER_ORDER = {
            TacticalContainerLayout.Kind.CHEST_RIG,
            TacticalContainerLayout.Kind.POCKETS,
            TacticalContainerLayout.Kind.BACKPACK,
            TacticalContainerLayout.Kind.SPECIAL
    };

    private static final TabSpec[] NAVIGATION = {
            new TabSpec("总览", "OVERVIEW"),
            new TabSpec("装备", "GEAR"),
            new TabSpec("健康", "HEALTH"),
            new TabSpec("技能", "SKILLS"),
            new TabSpec("地图", "MAP"),
            new TabSpec("任务", "TASKS"),
            new TabSpec("成就", "ACHIEVEMENTS")
    };

    @Nullable
    private InventoryLayout activeLayout;

    public TacticalInventoryScreen(LocalPlayer player) {
        super(player);
    }

    /**
     * Deliberately bypasses the inventory recipe-book initializer: its widget and parchment
     * background are not part of the equipment page. The component stays at its safe default.
     */
    @Override
    protected void init() {
        this.imageWidth = this.width;
        this.imageHeight = this.height;
        this.titleLabelX = 0;
        this.titleLabelY = 0;
        this.inventoryLabelX = 0;
        this.inventoryLabelY = 0;
        this.leftPos = 0;
        this.topPos = 0;
        this.activeLayout = null;
    }

    /** The EFT backdrop replaces both the vanilla recipe background and the player preview. */
    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {}

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    /** Prevents the uninitialised recipe-book component from ticking behind the custom page. */
    @Override
    public void containerTick() {}

    /**
     * Paints the page before vanilla slot items are rendered. This is also the only place where
     * the dynamic container snapshot is read and where real slots are repositioned.
     */
    void renderTacticalBackground(GuiGraphics graphics, int mouseX, int mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator()) return;

        this.imageWidth = this.width;
        this.imageHeight = this.height;
        this.leftPos = 0;
        this.topPos = 0;

        TacticalContainerLayout.Snapshot snapshot = TacticalContainerLayout.snapshot(player);
        InventoryLayout layout = buildLayout(snapshot);
        this.activeLayout = layout;
        positionSlots(layout);

        PixelUi.screenBackdrop(graphics, this.width, this.height);
        drawNavigation(graphics, layout);
        drawCharacterStage(graphics, layout);
        drawEquipmentColumn(graphics, layout, mouseX, mouseY);

        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics,
                layout.character().x(), layout.character().y(),
                layout.character().right(), layout.character().bottom(),
                layout.characterScale(), 0.0625F, mouseX, mouseY, player);

        for (ContainerPlacement container : layout.containers()) {
            drawContainer(graphics, container, mouseX, mouseY);
        }
        drawHotbar(graphics, layout, mouseX, mouseY);
    }

    /** Foreground layer: hover accents stay below the vanilla cursor stack and tooltip. */
    void renderTacticalForeground(GuiGraphics graphics, int mouseX, int mouseY) {
        InventoryLayout layout = this.activeLayout;
        if (layout == null || Minecraft.getInstance().player == null) return;

        for (EquipmentPlacement equipment : layout.equipment()) {
            Rect visual = equipment.visual();
            int offset = (EQUIPMENT_SLOT - 16) / 2;
            if (inside(mouseX, mouseY, visual.x() + offset, visual.y() + offset, 16, 16)) {
                graphics.renderOutline(visual.x() - 1, visual.y() - 1,
                        visual.width() + 2, visual.height() + 2, PixelUi.ACCENT);
                break;
            }
        }
        for (ContainerPlacement container : layout.containers()) {
            Rect hovered = container.cellAt(mouseX, mouseY);
            if (hovered != null) {
                graphics.renderOutline(hovered.x(), hovered.y(),
                        hovered.width(), hovered.height(), PixelUi.ACCENT);
                return;
            }
        }
        for (HotbarPlacement hotbar : layout.hotbar()) {
            Rect visual = hotbar.visual();
            int offset = (visual.width() - 16) / 2;
            if (inside(mouseX, mouseY, visual.x() + offset, visual.y() + offset, 16, 16)) {
                graphics.renderOutline(hotbar.visual().x(), hotbar.visual().y(),
                        hotbar.visual().width(), hotbar.visual().height(), PixelUi.ACCENT);
                return;
            }
        }
    }

    private InventoryLayout buildLayout(TacticalContainerLayout.Snapshot snapshot) {
        int navHeight = Math.min(24, Math.max(19, this.height / 10));
        int hotbarHeight = Math.min(32, Math.max(27, this.height / 8));
        int hotbarY = this.height - hotbarHeight;
        int contentTop = navHeight + MARGIN;
        int contentBottom = hotbarY - MARGIN;
        int contentHeight = Math.max(1, contentBottom - contentTop);

        int rightMinimum = 124;
        int leftMinimum = Math.min(150, Math.max(116, this.width - rightMinimum));
        int leftWidth = Math.max(leftMinimum, Math.round(this.width * 0.41F));
        leftWidth = Math.min(leftWidth, Math.min(214, this.width - rightMinimum));
        leftWidth = Math.max(1, leftWidth);

        Rect equipmentSurface = new Rect(MARGIN, contentTop, leftWidth - MARGIN, contentHeight);
        int centerX = equipmentSurface.x() + equipmentSurface.width() / 2;
        int rowStep = Math.min(33, Math.max(25, (contentHeight - 4) / 5));
        int stackHeight = rowStep * 4 + EQUIPMENT_SLOT + 11;
        int equipmentTop = equipmentSurface.y() + Math.max(3, (contentHeight - stackHeight) / 2);
        int leftX = Math.max(6, centerX - 69);
        int rightX = Math.min(equipmentSurface.right() - EQUIPMENT_SLOT - 5,
                centerX + 48);

        List<EquipmentPlacement> equipment = new ArrayList<>(EQUIPMENT.length);
        for (int i = 0; i < EQUIPMENT.length; i++) {
            boolean rightColumn = i >= 5;
            int row = rightColumn ? i - 5 : i;
            Rect visual = new Rect(rightColumn ? rightX : leftX,
                    equipmentTop + row * rowStep, EQUIPMENT_SLOT, EQUIPMENT_SLOT);
            equipment.add(new EquipmentPlacement(EQUIPMENT[i], visual, i));
        }

        int characterX = Math.max(leftX + EQUIPMENT_SLOT + 7, centerX - 39);
        int characterRight = Math.min(rightX - 7, centerX + 39);
        Rect character = new Rect(characterX, equipmentSurface.y() + 3,
                Math.max(1, characterRight - characterX), Math.max(1, contentHeight - 6));
        Rect healthRegion = new Rect(centerX - 43, equipmentSurface.y(),
                Math.min(86, equipmentSurface.width() - 4), contentHeight);

        int containerX = equipmentSurface.right() + PANEL_GAP;
        int containerWidth = Math.max(1, this.width - containerX - MARGIN);
        int leftColumnWidth = Math.max(96, Math.round(containerWidth * 0.60F));
        leftColumnWidth = Math.min(leftColumnWidth, containerWidth - 70 - PANEL_GAP);
        int rightColumnWidth = Math.max(60, containerWidth - leftColumnWidth - PANEL_GAP);
        int topHeight = Math.max(54, Math.round(contentHeight * 0.42F));
        int bottomHeight = Math.max(70, contentHeight - topHeight - PANEL_GAP);

        Rect[] panels = {
                new Rect(containerX, contentTop, leftColumnWidth, topHeight),
                new Rect(containerX + leftColumnWidth + PANEL_GAP, contentTop,
                        rightColumnWidth, topHeight),
                new Rect(containerX, contentTop + topHeight + PANEL_GAP,
                        leftColumnWidth, bottomHeight),
                new Rect(containerX + leftColumnWidth + PANEL_GAP,
                        contentTop + topHeight + PANEL_GAP, rightColumnWidth, bottomHeight)
        };

        List<PanelShape> shapes = new ArrayList<>(CONTAINER_ORDER.length);
        int[] visibleCapacities = new int[CONTAINER_ORDER.length];
        for (int i = 0; i < CONTAINER_ORDER.length; i++) {
            TacticalContainerLayout.Layout containerLayout = snapshot.get(CONTAINER_ORDER[i]);
            PanelShape shape = panelShape(panels[i], containerLayout);
            shapes.add(shape);
            visibleCapacities[i] = Math.min(containerLayout.slots(),
                    shape.columns() * shape.rows());
        }

        int[] allotted = allocateVisibleSlots(visibleCapacities, 27);
        List<ContainerPlacement> containers = new ArrayList<>(CONTAINER_ORDER.length);
        int nextMainSlot = 9;
        for (int i = 0; i < CONTAINER_ORDER.length; i++) {
            PanelShape shape = shapes.get(i);
            TacticalContainerLayout.Layout containerLayout = snapshot.get(CONTAINER_ORDER[i]);
            int usable = Math.min(allotted[i],
                    Math.min(containerLayout.slots(), visibleCapacities[i]));
            containers.add(new ContainerPlacement(CONTAINER_ORDER[i], containerLayout, shape,
                    nextMainSlot, usable));
            nextMainSlot += usable;
        }

        int hotbarWidth = Math.min(HOTBAR_SLOT,
                Math.max(16, (this.width - 36 - HOTBAR_GAP * 8) / 9));
        int hotbarTotal = hotbarWidth * 9 + HOTBAR_GAP * 8;
        int hotbarX = Math.max(16, (this.width - hotbarTotal) / 2);
        int hotbarSlotY = hotbarY + (hotbarHeight - hotbarWidth) / 2 + 1;
        List<HotbarPlacement> hotbar = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            Rect visual = new Rect(hotbarX + i * (hotbarWidth + HOTBAR_GAP),
                    hotbarSlotY, hotbarWidth, hotbarWidth);
            hotbar.add(new HotbarPlacement(visual, 36 + i, i));
        }

        int characterScale = (int) Math.max(38.0F, Math.min(64.0F, contentHeight * 0.31F));
        return new InventoryLayout(navHeight, hotbarY, hotbarHeight, equipmentSurface,
                character, healthRegion, characterScale, List.copyOf(equipment),
                List.copyOf(containers), List.copyOf(hotbar));
    }

    private PanelShape panelShape(Rect panel, TacticalContainerLayout.Layout layout) {
        int availableWidth = Math.max(1, panel.width() - 8);
        int availableHeight = Math.max(1, panel.height() - CONTAINER_HEADER - 5);
        int columns = Math.min(layout.columns(), Math.max(1, availableWidth / CONTAINER_CELL));
        int rows = Math.min(layout.rows(), Math.max(1, availableHeight / CONTAINER_CELL));
        int gridWidth = columns * CONTAINER_CELL;
        int gridHeight = rows * CONTAINER_CELL;
        int gridX = panel.x() + (panel.width() - gridWidth) / 2;
        int gridY = panel.y() + CONTAINER_HEADER
                + Math.max(1, (availableHeight - gridHeight) / 2);
        return new PanelShape(panel, gridX, gridY, columns, rows);
    }

    /** Proportional allocation with one guaranteed visible cell per non-empty container. */
    private static int[] allocateVisibleSlots(int[] capacities, int availableSlots) {
        int[] result = new int[capacities.length];
        int nonEmpty = 0;
        int capacitySum = 0;
        for (int capacity : capacities) {
            if (capacity > 0) nonEmpty++;
            capacitySum += Math.max(0, capacity);
        }
        if (nonEmpty == 0 || availableSlots <= 0) return result;
        if (availableSlots <= nonEmpty) {
            int remaining = availableSlots;
            for (int i = 0; i < capacities.length && remaining > 0; i++) {
                if (capacities[i] > 0) {
                    result[i] = 1;
                    remaining--;
                }
            }
            return result;
        }
        if (availableSlots >= capacitySum) {
            for (int i = 0; i < capacities.length; i++) {
                result[i] = Math.max(0, capacities[i]);
            }
            return result;
        }

        int remaining = availableSlots - nonEmpty;
        int residualCapacity = capacitySum - nonEmpty;
        double[] fractions = new double[capacities.length];
        for (int i = 0; i < capacities.length; i++) {
            if (capacities[i] <= 0) continue;
            result[i] = 1;
            double exact = remaining * (double) (capacities[i] - 1) / residualCapacity;
            int extra = (int) Math.floor(exact);
            result[i] += extra;
            remaining -= extra;
            fractions[i] = exact - extra;
        }
        while (remaining > 0) {
            int best = -1;
            for (int i = 0; i < capacities.length; i++) {
                if (result[i] >= capacities[i]) continue;
                if (best < 0 || fractions[i] > fractions[best]) best = i;
            }
            if (best < 0) break;
            result[best]++;
            fractions[best] = -1.0;
            remaining--;
        }
        return result;
    }

    private void positionSlots(InventoryLayout layout) {
        for (EquipmentPlacement equipment : layout.equipment()) {
            Slot slot = menu.getSlot(equipment.spec().menuIndex());
            placeSlot(slot, equipment.visual().x() + 2, equipment.visual().y() + 2);
        }
        for (ContainerPlacement container : layout.containers()) {
            PanelShape shape = container.shape();
            for (int index = 0; index < container.usable(); index++) {
                int slotIndex = container.firstSlot() + index;
                if (slotIndex >= menu.slots.size()) break;
                int column = index % shape.columns();
                int row = index / shape.columns();
                if (row >= shape.rows()) break;
                int x = shape.gridX() + column * CONTAINER_CELL + 1;
                int y = shape.gridY() + row * CONTAINER_CELL + 1;
                placeSlot(menu.getSlot(slotIndex), x, y);
            }
        }
        for (HotbarPlacement hotbar : layout.hotbar()) {
            int offset = (HOTBAR_SLOT - 16) / 2;
            placeSlot(menu.getSlot(hotbar.menuIndex()), hotbar.visual().x() + offset,
                    hotbar.visual().y() + offset);
        }
        // Extreme snapshots can have fewer visible cells than the 27 real main slots.
        // Keep any remaining real slots off-screen instead of overlapping live controls.
        int mapped = 9 + layout.containers().stream().mapToInt(ContainerPlacement::usable).sum();
        for (int slotIndex = mapped; slotIndex < 36; slotIndex++) {
            placeSlot(menu.getSlot(slotIndex), -10_000 - slotIndex, -10_000);
        }
    }

    private static void placeSlot(Slot slot, int absoluteX, int absoluteY) {
        if (slot instanceof SlotPositionAccessor accessor) {
            accessor.efb$setX(absoluteX);
            accessor.efb$setY(absoluteY);
        }
    }

    private void drawNavigation(GuiGraphics graphics, InventoryLayout layout) {
        Font font = Minecraft.getInstance().font;
        int gap = 2;
        int left = 8;
        int right = this.width - 8;
        int tabWidth = Math.max(24, (right - left - gap * (NAVIGATION.length - 1))
                / NAVIGATION.length);
        int height = layout.navHeight() - 3;
        for (int i = 0; i < NAVIGATION.length; i++) {
            int x = left + i * (tabWidth + gap);
            boolean active = i == 1;
            PixelUi.slantedTab(graphics, x, 1, tabWidth, height, active, false);
            String label = localized(NAVIGATION[i].zh(), NAVIGATION[i].en());
            int textWidth = font.width(label);
            if (textWidth > tabWidth - 4) {
                label = localized("装备", "GEAR");
                textWidth = font.width(label);
            }
            graphics.drawString(font, label, x + (tabWidth - textWidth) / 2,
                    4, active ? PixelUi.PANEL_DEEP : PixelUi.TEXT, false);
        }
        graphics.fill(0, layout.navHeight() - 1, this.width, layout.navHeight(),
                PixelUi.BORDER_DARK);
        graphics.fill(8, layout.navHeight() - 2, this.width - 8, layout.navHeight(),
                PixelUi.ACCENT_DARK);
    }

    private void drawCharacterStage(GuiGraphics graphics, InventoryLayout layout) {
        Rect panel = layout.equipmentSurface();
        PixelUi.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
        PixelUi.equipmentSurface(graphics, panel.x() + 1, panel.y() + 1,
                panel.width() - 2, panel.height() - 2);

        Rect character = layout.character();
        graphics.fillGradient(character.x(), character.y(), character.right(), character.bottom(),
                0x301B3440, 0x08060B0F);
        int centerX = character.x() + character.width() / 2;
        for (int y = character.y() + 4; y < character.bottom(); y += 6) {
            graphics.fill(centerX, y, centerX + 1, Math.min(y + 3, character.bottom()),
                    0x223D5661);
        }
        int floorY = character.y() + character.height() * 86 / 100;
        graphics.fill(character.x() + 3, floorY, character.right() - 3, floorY + 1,
                0x4452636B);
        graphics.fill(character.x() + 7, floorY + 1, character.right() - 7, floorY + 2,
                0x221D2D34);
        drawCornerBrackets(graphics, character, PixelUi.BORDER, 6);
        graphics.drawString(Minecraft.getInstance().font,
                localized("角色", "OPERATOR"), panel.x() + 6, panel.y() + 4,
                PixelUi.TEXT_DIM, false);
    }

    private void drawEquipmentColumn(GuiGraphics graphics, InventoryLayout layout,
                                     int mouseX, int mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        for (EquipmentPlacement placement : layout.equipment()) {
            Rect visual = placement.visual();
            int offset = (EQUIPMENT_SLOT - 16) / 2;
            boolean hovered = inside(mouseX, mouseY, visual.x() + offset, visual.y() + offset,
                    16, 16);
            Slot slot = menu.getSlot(placement.spec().menuIndex());
            PixelUi.tacticalSlot(graphics, visual.x(), visual.y(), visual.width(), visual.height(),
                    !slot.getItem().isEmpty(), hovered);
            if (slot.getItem().isEmpty()) {
                drawGlyph(graphics, placement.spec().glyph(), visual.x(), visual.y(),
                        hovered ? PixelUi.TEXT : PixelUi.BORDER);
            }
            String label = localized(placement.spec().zh(), placement.spec().en());
            graphics.drawCenteredString(font, label, visual.x() + visual.width() / 2,
                    visual.y() + visual.height() + 2,
                    hovered ? PixelUi.TEXT : PixelUi.TEXT_DIM);
        }
    }

    private void drawContainer(GuiGraphics graphics, ContainerPlacement container,
                               int mouseX, int mouseY) {
        PanelShape shape = container.shape();
        Rect panel = shape.panel();
        PixelUi.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
        PixelUi.headerStrip(graphics, panel.x() + 1, panel.y() + 1, panel.width() - 2,
                CONTAINER_HEADER);

        Font font = Minecraft.getInstance().font;
        String title = containerTitle(container.kind());
        graphics.drawString(font, title, panel.x() + 5, panel.y() + 3, PixelUi.TEXT, true);
        String meta = container.usable() + "/" + container.layout().slots() + " "
                + container.layout().columns() + ":" + container.layout().rows();
        PixelUi.drawTinyRight(graphics, meta, panel.right() - 5, panel.y() + 5,
                container.usable() > 0 ? PixelUi.ACCENT : PixelUi.TEXT_FAINT);

        int visibleCells = shape.columns() * shape.rows();
        for (int index = 0; index < visibleCells; index++) {
            int column = index % shape.columns();
            int row = index / shape.columns();
            int x = shape.gridX() + column * CONTAINER_CELL;
            int y = shape.gridY() + row * CONTAINER_CELL;
            boolean mapped = index < container.usable();
            boolean backed = index < container.layout().slots();
            if (mapped && backed) {
                Slot slot = menu.getSlot(container.firstSlot() + index);
                boolean hovered = inside(mouseX, mouseY, x + 1, y + 1, 16, 16);
                boolean occupied = !slot.getItem().isEmpty();
                PixelUi.tacticalSlot(graphics, x, y, CONTAINER_CELL, CONTAINER_CELL,
                        occupied, hovered);
            } else {
                drawLockedCell(graphics, x, y, CONTAINER_CELL, backed);
            }
        }
    }

    private void drawHotbar(GuiGraphics graphics, InventoryLayout layout,
                            int mouseX, int mouseY) {
        PixelUi.panel(graphics, 0, layout.hotbarY(), this.width, layout.hotbarHeight());
        PixelUi.headerStrip(graphics, 1, layout.hotbarY() + 1, this.width - 2,
                layout.hotbarHeight() - 2);
        Font font = Minecraft.getInstance().font;
        graphics.drawString(font, localized("快捷栏", "QUICKBAR"), 7,
                layout.hotbarY() + 4, PixelUi.TEXT, true);
        PixelUi.drawTinyRight(graphics, "9/9", this.width - 7, layout.hotbarY() + 6,
                PixelUi.ACCENT);

        for (HotbarPlacement placement : layout.hotbar()) {
            Rect visual = placement.visual();
            Slot slot = menu.getSlot(placement.menuIndex());
            int offset = (visual.width() - 16) / 2;
            boolean hovered = inside(mouseX, mouseY, visual.x() + offset,
                    visual.y() + offset, 16, 16);
            PixelUi.tacticalSlot(graphics, visual.x(), visual.y(), visual.width(),
                    visual.height(), !slot.getItem().isEmpty(), hovered);
        }
    }

    private static void drawLockedCell(GuiGraphics graphics, int x, int y, int cell,
                                       boolean backed) {
        graphics.fill(x, y, x + cell, y + cell, PixelUi.BORDER_DARK);
        graphics.fill(x + 1, y + 1, x + cell - 1, y + cell - 1, PixelUi.PANEL_DEEP);
        if (backed) {
            graphics.fill(x + cell / 2 - 2, y + cell / 2, x + cell / 2 + 2,
                    y + cell / 2 + 1, PixelUi.BORDER);
        } else {
            graphics.fill(x + 4, y + cell - 5, x + cell - 4, y + cell - 4,
                    PixelUi.BORDER_DARK);
        }
    }

    private static void drawGlyph(GuiGraphics graphics, Glyph glyph, int x, int y, int color) {
        switch (glyph) {
            case EARPIECE -> {
                graphics.fill(x + 4, y + 5, x + 8, y + 14, color);
                graphics.fill(x + 7, y + 3, x + 15, y + 7, color);
                graphics.fill(x + 13, y + 6, x + 17, y + 14, color);
            }
            case HEAD -> {
                graphics.fill(x + 5, y + 4, x + 15, y + 7, color);
                graphics.fill(x + 3, y + 7, x + 6, y + 15, color);
                graphics.fill(x + 14, y + 7, x + 17, y + 15, color);
                graphics.fill(x + 7, y + 9, x + 13, y + 15, color);
                graphics.fill(x + 8, y + 11, x + 12, y + 14, PixelUi.PANEL_DEEP);
            }
            case FACE -> {
                graphics.fill(x + 4, y + 5, x + 16, y + 15, color);
                graphics.fill(x + 6, y + 8, x + 9, y + 10, PixelUi.PANEL_DEEP);
                graphics.fill(x + 11, y + 8, x + 14, y + 10, PixelUi.PANEL_DEEP);
                graphics.fill(x + 8, y + 12, x + 12, y + 13, PixelUi.PANEL_DEEP);
            }
            case ARMOR -> {
                graphics.fill(x + 4, y + 4, x + 8, y + 17, color);
                graphics.fill(x + 13, y + 4, x + 17, y + 17, color);
                graphics.fill(x + 7, y + 5, x + 14, y + 17, color);
                graphics.fill(x + 9, y + 7, x + 12, y + 14, PixelUi.PANEL_DEEP);
            }
            case EYES -> {
                graphics.fill(x + 2, y + 8, x + 9, y + 12, color);
                graphics.fill(x + 11, y + 8, x + 18, y + 12, color);
                graphics.fill(x + 5, y + 9, x + 7, y + 11, PixelUi.PANEL_DEEP);
                graphics.fill(x + 13, y + 9, x + 15, y + 11, PixelUi.PANEL_DEEP);
            }
            case BELT -> {
                graphics.fill(x + 2, y + 8, x + 18, y + 13, color);
                graphics.fill(x + 8, y + 7, x + 13, y + 14, PixelUi.ACCENT_DARK);
                graphics.fill(x + 10, y + 9, x + 11, y + 12, PixelUi.PANEL_DEEP);
            }
            case PRIMARY -> {
                graphics.fill(x + 2, y + 8, x + 18, y + 11, color);
                graphics.fill(x + 13, y + 6, x + 17, y + 9, color);
                graphics.fill(x + 4, y + 11, x + 8, y + 16, color);
                graphics.fill(x + 7, y + 11, x + 10, y + 14, PixelUi.PANEL_DEEP);
            }
            case SECONDARY -> {
                graphics.fill(x + 5, y + 5, x + 16, y + 8, color);
                graphics.fill(x + 7, y + 8, x + 11, y + 15, color);
                graphics.fill(x + 10, y + 11, x + 13, y + 16, color);
            }
            case HOLSTER -> {
                graphics.fill(x + 5, y + 3, x + 15, y + 7, color);
                graphics.fill(x + 7, y + 6, x + 13, y + 16, color);
                graphics.fill(x + 8, y + 16, x + 15, y + 18, color);
            }
            case SHEATH -> {
                graphics.fill(x + 5, y + 3, x + 8, y + 13, color);
                graphics.fill(x + 6, y + 12, x + 12, y + 16, color);
                graphics.fill(x + 4, y + 15, x + 7, y + 18, PixelUi.ACCENT_DARK);
            }
        }
    }

    private static void drawCornerBrackets(GuiGraphics graphics, Rect rect, int color, int size) {
        int right = rect.right();
        int bottom = rect.bottom();
        graphics.fill(rect.x(), rect.y(), rect.x() + size, rect.y() + 1, color);
        graphics.fill(rect.x(), rect.y(), rect.x() + 1, rect.y() + size, color);
        graphics.fill(right - size, rect.y(), right, rect.y() + 1, color);
        graphics.fill(right - 1, rect.y(), right, rect.y() + size, color);
        graphics.fill(rect.x(), bottom - 1, rect.x() + size, bottom, color);
        graphics.fill(rect.x(), bottom - size, rect.x() + 1, bottom, color);
        graphics.fill(right - size, bottom - 1, right, bottom, color);
        graphics.fill(right - 1, bottom - size, right, bottom, color);
    }

    private String containerTitle(TacticalContainerLayout.Kind kind) {
        return switch (kind) {
            case CHEST_RIG -> localized("胸挂", "CHEST RIG");
            case POCKETS -> localized("口袋", "POCKETS");
            case BACKPACK -> localized("背包", "BACKPACK");
            case SPECIAL -> localized("特殊装备", "SPECIAL");
        };
    }

    private static String localized(String zh, String en) {
        String language = Minecraft.getInstance().options.languageCode;
        return language != null && language.toLowerCase().startsWith("zh") ? zh : en;
    }

    private static boolean inside(int mouseX, int mouseY, Rect rect) {
        return inside(mouseX, mouseY, rect.x(), rect.y(), rect.width(), rect.height());
    }

    private static boolean inside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    @Override
    public boolean isInHealthPanel(double mouseX, double mouseY) {
        InventoryLayout layout = this.activeLayout;
        return layout != null && layout.healthRegion().contains(mouseX, mouseY);
    }

    @Override
    @Nullable
    public BodyPart healthPartAt(double mouseX, double mouseY) {
        InventoryLayout layout = this.activeLayout;
        if (layout == null || !layout.healthRegion().contains(mouseX, mouseY)) return null;
        for (BodyPart part : BodyPart.all()) {
            if (bodyPartBounds(layout.healthRegion(), part).contains(mouseX, mouseY)) return part;
        }
        return null;
    }

    @Override
    public void renderHealthTargets(GuiGraphics graphics, Set<BodyPart> targets,
                                    @Nullable BodyPart hovered, Component hint) {
        InventoryLayout layout = this.activeLayout;
        if (layout == null) return;
        Rect region = layout.healthRegion();
        for (BodyPart part : BodyPart.all()) {
            Rect bounds = bodyPartBounds(region, part);
            boolean valid = targets.contains(part);
            if (!valid) {
                graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(), 0x66000000);
            }
            if (valid || hovered == part) {
                int color = !valid ? PixelUi.DANGER
                        : hovered == part ? PixelUi.TEXT : PixelUi.INFO;
                graphics.renderOutline(bounds.x(), bounds.y(), bounds.width(), bounds.height(),
                        color);
            }
        }

        int hintY = region.bottom() - 12;
        graphics.fill(region.x() + 4, hintY, region.right() - 4, region.bottom() - 1,
                0xD0060B0F);
        graphics.fill(region.x() + 4, hintY, region.right() - 4, hintY + 1,
                targets.isEmpty() ? PixelUi.DANGER : PixelUi.INFO);
        Font font = Minecraft.getInstance().font;
        var lines = font.split(hint, Math.max(20, region.width() - 12));
        if (!lines.isEmpty()) {
            graphics.drawCenteredString(font, lines.get(0),
                    region.x() + region.width() / 2, hintY + 1, PixelUi.TEXT);
        }
    }

    private static Rect bodyPartBounds(Rect region, BodyPart part) {
        int center = region.x() + region.width() / 2;
        int h = region.height();
        int top = region.y();
        return switch (part) {
            case HEAD -> new Rect(center - 10, top + h * 8 / 100,
                    20, Math.max(10, h * 14 / 100));
            case THORAX -> new Rect(center - 14, top + h * 22 / 100,
                    28, Math.max(18, h * 22 / 100));
            case STOMACH -> new Rect(center - 14, top + h * 44 / 100,
                    28, Math.max(15, h * 16 / 100));
            case LEFT_ARM -> new Rect(center - 36, top + h * 22 / 100,
                    18, Math.max(32, h * 38 / 100));
            case RIGHT_ARM -> new Rect(center + 18, top + h * 22 / 100,
                    18, Math.max(32, h * 38 / 100));
            case LEFT_LEG -> new Rect(center - 16, top + h * 60 / 100,
                    15, Math.max(28, h * 32 / 100));
            case RIGHT_LEG -> new Rect(center + 1, top + h * 60 / 100,
                    15, Math.max(28, h * 32 / 100));
        };
    }

    private enum Glyph {
        EARPIECE, HEAD, FACE, ARMOR, EYES, BELT, PRIMARY, SECONDARY, HOLSTER, SHEATH
    }

    private record EquipmentSpec(String zh, String en, int menuIndex, Glyph glyph) {}

    private record EquipmentPlacement(EquipmentSpec spec, Rect visual, int order) {}

    private record TabSpec(String zh, String en) {}

    private record PanelShape(Rect panel, int gridX, int gridY, int columns, int rows) {}

    private record ContainerPlacement(TacticalContainerLayout.Kind kind,
                                      TacticalContainerLayout.Layout layout,
                                      PanelShape shape, int firstSlot, int usable) {
        @Nullable
        Rect cellAt(int mouseX, int mouseY) {
            int visible = shape.columns() * shape.rows();
            for (int index = 0; index < visible; index++) {
                int column = index % shape.columns();
                int row = index / shape.columns();
                int x = shape.gridX() + column * CONTAINER_CELL;
                int y = shape.gridY() + row * CONTAINER_CELL;
                if (inside(mouseX, mouseY, x + 1, y + 1, 16, 16)) {
                    return new Rect(x + 1, y + 1, 16, 16);
                }
            }
            return null;
        }
    }

    private record HotbarPlacement(Rect visual, int menuIndex, int order) {}

    private record InventoryLayout(int navHeight, int hotbarY, int hotbarHeight,
                                   Rect equipmentSurface, Rect character, Rect healthRegion,
                                   int characterScale,
                                   List<EquipmentPlacement> equipment,
                                   List<ContainerPlacement> containers,
                                   List<HotbarPlacement> hotbar) {}

    private record Rect(int x, int y, int width, int height) {
        int right() {
            return x + width;
        }

        int bottom() {
            return y + height;
        }

        boolean contains(double px, double py) {
            return px >= x && px < right() && py >= y && py < bottom();
        }
    }
}
