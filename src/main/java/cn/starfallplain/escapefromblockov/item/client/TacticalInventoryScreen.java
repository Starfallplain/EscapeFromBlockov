package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.client.InventoryHealthPanel;
import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
import cn.starfallplain.escapefromblockov.item.inventory.TacticalInventoryMenu;
import cn.starfallplain.escapefromblockov.ui.PixelUi;
import cn.starfallplain.escapefromblockov.ui.SlotPositionAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Full-screen tactical equipment page backed by the authoritative
 * {@link TacticalInventoryMenu}.
 *
 * <p>Only slots that exist in the menu are drawn. Container cells come exclusively from the
 * synchronized capacity/columns/rows in the menu, and all player inventory and hotbar items
 * remain reachable through their real slots.</p>
 */
public final class TacticalInventoryScreen extends AbstractContainerScreen<TacticalInventoryMenu>
        implements InventoryHealthPanel {
    private static final int MARGIN = 2;
    private static final int PANEL_GAP = 3;
    private static final int SECTION_HEADER = 11;
    private static final int CELL = 18;
    private static final int CONTAINER_CELL = 20;
    private static final int EQUIP_CARD_WIDTH = 40;
    private static final int EQUIP_CARD_HEIGHT = 26;
    private static final int WEAPON_GAP = 4;
    private static final int MAIN_COLUMNS = 9;
    private static final int MAIN_ROWS = 3;
    private static final int HOTBAR_HEIGHT = 30;
    private static final int WEAPON_HEIGHT = 34;
    private static final int MAX_CONTAINER_VISIBLE_ROWS = 2;
    private static final int EMPTY_CONTAINER_HEIGHT = SECTION_HEADER + 9 + 2;
    private static final int MIN_LAYOUT_WIDTH = 400;
    private static final int MIN_LAYOUT_HEIGHT = 230;

    private static final Component[] TABS = {
            key("tab.overview"), key("tab.gear"), key("tab.health"), key("tab.skills"),
            key("tab.map"), key("tab.quests"), key("tab.achievements")
    };
    private static final int ACTIVE_TAB = 1;

    private static final EquipmentGroup[] EQUIPMENT_GROUPS = {
            new EquipmentGroup(key("group.head"), new EquipmentSpec[]{
                    new EquipmentSpec(key("equipment.head"), TacticalInventoryMenu.HEAD_SLOT, Glyph.HEAD),
                    new EquipmentSpec(key("equipment.mask"), TacticalInventoryMenu.FACE_MASK_SLOT, Glyph.FACE_MASK),
                    new EquipmentSpec(key("equipment.headset"), TacticalInventoryMenu.HEADSET_SLOT, Glyph.HEADSET)
            }),
            new EquipmentGroup(key("group.body"), new EquipmentSpec[]{
                    new EquipmentSpec(key("equipment.body_armor"), TacticalInventoryMenu.CHEST_ARMOR_SLOT, Glyph.ARMOR),
                    new EquipmentSpec(key("equipment.legs"), TacticalInventoryMenu.LEGS_SLOT, Glyph.LEGS),
                    new EquipmentSpec(key("equipment.feet"), TacticalInventoryMenu.FEET_SLOT, Glyph.BOOTS)
            }),
            new EquipmentGroup(key("group.carry"), new EquipmentSpec[]{
                    new EquipmentSpec(key("equipment.chest_rig.short"), TacticalInventoryMenu.CHEST_RIG_GEAR_SLOT, Glyph.CHEST_RIG),
                    new EquipmentSpec(key("equipment.backpack"), TacticalInventoryMenu.BACKPACK_GEAR_SLOT, Glyph.BACKPACK),
                    new EquipmentSpec(key("equipment.special.short"), TacticalInventoryMenu.SPECIAL_GEAR_SLOT, Glyph.SPECIAL)
            })
    };

    private static final TacticalContainerLayout.Kind[] CONTAINER_ORDER = {
            TacticalContainerLayout.Kind.CHEST_RIG,
            TacticalContainerLayout.Kind.POCKETS,
            TacticalContainerLayout.Kind.BACKPACK,
            TacticalContainerLayout.Kind.SPECIAL
    };

    @Nullable
    private InventoryLayout activeLayout;

    private final int[] scrollRows = new int[TacticalContainerLayout.Kind.values().length];

    public TacticalInventoryScreen(TacticalInventoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        this.imageWidth = this.width;
        this.imageHeight = this.height;
        super.init();
        this.leftPos = 0;
        this.topPos = 0;
        this.activeLayout = null;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().options.hideGui || player.isSpectator()) return;

        this.leftPos = 0;
        this.topPos = 0;
        InventoryLayout layout = buildLayout();
        this.activeLayout = layout;
        positionSlots(layout, mouseX, mouseY);

        PixelUi.screenBackdrop(graphics, this.width, this.height);
        graphics.pose().pushPose();
        graphics.pose().scale(layout.scale(), layout.scale(), 1.0F);
        int logicalMouseX = Math.round(layout.toLogicalX(mouseX));
        int logicalMouseY = Math.round(layout.toLogicalY(mouseY));
        drawTopBar(graphics, layout);
        drawCharacterStageBackdrop(graphics, layout);

        Rect character = layout.character();
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics,
                character.x(), character.y(), character.right(), character.bottom(),
                layout.characterScale(), 0.0625F, mouseX, mouseY, player);

        drawEquipmentSlots(graphics, layout, logicalMouseX, logicalMouseY);
        drawWeaponSlot(graphics, layout.primary(), logicalMouseX, logicalMouseY);
        drawWeaponSlot(graphics, layout.secondary(), logicalMouseX, logicalMouseY);
        for (ContainerPlacement container : layout.containers()) {
            drawContainer(graphics, container, logicalMouseX, logicalMouseY);
        }
        drawMainInventory(graphics, layout.mainInventory(), logicalMouseX, logicalMouseY);
        drawHotbar(graphics, layout, logicalMouseX, logicalMouseY);
        graphics.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    /** Draws the entire hover frame after real slot items, keeping it aligned with slot hitboxes. */
    void renderTacticalForeground(GuiGraphics graphics, int mouseX, int mouseY) {
        InventoryLayout layout = this.activeLayout;
        if (layout == null || this.hoveredSlot == null) return;
        Rect hit = layout.toScreen(slotVisualRect(layout, this.hoveredSlot.index));
        if (hit != null) {
            graphics.renderOutline(hit.x(), hit.y(), hit.width(), hit.height(), PixelUi.HIGHLIGHT);
        }
    }

    @Override
    protected void renderSlot(GuiGraphics graphics, Slot slot) {
        InventoryLayout layout = this.activeLayout;
        int iconX = cardIconX(layout, slot.index);
        int iconY = cardIconY(layout, slot.index);
        if (iconX < 0 || !(slot instanceof SlotPositionAccessor accessor)) {
            super.renderSlot(graphics, slot);
            return;
        }

        int hitX = slot.x;
        int hitY = slot.y;
        accessor.efb$setX(layout.toScreenX(iconX));
        accessor.efb$setY(layout.toScreenY(iconY));
        super.renderSlot(graphics, slot);
        accessor.efb$setX(hitX);
        accessor.efb$setY(hitY);
    }

    @Override
    protected void renderSlotHighlight(GuiGraphics graphics, Slot slot, int mouseX, int mouseY,
                                       float partialTick) {
        InventoryLayout layout = this.activeLayout;
        WeaponPlacement weapon = layout == null ? null : layout.weapon(slot.index);
        if (weapon != null) {
            Rect rect = layout.toScreen(weapon.rect());
            graphics.fill(rect.x() + 1, rect.y() + 1, rect.right() - 1,
                    rect.bottom() - 1, 0x28B9C5C8);
            return;
        }
        if (layout != null && cardIconX(layout, slot.index) >= 0) {
            // Full-card hover outline is drawn by renderTacticalForeground.
            return;
        }
        super.renderSlotHighlight(graphics, slot, mouseX, mouseY, partialTick);
    }

    private static int cardIconX(@Nullable InventoryLayout layout, int menuIndex) {
        if (layout == null) return -1;
        for (EquipmentPlacement equipment : layout.equipment()) {
            if (equipment.menuIndex() == menuIndex) return equipment.rect().x() + 2;
        }
        if (layout.primary().menuIndex() == menuIndex) return layout.primary().itemX();
        if (layout.secondary().menuIndex() == menuIndex) return layout.secondary().itemX();
        return -1;
    }

    private static int cardIconY(@Nullable InventoryLayout layout, int menuIndex) {
        if (layout == null) return -1;
        for (EquipmentPlacement equipment : layout.equipment()) {
            if (equipment.menuIndex() == menuIndex) return equipment.rect().y() + 2;
        }
        if (layout.primary().menuIndex() == menuIndex) return layout.primary().itemY();
        if (layout.secondary().menuIndex() == menuIndex) return layout.secondary().itemY();
        return -1;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        InventoryLayout layout = this.activeLayout;
        if (layout != null && scrollY != 0.0D) {
            for (ContainerPlacement container : layout.containers()) {
                PanelShape shape = container.shape();
                if (!layout.toScreen(shape.panel()).contains(mouseX, mouseY)
                        || shape.totalRows() <= shape.visibleRows()) continue;
                int direction = scrollY < 0.0D ? 1 : -1;
                int max = shape.totalRows() - shape.visibleRows();
                int next = Math.max(0, Math.min(max, container.shape().firstRow() + direction));
                this.scrollRows[container.kind().ordinal()] = next;
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        updateCardHitboxes((int) mouseX, (int) mouseY);
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        updateCardHitboxes((int) mouseX, (int) mouseY);
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        updateCardHitboxes((int) mouseX, (int) mouseY);
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        updateCardHitboxes((int) mouseX, (int) mouseY);
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /**
     * Equipment and weapon cards are larger than a vanilla 16 px icon. Moving the real slot
     * beside the pointer makes the inherited click/drag lookup cover the entire card, while
     * renderSlot keeps the icon fixed in the card's item position.
     */
    private InventoryLayout buildLayout() {
        float scale = Math.min(1.0F, Math.min(this.width / (float) MIN_LAYOUT_WIDTH,
                this.height / (float) MIN_LAYOUT_HEIGHT));
        scale = Math.max(0.1F, scale);
        int screenWidth = Math.max(1, Math.round(this.width / scale));
        int screenHeight = Math.max(1, Math.round(this.height / scale));
        int headerHeight = 20;
        int hotbarHeight = HOTBAR_HEIGHT;
        int hotbarY = screenHeight - hotbarHeight;
        int contentTop = headerHeight + MARGIN;
        int contentBottom = hotbarY - MARGIN;
        int contentHeight = Math.max(1, contentBottom - contentTop);

        int leftWidth = Math.max(196, Math.min(240, Math.round(screenWidth * 0.50F)));
        int compactLeft = screenWidth - (MAIN_COLUMNS * CELL + 12) - MARGIN * 2 - PANEL_GAP;
        leftWidth = Math.min(leftWidth, Math.max(196, compactLeft));
        Rect equipmentSurface = new Rect(MARGIN, contentTop, Math.max(1, leftWidth), contentHeight);

        int secondaryY = equipmentSurface.bottom() - MARGIN - WEAPON_HEIGHT;
        int primaryY = secondaryY - WEAPON_HEIGHT - WEAPON_GAP;
        Rect primaryRect = new Rect(equipmentSurface.x() + 6, primaryY,
                Math.max(1, equipmentSurface.width() - 12), WEAPON_HEIGHT);
        Rect secondaryRect = new Rect(equipmentSurface.x() + 6, secondaryY,
                Math.max(1, equipmentSurface.width() - 12), WEAPON_HEIGHT);
        WeaponPlacement primary = weaponPlacement(key("weapon.primary"), key("weapon.primary_empty"),
                TacticalInventoryMenu.PRIMARY_WEAPON_SLOT, primaryRect);
        WeaponPlacement secondary = weaponPlacement(key("weapon.secondary"), key("weapon.secondary_empty"),
                TacticalInventoryMenu.SECONDARY_WEAPON_SLOT, secondaryRect);

        int groupTop = equipmentSurface.y() + 4;
        int equipBottom = primaryY - 6;
        int pad = 4;
        int colGap = 3;
        int cardW = EQUIP_CARD_WIDTH;
        int cardH = EQUIP_CARD_HEIGHT;
        int x0 = equipmentSurface.x() + pad;
        int x2 = equipmentSurface.right() - pad - cardW;
        int characterX = x0 + cardW + colGap;
        int x1 = x2 - cardW - colGap;
        int characterRight = x1 - colGap;
        Rect character = new Rect(characterX, groupTop,
                Math.max(1, characterRight - characterX), Math.max(1, equipBottom - groupTop));
        int characterScale = Math.max(34, Math.min(64,
                Math.min(Math.round(character.width() * 0.62F),
                        Math.round(character.height() * 0.44F))));

        int[] groupColumns = {x0, x1, x2};
        List<EquipmentPlacement> equipment = new ArrayList<>(
                EQUIPMENT_GROUPS.length * EQUIPMENT_GROUPS[0].specs().length);
        int usable = equipBottom - groupTop;
        int cardGap = Math.max(3, (usable - 3 * cardH) / 2);
        for (int g = 0; g < EQUIPMENT_GROUPS.length; g++) {
            EquipmentSpec[] specs = EQUIPMENT_GROUPS[g].specs();
            for (int i = 0; i < specs.length; i++) {
                Rect rect = new Rect(groupColumns[g], groupTop + i * (cardH + cardGap),
                        cardW, cardH);
                equipment.add(new EquipmentPlacement(specs[i].label(), specs[i].menuIndex(),
                        specs[i].glyph(), rect));
            }
        }

        int rightX = equipmentSurface.right() + PANEL_GAP;
        int rightWidth = Math.max(1, screenWidth - rightX - MARGIN);
        int mainHeight = SECTION_HEADER + MAIN_ROWS * CELL + 2;
        int mainPanelY = contentBottom - mainHeight;
        Rect mainPanel = new Rect(rightX, mainPanelY, rightWidth, mainHeight);

        int colBWidth = Math.max(CONTAINER_CELL * 4 + 8, Math.round(rightWidth * 0.38F));
        int colAWidth = Math.max(1, rightWidth - colBWidth - PANEL_GAP);
        int colAX = rightX;
        int colBX = rightX + colAWidth + PANEL_GAP;
        TacticalContainerLayout.Kind[] columnA = {
                TacticalContainerLayout.Kind.BACKPACK, TacticalContainerLayout.Kind.CHEST_RIG
        };
        TacticalContainerLayout.Kind[] columnB = {
                TacticalContainerLayout.Kind.POCKETS, TacticalContainerLayout.Kind.SPECIAL
        };

        List<ContainerPlacement> containers = new ArrayList<>(CONTAINER_ORDER.length);
        int ay = contentTop;
        for (TacticalContainerLayout.Kind kind : columnA) {
            ContainerPlacement placement = containerPlacement(kind, colAX, ay, colAWidth);
            containers.add(placement);
            ay = placement.shape().panel().bottom() + PANEL_GAP;
        }
        int by = contentTop;
        for (TacticalContainerLayout.Kind kind : columnB) {
            ContainerPlacement placement = containerPlacement(kind, colBX, by, colBWidth);
            containers.add(placement);
            by = placement.shape().panel().bottom() + PANEL_GAP;
        }

        int mainGridWidth = MAIN_COLUMNS * CELL;
        int mainGridX = mainPanel.x() + Math.max(4, (mainPanel.width() - mainGridWidth) / 2);
        int mainGridY = mainPanel.y() + SECTION_HEADER + 2;
        MainInventoryPlacement mainInventory = new MainInventoryPlacement(mainPanel,
                mainGridX, mainGridY, countUsed(TacticalInventoryMenu.MAIN_INVENTORY_START,
                        TacticalInventoryMenu.MAIN_INVENTORY_COUNT));

        int hotbarWidth = TacticalInventoryMenu.HOTBAR_COUNT * CONTAINER_CELL;
        int hotbarX = Math.max(8, (screenWidth - hotbarWidth) / 2);
        List<HotbarPlacement> hotbar = new ArrayList<>(TacticalInventoryMenu.HOTBAR_COUNT);
        for (int i = 0; i < TacticalInventoryMenu.HOTBAR_COUNT; i++) {
            Rect rect = new Rect(hotbarX + i * CONTAINER_CELL, hotbarY + 3,
                    CONTAINER_CELL, CONTAINER_CELL);
            hotbar.add(new HotbarPlacement(TacticalInventoryMenu.HOTBAR_START + i, rect, i + 1));
        }

        return new InventoryLayout(scale, screenWidth, screenHeight,
                headerHeight, hotbarY, hotbarHeight, equipmentSurface,
                character, characterScale, List.copyOf(equipment), primary, secondary,
                List.copyOf(containers), mainInventory, List.copyOf(hotbar));
    }

    private ContainerPlacement containerPlacement(TacticalContainerLayout.Kind kind, int x, int y, int width) {
        int capacity = Math.max(0, this.menu.getContainerCapacity(kind));
        int columns = Math.max(0, this.menu.getContainerColumns(kind));
        int used = countUsedContainer(kind, capacity);
        PanelShape shape = panelShape(x, y, width, kind, capacity, columns);
        Component title = containerName(kind);
        if (capacity > 0 && kind != TacticalContainerLayout.Kind.POCKETS) {
            title = title.copy().append("·").append(Component.translatable(
                    "tactical.escapefromblockov.container.slot_count", capacity));
        }
        Component meta = capacity > 0
                ? Component.literal(used + "/" + capacity)
                : Component.translatable("tactical.escapefromblockov.container.empty");
        return new ContainerPlacement(kind, title, meta, capacity, used, shape);
    }

    private PanelShape panelShape(int x, int y, int width, TacticalContainerLayout.Kind kind,
                                  int capacity, int columns) {
        if (capacity <= 0 || columns <= 0) {
            return new PanelShape(new Rect(x, y, width, EMPTY_CONTAINER_HEIGHT),
                    x, y + SECTION_HEADER, 0, 0, 0, 0);
        }
        int rows = (capacity + columns - 1) / columns;
        int visibleRows = Math.min(rows, MAX_CONTAINER_VISIBLE_ROWS);
        int maxFirstRow = Math.max(0, rows - visibleRows);
        int firstRow = Math.max(0, Math.min(maxFirstRow, this.scrollRows[kind.ordinal()]));
        this.scrollRows[kind.ordinal()] = firstRow;

        int gridWidth = columns * CONTAINER_CELL;
        int gridHeight = visibleRows * CONTAINER_CELL;
        int panelHeight = SECTION_HEADER + gridHeight + 3;
        int gridX = x + Math.max(2, (width - gridWidth) / 2);
        int gridY = y + SECTION_HEADER + 2;
        return new PanelShape(new Rect(x, y, width, panelHeight), gridX, gridY,
                columns, rows, visibleRows, firstRow);
    }

    private void positionSlots(InventoryLayout layout, int mouseX, int mouseY) {
        updateCardHitboxes(mouseX, mouseY);

        for (TacticalContainerLayout.Kind kind : CONTAINER_ORDER) {
            int start = this.menu.firstSlot(kind);
            int max = TacticalInventoryMenu.CONTAINER_MAX_SLOTS;
            for (int cell = 0; cell < max; cell++) {
                placeOffscreen(this.menu.getSlot(start + cell), cell);
            }
        }
        for (ContainerPlacement container : layout.containers()) {
            PanelShape shape = container.shape();
            int firstCell = shape.firstRow() * shape.columns();
            int visibleCells = shape.visibleRows() * shape.columns();
            for (int visible = 0; visible < visibleCells; visible++) {
                int cell = firstCell + visible;
                if (cell >= container.capacity()) break;
                int column = cell % shape.columns();
                int row = cell / shape.columns();
                if (row < shape.firstRow() || row >= shape.firstRow() + shape.visibleRows()) continue;
                int x = shape.gridX() + (column - shape.firstColumn()) * CONTAINER_CELL;
                int y = shape.gridY() + (row - shape.firstRow()) * CONTAINER_CELL;
                placeVisibleSlot(this.menu.getSlot(this.menu.firstSlot(container.kind()) + cell),
                        layout.toScreenX(x + 1), layout.toScreenY(y + 1));
            }
        }

        MainInventoryPlacement main = layout.mainInventory();
        for (int index = 0; index < TacticalInventoryMenu.MAIN_INVENTORY_COUNT; index++) {
            int column = index % MAIN_COLUMNS;
            int row = index / MAIN_COLUMNS;
            placeVisibleSlot(this.menu.getSlot(TacticalInventoryMenu.MAIN_INVENTORY_START + index),
                    layout.toScreenX(main.gridX() + column * CELL + 1),
                    layout.toScreenY(main.gridY() + row * CELL + 1));
        }
        for (HotbarPlacement placement : layout.hotbar()) {
            placeVisibleSlot(this.menu.getSlot(placement.menuIndex()),
                    layout.toScreenX(placement.rect().x() + 4),
                    layout.toScreenY(placement.rect().y() + 3));
        }
    }

    private void updateCardHitboxes(int mouseX, int mouseY) {
        InventoryLayout layout = this.activeLayout;
        if (layout == null) return;
        int logicalMouseX = (int) Math.floor(layout.toLogicalX(mouseX));
        int logicalMouseY = (int) Math.floor(layout.toLogicalY(mouseY));
        for (EquipmentPlacement placement : layout.equipment()) {
            positionCardSlot(layout, placement.menuIndex(), placement.rect(),
                    placement.rect().x() + 2, placement.rect().y() + 2,
                    logicalMouseX, logicalMouseY, mouseX, mouseY);
        }
        positionCardSlot(layout, layout.primary().menuIndex(), layout.primary().rect(),
                layout.primary().itemX(), layout.primary().itemY(),
                logicalMouseX, logicalMouseY, mouseX, mouseY);
        positionCardSlot(layout, layout.secondary().menuIndex(), layout.secondary().rect(),
                layout.secondary().itemX(), layout.secondary().itemY(),
                logicalMouseX, logicalMouseY, mouseX, mouseY);
    }

    private void positionCardSlot(InventoryLayout layout, int menuIndex, Rect rect,
                                  int itemX, int itemY, int logicalMouseX, int logicalMouseY,
                                  int mouseX, int mouseY) {
        Slot slot = this.menu.getSlot(menuIndex);
        if (rect.contains(logicalMouseX, logicalMouseY)) {
            placeVisibleSlot(slot, mouseX - 8, mouseY - 8);
        } else {
            placeVisibleSlot(slot, layout.toScreenX(itemX), layout.toScreenY(itemY));
        }
    }

    private static void placeVisibleSlot(Slot slot, int x, int y) {
        if (slot instanceof SlotPositionAccessor accessor) {
            accessor.efb$setX(x);
            accessor.efb$setY(y);
        }
    }

    private static void placeOffscreen(Slot slot, int index) {
        placeVisibleSlot(slot, -10_000 - index, -10_000);
    }

    private void drawTopBar(GuiGraphics graphics, InventoryLayout layout) {
        Font font = Minecraft.getInstance().font;
        PixelUi.headerStrip(graphics, 0, 0, layout.screenWidth(), layout.headerHeight());
        graphics.fill(0, layout.headerHeight() - 2, layout.screenWidth(), layout.headerHeight(), PixelUi.ACCENT_DARK);

        int tabX = 8;
        for (int i = 0; i < TABS.length; i++) {
            Component tab = TABS[i];
            int tabWidth = font.width(tab) + 12;
            boolean active = i == ACTIVE_TAB;
            if (active) {
                graphics.fill(tabX, 2, tabX + tabWidth, layout.headerHeight() - 2,
                        PixelUi.NAV_LIGHT);
                graphics.fill(tabX, layout.headerHeight() - 4, tabX + tabWidth,
                        layout.headerHeight() - 2, PixelUi.ACCENT);
            }
            graphics.drawString(font, tab, tabX + 6, 7,
                    active ? PixelUi.TEXT : PixelUi.TEXT_DIM, false);
            tabX += tabWidth + 2;
        }
    }

    private void drawCharacterStageBackdrop(GuiGraphics graphics, InventoryLayout layout) {
        Rect panel = layout.equipmentSurface();
        PixelUi.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
        PixelUi.equipmentSurface(graphics, panel.x() + 1, panel.y() + 1,
                panel.width() - 2, panel.height() - 2);

        Rect character = layout.character();
        graphics.fillGradient(character.x(), character.y(), character.right(), character.bottom(),
                0x281B3440, 0x06060B0F);
        int floorY = character.bottom() - 12;
        graphics.fill(character.x() + 8, floorY, character.right() - 8, floorY + 1,
                0x3852636B);
        graphics.fill(character.x() + 18, floorY + 1, character.right() - 18, floorY + 2,
                0x1E1D2D34);
        drawCornerBrackets(graphics, character, PixelUi.BORDER_DARK, 8);
    }

    private void drawEquipmentSlots(GuiGraphics graphics, InventoryLayout layout,
                                    int mouseX, int mouseY) {
        Font font = Minecraft.getInstance().font;
        for (EquipmentPlacement placement : layout.equipment()) {
            Rect rect = placement.rect();
            Slot slot = this.menu.getSlot(placement.menuIndex());
            ItemStack stack = slot.getItem();
            boolean occupied = !stack.isEmpty();
            boolean hovered = rect.contains(mouseX, mouseY);
            drawEquipmentCard(graphics, font, placement, stack, occupied, hovered);
        }
    }

    /** Large EFT-style equipment card with icon, name and a durability/count footer. */
    private void drawEquipmentCard(GuiGraphics graphics, Font font, EquipmentPlacement placement,
                                   ItemStack stack, boolean occupied, boolean hovered) {
        Rect rect = placement.rect();
        PixelUi.tacticalSlot(graphics, rect.x(), rect.y(), rect.width(), rect.height(),
                occupied, hovered);
        if (!occupied) {
            drawGlyph(graphics, placement.glyph(), rect.x() + 2, rect.y() + 2,
                    hovered ? PixelUi.TEXT : PixelUi.BORDER);
        }
        graphics.drawString(font, placement.label(), rect.x() + 20, rect.y() + 5,
                occupied ? PixelUi.TEXT : PixelUi.TEXT_DIM, false);
        drawCardFooter(graphics, font, rect, stack);
    }

    private void drawCardFooter(GuiGraphics graphics, Font font, Rect rect, ItemStack stack) {
        if (stack.isEmpty()) return;
        float ratio = durabilityRatio(stack);
        int footerY = rect.bottom() - 6;
        int footerWidth = rect.width() - 8;
        if (ratio >= 0.0F) {
            PixelUi.bar(graphics, rect.x() + 4, footerY, footerWidth, 3, ratio,
                    PixelUi.healthColor(ratio, false), PixelUi.SLOT_BG);
        } else if (stack.getCount() > 1) {
            String count = "×" + stack.getCount();
            graphics.drawString(font, count, rect.right() - 4 - font.width(count), footerY - 4,
                    PixelUi.TEXT_DIM, false);
        }
    }

    private static float durabilityRatio(ItemStack stack) {
        if (!stack.isDamageableItem()) return -1.0F;
        int max = stack.getMaxDamage();
        if (max <= 0) return -1.0F;
        return Math.max(0.0F, Math.min(1.0F, (max - stack.getDamageValue()) / (float) max));
    }

    private void drawWeaponSlot(GuiGraphics graphics, WeaponPlacement weapon,
                                int mouseX, int mouseY) {
        Font font = Minecraft.getInstance().font;
        Rect rect = weapon.rect();
        Slot slot = this.menu.getSlot(weapon.menuIndex());
        ItemStack stack = slot.getItem();
        boolean hovered = rect.contains(mouseX, mouseY);
        PixelUi.weaponSlot(graphics, rect.x(), rect.y(), rect.width(), rect.height(),
                !stack.isEmpty(), hovered);

        int dividerX = rect.x() + 32;
        graphics.fill(dividerX, rect.y() + 6, dividerX + 1, rect.bottom() - 6,
                hovered ? PixelUi.HIGHLIGHT : PixelUi.BORDER_DARK);
        graphics.drawString(font, weapon.title(), rect.x() + 8, rect.y() + 4,
                hovered ? PixelUi.TEXT : PixelUi.TEXT_DIM, false);

        if (stack.isEmpty()) {
            graphics.drawString(font, weapon.emptyHint(), dividerX + 10, rect.y() + 18,
                    hovered ? PixelUi.TEXT : PixelUi.TEXT_FAINT, false);
        } else {
            String name = stack.getHoverName().getString();
            int nameX = dividerX + 10;
            int maxWidth = Math.max(16, rect.right() - nameX - 8);
            graphics.drawString(font, font.plainSubstrByWidth(name, maxWidth),
                    nameX, rect.y() + 7,
                    hovered ? PixelUi.TEXT : PixelUi.TEXT, false);
            drawWeaponInfo(graphics, font, rect, stack, nameX);
        }
    }

    private void drawWeaponInfo(GuiGraphics graphics, Font font, Rect rect, ItemStack stack, int x) {
        float ratio = durabilityRatio(stack);
        if (ratio >= 0.0F) {
            int barWidth = Math.min(74, Math.max(24, rect.right() - x - 66));
            PixelUi.bar(graphics, x, rect.y() + 25, barWidth, 4, ratio,
                    PixelUi.healthColor(ratio, false), PixelUi.SLOT_BG);
            int remaining = stack.getMaxDamage() - stack.getDamageValue();
            graphics.drawString(font, remaining + "/" + stack.getMaxDamage(),
                    x + barWidth + 6, rect.y() + 22, PixelUi.TEXT_DIM, false);
        } else if (stack.getCount() > 1) {
            graphics.drawString(font, "×" + stack.getCount(), x, rect.y() + 24,
                    PixelUi.TEXT_DIM, false);
        }
    }

    private void drawContainer(GuiGraphics graphics, ContainerPlacement container,
                               int mouseX, int mouseY) {
        PanelShape shape = container.shape();
        Rect panel = shape.panel();
        PixelUi.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
        PixelUi.headerStrip(graphics, panel.x() + 1, panel.y() + 1,
                panel.width() - 2, SECTION_HEADER - 1);
        drawSectionHeading(graphics, panel, container.title(), container.meta());

        if (container.capacity() <= 0 || shape.columns() <= 0) {
            Font font = Minecraft.getInstance().font;
            Component empty = Component.translatable("tactical.escapefromblockov.container.not_equipped",
                    containerName(container.kind()));
            int centerX = panel.x() + panel.width() / 2;
            int centerY = panel.y() + SECTION_HEADER + (panel.height() - SECTION_HEADER) / 2 - 4;
            graphics.drawCenteredString(font, empty, centerX, centerY, PixelUi.TEXT_FAINT);
            return;
        }

        for (int visibleRow = 0; visibleRow < shape.visibleRows(); visibleRow++) {
            int row = shape.firstRow() + visibleRow;
            for (int column = 0; column < shape.columns(); column++) {
                int cell = row * shape.columns() + column;
                if (cell >= container.capacity()) break;
                int x = shape.gridX() + column * CONTAINER_CELL;
                int y = shape.gridY() + visibleRow * CONTAINER_CELL;
                drawRealSlot(graphics, this.menu.getSlot(
                                this.menu.firstSlot(container.kind()) + cell),
                        new Rect(x, y, CONTAINER_CELL, CONTAINER_CELL), mouseX, mouseY);
            }
        }
        if (shape.totalRows() > shape.visibleRows()) {
            drawScrollHint(graphics, panel, shape.firstRow(), shape.totalRows(),
                    shape.visibleRows());
        }
    }

    private void drawMainInventory(GuiGraphics graphics, MainInventoryPlacement main,
                                   int mouseX, int mouseY) {
        PixelUi.panel(graphics, main.panel().x(), main.panel().y(),
                main.panel().width(), main.panel().height());
        PixelUi.headerStrip(graphics, main.panel().x() + 1, main.panel().y() + 1,
                main.panel().width() - 2, SECTION_HEADER - 1);
        drawSectionHeading(graphics, main.panel(), key("main_title"),
                Component.translatable("tactical.escapefromblockov.main_used",
                        main.used(), TacticalInventoryMenu.MAIN_INVENTORY_COUNT));

        for (int index = 0; index < TacticalInventoryMenu.MAIN_INVENTORY_COUNT; index++) {
            int column = index % MAIN_COLUMNS;
            int row = index / MAIN_COLUMNS;
            Rect rect = new Rect(main.gridX() + column * CELL, main.gridY() + row * CELL,
                    CELL, CELL);
            drawRealSlot(graphics, this.menu.getSlot(
                    TacticalInventoryMenu.MAIN_INVENTORY_START + index), rect, mouseX, mouseY);
        }
    }

    private void drawHotbar(GuiGraphics graphics, InventoryLayout layout,
                            int mouseX, int mouseY) {
        Font font = Minecraft.getInstance().font;
        PixelUi.panel(graphics, 0, layout.hotbarY(), layout.screenWidth(), layout.hotbarHeight());
        graphics.drawString(font, key("quickbar_title"), 8, layout.hotbarY() + 3,
                PixelUi.TEXT, false);

        for (HotbarPlacement placement : layout.hotbar()) {
            Rect rect = placement.rect();
            drawRealSlot(graphics, this.menu.getSlot(placement.menuIndex()), rect,
                    mouseX, mouseY);
            PixelUi.drawTiny(graphics, Integer.toString(placement.number()),
                    rect.x() + 1, rect.y() + 1, PixelUi.TEXT_DIM);
        }
    }

    private void drawRealSlot(GuiGraphics graphics, Slot slot, Rect rect,
                              int mouseX, int mouseY) {
        boolean hovered = rect.contains(mouseX, mouseY);
        PixelUi.tacticalSlot(graphics, rect.x(), rect.y(), rect.width(), rect.height(),
                !slot.getItem().isEmpty(), hovered);
    }

    private static void drawSectionHeading(GuiGraphics graphics, Rect panel,
                                           Component title, Component meta) {
        Font font = Minecraft.getInstance().font;
        int y = panel.y() + 5;
        graphics.drawString(font, title, panel.x() + 4, y, PixelUi.TEXT, false);
        int metaX = panel.right() - 4 - font.width(meta);
        if (metaX >= panel.x() + 6 + font.width(title)) {
            graphics.drawString(font, meta, metaX, y, PixelUi.TEXT_DIM, false);
        }
    }

    private static void drawScrollHint(GuiGraphics graphics, Rect panel,
                                       int firstRow, int totalRows, int visibleRows) {
        int trackX = panel.right() - 4;
        int trackY = panel.y() + SECTION_HEADER + 3;
        int trackHeight = Math.max(8, panel.height() - SECTION_HEADER - 6);
        graphics.fill(trackX, trackY, trackX + 1, trackY + trackHeight, PixelUi.BORDER_DARK);
        int thumbHeight = Math.max(6, trackHeight * visibleRows / Math.max(1, totalRows));
        int maxFirst = Math.max(1, totalRows - visibleRows);
        int thumbY = trackY + (trackHeight - thumbHeight) * firstRow / maxFirst;
        graphics.fill(trackX - 1, thumbY, trackX + 2, thumbY + thumbHeight, PixelUi.ACCENT);
    }

    private int countUsedContainer(TacticalContainerLayout.Kind kind, int capacity) {
        int used = 0;
        int start = this.menu.firstSlot(kind);
        for (int cell = 0; cell < capacity; cell++) {
            if (!this.menu.getSlot(start + cell).getItem().isEmpty()) used++;
        }
        return used;
    }

    private int countUsed(int start, int count) {
        int used = 0;
        for (int index = 0; index < count; index++) {
            if (!this.menu.getSlot(start + index).getItem().isEmpty()) used++;
        }
        return used;
    }

    private static WeaponPlacement weaponPlacement(Component title, Component hint,
                                                   int menuIndex, Rect rect) {
        int itemX = rect.x() + 4;
        int itemY = rect.y() + (rect.height() - 16) / 2;
        return new WeaponPlacement(title, hint, menuIndex, rect, itemX, itemY);
    }

    private static Component containerName(TacticalContainerLayout.Kind kind) {
        return switch (kind) {
            case CHEST_RIG -> key("container.chest_rig");
            case POCKETS -> key("container.pockets");
            case BACKPACK -> key("container.backpack");
            case SPECIAL -> key("container.special");
        };
    }

    private static Component key(String suffix) {
        return Component.translatable("tactical.escapefromblockov." + suffix);
    }

    @Nullable
    private static Rect slotVisualRect(InventoryLayout layout, int menuIndex) {
        for (EquipmentPlacement equipment : layout.equipment()) {
            if (equipment.menuIndex() == menuIndex) return equipment.rect();
        }
        if (layout.primary().menuIndex() == menuIndex) return layout.primary().rect();
        if (layout.secondary().menuIndex() == menuIndex) return layout.secondary().rect();

        for (ContainerPlacement container : layout.containers()) {
            int start = switch (container.kind()) {
                case CHEST_RIG -> TacticalInventoryMenu.CHEST_RIG_START;
                case POCKETS -> TacticalInventoryMenu.POCKETS_START;
                case BACKPACK -> TacticalInventoryMenu.BACKPACK_START;
                case SPECIAL -> TacticalInventoryMenu.SPECIAL_START;
            };
            if (menuIndex < start || menuIndex >= start + container.capacity()) continue;
            int cell = menuIndex - start;
            PanelShape shape = container.shape();
            if (shape.columns() <= 0) return null;
            int row = cell / shape.columns();
            int column = cell % shape.columns();
            if (row < shape.firstRow() || row >= shape.firstRow() + shape.visibleRows()) return null;
            return new Rect(shape.gridX() + (column - shape.firstColumn()) * CONTAINER_CELL,
                    shape.gridY() + (row - shape.firstRow()) * CONTAINER_CELL,
                    CONTAINER_CELL, CONTAINER_CELL);
        }

        MainInventoryPlacement main = layout.mainInventory();
        if (menuIndex >= TacticalInventoryMenu.MAIN_INVENTORY_START
                && menuIndex < TacticalInventoryMenu.MAIN_INVENTORY_END) {
            int index = menuIndex - TacticalInventoryMenu.MAIN_INVENTORY_START;
            return new Rect(main.gridX() + (index % MAIN_COLUMNS) * CELL,
                    main.gridY() + (index / MAIN_COLUMNS) * CELL, CELL, CELL);
        }
        for (HotbarPlacement hotbar : layout.hotbar()) {
            if (hotbar.menuIndex() == menuIndex) return hotbar.rect();
        }
        return null;
    }

    private static void drawGlyph(GuiGraphics graphics, Glyph glyph, int x, int y, int color) {
        switch (glyph) {
            case HEAD -> {
                graphics.fill(x + 4, y + 3, x + 12, y + 5, color);
                graphics.fill(x + 2, y + 5, x + 5, y + 13, color);
                graphics.fill(x + 11, y + 5, x + 14, y + 13, color);
                graphics.fill(x + 5, y + 8, x + 11, y + 13, color);
            }
            case ARMOR -> {
                graphics.fill(x + 3, y + 2, x + 7, y + 15, color);
                graphics.fill(x + 9, y + 2, x + 13, y + 15, color);
                graphics.fill(x + 5, y + 4, x + 11, y + 15, color);
                graphics.fill(x + 7, y + 6, x + 9, y + 11, PixelUi.PANEL_DEEP);
            }
            case LEGS -> {
                graphics.fill(x + 3, y + 2, x + 13, y + 6, color);
                graphics.fill(x + 4, y + 6, x + 8, y + 15, color);
                graphics.fill(x + 9, y + 6, x + 13, y + 15, color);
            }
            case BOOTS -> {
                graphics.fill(x + 2, y + 8, x + 7, y + 14, color);
                graphics.fill(x + 9, y + 8, x + 14, y + 14, color);
                graphics.fill(x + 2, y + 12, x + 9, y + 15, color);
                graphics.fill(x + 8, y + 12, x + 15, y + 15, color);
            }
            case FACE_MASK -> {
                graphics.fill(x + 3, y + 4, x + 13, y + 6, color);
                graphics.fill(x + 2, y + 6, x + 14, y + 13, color);
                graphics.fill(x + 4, y + 8, x + 7, y + 10, PixelUi.PANEL_DEEP);
                graphics.fill(x + 9, y + 8, x + 12, y + 10, PixelUi.PANEL_DEEP);
            }
            case HEADSET -> {
                graphics.fill(x + 3, y + 3, x + 13, y + 5, color);
                graphics.fill(x + 2, y + 5, x + 5, y + 12, color);
                graphics.fill(x + 11, y + 5, x + 14, y + 12, color);
            }
            case CHEST_RIG -> {
                graphics.fill(x + 2, y + 4, x + 14, y + 14, color);
                graphics.fill(x + 4, y + 2, x + 6, y + 5, color);
                graphics.fill(x + 10, y + 2, x + 12, y + 5, color);
                graphics.fill(x + 4, y + 7, x + 7, y + 11, PixelUi.PANEL_DEEP);
                graphics.fill(x + 9, y + 7, x + 12, y + 11, PixelUi.PANEL_DEEP);
            }
            case BACKPACK -> {
                graphics.fill(x + 4, y + 3, x + 12, y + 6, color);
                graphics.fill(x + 3, y + 5, x + 13, y + 14, color);
                graphics.fill(x + 5, y + 8, x + 11, y + 12, PixelUi.PANEL_DEEP);
            }
            case SPECIAL -> {
                graphics.fill(x + 6, y + 2, x + 10, y + 5, color);
                graphics.fill(x + 3, y + 5, x + 13, y + 14, color);
                graphics.fill(x + 6, y + 7, x + 10, y + 12, PixelUi.PANEL_DEEP);
            }
            case PRIMARY -> {
                graphics.fill(x + 1, y + 7, x + 14, y + 10, color);
                graphics.fill(x + 11, y + 5, x + 15, y + 8, color);
                graphics.fill(x + 3, y + 10, x + 6, y + 14, color);
            }
            case SECONDARY -> {
                graphics.fill(x + 4, y + 4, x + 13, y + 7, color);
                graphics.fill(x + 6, y + 7, x + 10, y + 14, color);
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

    private static boolean inside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    @Override
    public boolean isInHealthPanel(double mouseX, double mouseY) {
        InventoryLayout layout = this.activeLayout;
        return layout != null && layout.character().contains(
                layout.toLogicalX(mouseX), layout.toLogicalY(mouseY));
    }

    @Override
    @Nullable
    public BodyPart healthPartAt(double mouseX, double mouseY) {
        InventoryLayout layout = this.activeLayout;
        double logicalX = layout == null ? mouseX : layout.toLogicalX(mouseX);
        double logicalY = layout == null ? mouseY : layout.toLogicalY(mouseY);
        if (layout == null || !layout.character().contains(logicalX, logicalY)) return null;
        for (BodyPart part : BodyPart.all()) {
            if (bodyPartBounds(layout.character(), part).contains(logicalX, logicalY)) return part;
        }
        return null;
    }

    @Override
    public void renderHealthTargets(GuiGraphics graphics, Set<BodyPart> targets,
                                    @Nullable BodyPart hovered, Component hint) {
        InventoryLayout layout = this.activeLayout;
        if (layout == null) return;
        graphics.pose().pushPose();
        graphics.pose().scale(layout.scale(), layout.scale(), 1.0F);
        Rect region = layout.character();
        for (BodyPart part : BodyPart.all()) {
            Rect bounds = bodyPartBounds(region, part);
            boolean valid = targets.contains(part);
            if (!valid) {
                graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(), 0x66000000);
            }
            if (valid || hovered == part) {
                int color = !valid ? PixelUi.DANGER
                        : hovered == part ? PixelUi.TEXT : PixelUi.INFO;
                graphics.renderOutline(bounds.x(), bounds.y(), bounds.width(), bounds.height(), color);
            }
        }

        int hintY = region.bottom() - 13;
        graphics.fill(region.x() + 3, hintY, region.right() - 3, region.bottom() - 1,
                0xD0060B0F);
        graphics.fill(region.x() + 3, hintY, region.right() - 3, hintY + 1,
                targets.isEmpty() ? PixelUi.DANGER : PixelUi.INFO);
        Font font = Minecraft.getInstance().font;
        var lines = font.split(hint, Math.max(20, region.width() - 12));
        if (!lines.isEmpty()) {
            graphics.drawCenteredString(font, lines.get(0),
                    region.x() + region.width() / 2, hintY + 1, PixelUi.TEXT);
        }
        graphics.pose().popPose();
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
        HEAD, FACE_MASK, HEADSET, ARMOR, LEGS, BOOTS, CHEST_RIG, BACKPACK, SPECIAL, PRIMARY, SECONDARY
    }

    private record EquipmentSpec(Component label, int menuIndex, Glyph glyph) {}

    private record EquipmentGroup(Component title, EquipmentSpec[] specs) {}

    private record EquipmentPlacement(Component label, int menuIndex, Glyph glyph,
                                      Rect rect) {}

    private record WeaponPlacement(Component title, Component emptyHint, int menuIndex,
                                   Rect rect, int itemX, int itemY) {}

    private record PanelShape(Rect panel, int gridX, int gridY, int columns,
                              int totalRows, int visibleRows, int firstRow) {
        int firstColumn() {
            return 0;
        }
    }

    private record ContainerPlacement(TacticalContainerLayout.Kind kind, Component title, Component meta,
                                      int capacity, int used, PanelShape shape) {}

    private record MainInventoryPlacement(Rect panel, int gridX, int gridY, int used) {}

    private record HotbarPlacement(int menuIndex, Rect rect, int number) {}

    private record InventoryLayout(float scale, int screenWidth, int screenHeight,
                                   int headerHeight, int hotbarY, int hotbarHeight,
                                   Rect equipmentSurface, Rect character, int characterScale,
                                   List<EquipmentPlacement> equipment,
                                   WeaponPlacement primary, WeaponPlacement secondary,
                                   List<ContainerPlacement> containers,
                                   MainInventoryPlacement mainInventory,
                                   List<HotbarPlacement> hotbar) {
        float toLogicalX(double x) {
            return (float) (x / scale);
        }

        float toLogicalY(double y) {
            return (float) (y / scale);
        }

        int toScreenX(int x) {
            return Math.round(x * scale);
        }

        int toScreenY(int y) {
            return Math.round(y * scale);
        }

        @Nullable
        Rect toScreen(@Nullable Rect rect) {
            if (rect == null) return null;
            int left = toScreenX(rect.x());
            int top = toScreenY(rect.y());
            return new Rect(left, top,
                    Math.max(1, toScreenX(rect.right()) - left),
                    Math.max(1, toScreenY(rect.bottom()) - top));
        }

        @Nullable
        WeaponPlacement weapon(int menuIndex) {
            if (primary.menuIndex() == menuIndex) return primary;
            if (secondary.menuIndex() == menuIndex) return secondary;
            return null;
        }
    }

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
