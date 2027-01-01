package cn.starfallplain.escapefromblockov.health.client;

import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.PlayerHealth;
import cn.starfallplain.escapefromblockov.health.StatusType;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import cn.starfallplain.escapefromblockov.stamina.StaminaApi;
import cn.starfallplain.escapefromblockov.ui.PixelUi;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * 健康面板渲染：
 * <ul>
 *   <li>背包外（HUD）：只显示按人体轮廓排列的 7 个部位色块，颜色代表该部位血量比例。</li>
 *   <li>背包内（物品栏左侧）：显示详细面板，包含标题、总血量、各部位名称与具体剩余血量、以及损伤状态列表。</li>
 * </ul>
 */
public final class HealthHudLayer {
    private static final int PADDING = 4;
    private static final int HEADER_HEIGHT = 14;
    private static final int PART_GAP = 2;
    private static final int STATUS_GAP = 4;
    private static final int STATUS_LINE_HEIGHT = 10;
    private static final int MAX_STATUS_LINES = 10;

    // 人体轮廓尺寸
    private static final int HEAD_H = 24;
    private static final int TORSO_H = 24;
    private static final int STOMACH_H = 22;
    private static final int ARM_H = TORSO_H + PART_GAP + STOMACH_H;
    private static final int LEG_H = 38;

    private static final int FIGURE_HEIGHT = HEAD_H + PART_GAP + TORSO_H + PART_GAP + STOMACH_H + PART_GAP + LEG_H;
    private static final int MINIMAL_BODY_WIDTH = 2 * (20 + PART_GAP) + 44;
    private static final int DETAIL_BODY_WIDTH = 2 * (26 + PART_GAP) + 44;

    // 背包外极简 HUD：只有人体轮廓，缩小后贴在快捷栏左侧底部，小窗口按可用空间自适应缩放
    private static final float MINIMAL_SCALE = 0.75F;
    private static final float MINIMAL_MIN_SCALE = 0.1F;
    /** 小窗口/高 guiScale 下，极简 HUD 高度最多占屏幕逻辑高度的比例。 */
    private static final float MINIMAL_MAX_HEIGHT_FRACTION = 0.25F;
    private static final int HOTBAR_WIDTH = 182;
    private static final int HOTBAR_GAP = 6;
    private static final int SCREEN_EDGE_MARGIN = 2;

    // 背包左侧详细面板：纵向布局，底部为损伤状态列表
    // 塔科夫式部位数值引出框：身体右侧的深色小卡，用细折线连到部位边缘。
    private static final int CALLOUT_WIDTH = 56;
    private static final int CALLOUT_HEIGHT = 19;
    private static final int CALLOUT_GAP = 6;
    private static final int CALLOUT_LINK = 0xFF6A7C85;
    private static final int CALLOUT_FRAME = 0xFF2A363D;
    private static final int CALLOUT_BG = 0xFF060B0F;
    private static final int DETAIL_PANEL_WIDTH = DETAIL_BODY_WIDTH
            + 2 * (CALLOUT_GAP + CALLOUT_WIDTH) + PADDING * 2;
    /** 两侧引出框各自从上到下排布，重叠时向下顺延。 */
    private static final BodyPart[] LEFT_CALLOUT_ORDER = {BodyPart.LEFT_ARM, BodyPart.LEFT_LEG};
    private static final BodyPart[] RIGHT_CALLOUT_ORDER = {
            BodyPart.HEAD, BodyPart.THORAX, BodyPart.RIGHT_ARM, BodyPart.STOMACH, BodyPart.RIGHT_LEG};
    // 背包内人体轮廓略微收窄，两侧留给塔科夫式的部位数值引出框。背包外仍用原来的小轮廓。
    private static final Figure MINIMAL = new Figure(24, 44, 20, 21, PADDING,
            PADDING + MINIMAL_BODY_WIDTH / 2);
    private static final Figure DETAIL = new Figure(26, 44, 26, 26, PADDING + HEADER_HEIGHT + 11,
            DETAIL_PANEL_WIDTH / 2);
    private static final int MINIMAL_WIDTH = MINIMAL.width() + PADDING * 2;
    private static final int MINIMAL_HEIGHT = FIGURE_HEIGHT + PADDING * 2;
    private static final int DETAIL_PANEL_GAP = 6;
    private static final int DETAIL_BASE_HEIGHT = PADDING + HEADER_HEIGHT + 11 + FIGURE_HEIGHT + PADDING;
    private static final int HINT_HEIGHT = 14;
    private static final int COLOR_TARGET = 0xFF71F4E6;

    private static final int COLOR_PANEL_BG = PixelUi.PANEL;
    private static final int COLOR_DIVIDER = PixelUi.BORDER;
    private static final int COLOR_TEXT = PixelUi.TEXT;
    private static final int COLOR_TEXT_DIM = PixelUi.TEXT_DIM;
    private static final int COLOR_HP_TEXT = PixelUi.TEXT;
    private static final int COLOR_PART_OUTLINE = PixelUi.BORDER_DARK;

    private static final int COLOR_HP_HIGH = 0xFF6D9A52;
    private static final int COLOR_HP_MEDIUM = 0xFFB0A34F;
    private static final int COLOR_HP_LOW = 0xFFD27B45;
    private static final int COLOR_HP_CRITICAL = PixelUi.DANGER;
    private static final int COLOR_HP_DEAD = 0xFF41494D;

    private static final int COLOR_WOUND = 0xFFFF5252;
    private static final int COLOR_MINOR_BLEED = 0xFFFF8A65;
    private static final int COLOR_MAJOR_BLEED = 0xFFFF1744;
    private static final int COLOR_FRACTURE = 0xFFFFD54F;
    private static final int COLOR_PAIN = 0xFFFF9F43;

    private HealthHudLayer() {}

    /**
     * 背包外的极简 HUD：只画颜色和部位，不显示任何文字、数值或损伤信息。
     */
    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || minecraft.screen != null || player.isSpectator()) {
            return;
        }
        if (!HealthClientState.isHudVisible()) {
            return;
        }

        PlayerHealth health = HealthApi.getData(player);

        // 底边贴屏幕底部（与快捷栏底边对齐），右边紧贴快捷栏左侧；
        // 窗口较小时按快捷栏左侧和屏幕高度剩余空间自适应缩小，避免超出屏幕或盖住快捷栏
        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int hotbarLeft = (screenWidth - HOTBAR_WIDTH) / 2;
        int availableWidth = Math.max(1, hotbarLeft - HOTBAR_GAP - SCREEN_EDGE_MARGIN);
        int availableHeight = Math.max(1, screenHeight - SCREEN_EDGE_MARGIN);
        float fitScale = Math.min((float) availableWidth / MINIMAL_WIDTH, (float) availableHeight / MINIMAL_HEIGHT);
        // 小窗口额外按屏幕高度封顶：极简 HUD 最多占屏幕高度的 25%，避免在矮窗口里显得过大
        float heightCapScale = screenHeight * MINIMAL_MAX_HEIGHT_FRACTION / MINIMAL_HEIGHT;
        fitScale = Math.min(fitScale, heightCapScale);
        // 不设置过高的下限，极端窄窗也宁可缩得更小，也不能伸出屏幕边界。
        float scale = Math.min(MINIMAL_SCALE, Math.max(0.01F, fitScale));
        int scaledWidth = Math.round(MINIMAL_WIDTH * scale);
        int scaledHeight = Math.round(MINIMAL_HEIGHT * scale);
        int x = Math.max(SCREEN_EDGE_MARGIN, hotbarLeft - scaledWidth - HOTBAR_GAP);
        int y = screenHeight - scaledHeight;

        graphics.pose().pushPose();
        graphics.pose().translate((float) x, (float) y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        PixelUi.panel(graphics, 0, 0, MINIMAL_WIDTH, MINIMAL_HEIGHT);
        drawFigure(graphics, minecraft.font, health, MINIMAL);
        graphics.pose().popPose();
    }

    /** 渲染、点击与拖动共用同一套坐标，避免 GUI 缩放后选错部位。 */
    private record Panel(int x, int y, float scale, int maxLines) {
        void push(GuiGraphics graphics, AbstractContainerScreen<?> screen) {
            graphics.pose().pushPose();
            graphics.pose().translate(x - screen.getGuiLeft(), y - screen.getGuiTop(), 0);
            graphics.pose().scale(scale, scale, 1);
        }

        int height(int lines) {
            return DETAIL_BASE_HEIGHT + (lines == 0 ? 0 : STATUS_GAP + lines * STATUS_LINE_HEIGHT);
        }
    }

    private static Panel panel(AbstractContainerScreen<?> screen) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return null;
        int right = screen.getGuiLeft() - DETAIL_PANEL_GAP;
        if (screen instanceof InventoryScreen inventory && inventory.getRecipeBookComponent().isVisible()) {
            // 为配方书和左边的分类标签留出位置。窄屏上配方书会覆盖整个背包。
            right -= RecipeBookComponent.IMAGE_WIDTH + 32;
        }
        int available = right - SCREEN_EDGE_MARGIN;
        if (available < 48) return null;
        int top = Math.max(screen.getGuiTop(), SCREEN_EDGE_MARGIN + HINT_HEIGHT);
        int availableHeight = Math.max(1, screen.height - top - SCREEN_EDGE_MARGIN);
        float widthScale = (float) available / DETAIL_PANEL_WIDTH;
        float heightScale = (float) availableHeight / DETAIL_BASE_HEIGHT;
        float scale = Math.min(1f, Math.min(widthScale, heightScale));
        int x = right - Math.round(DETAIL_PANEL_WIDTH * scale);
        int y = top;
        int height = (int) ((screen.height - y - SCREEN_EDGE_MARGIN) / scale);
        int maxLines = Math.clamp((height - DETAIL_BASE_HEIGHT - STATUS_GAP) / STATUS_LINE_HEIGHT, 0, MAX_STATUS_LINES);
        return new Panel(x, y, scale, maxLines);
    }

    public static void renderInventoryPanel(GuiGraphics graphics, AbstractContainerScreen<?> screen) {
        if (screen instanceof InventoryHealthPanel) return;
        Panel panel = panel(screen);
        if (panel == null) return;
        Minecraft mc = Minecraft.getInstance();
        PlayerHealth health = HealthApi.getData(mc.player);
        Font font = mc.font;
        List<StatusLine> statusLines = buildStatusLines(health, panel.maxLines());

        panel.push(graphics, screen);
        PixelUi.panel(graphics, 0, 0, DETAIL_PANEL_WIDTH, panel.height(statusLines.size()));
        Component title = Component.translatable("health.escapefromblockov.hud.title");
        graphics.drawString(font, title, PADDING, PADDING, COLOR_TEXT, true);
        String totalText = String.format(Locale.ROOT, "%.0f / %.0f", health.getTotalHp(), health.getTotalMaxHp());
        graphics.drawString(font, totalText, DETAIL_PANEL_WIDTH - PADDING - font.width(totalText), PADDING, COLOR_HP_TEXT, true);
        int dividerY = PADDING + 11;
        graphics.fill(PADDING, dividerY, DETAIL_PANEL_WIDTH - PADDING, dividerY + 1, COLOR_DIVIDER);
        PixelUi.bar(graphics, PADDING, dividerY + 3, DETAIL_PANEL_WIDTH - PADDING * 2, 3,
                health.getHealthRatio(), PixelUi.ACCENT, PixelUi.BORDER_DARK);
        PixelUi.bar(graphics, PADDING, dividerY + 7, DETAIL_PANEL_WIDTH - PADDING * 2, 3,
                StaminaApi.getRatio(mc.player), PixelUi.WARNING, PixelUi.BORDER_DARK);

        drawFigure(graphics, font, health, DETAIL);
        int statusY = DETAIL.y() + FIGURE_HEIGHT + STATUS_GAP;
        for (StatusLine line : statusLines) {
            int cursorX = PADDING;
            if (line.prefix() != null) {
                graphics.drawString(font, line.prefix(), cursorX, statusY, COLOR_TEXT, true);
                cursorX += font.width(line.prefix()) + 3;
            }
            graphics.drawString(font, line.text(), cursorX, statusY, line.color(), true);
            statusY += STATUS_LINE_HEIGHT;
        }
        graphics.pose().popPose();
    }

    /** 拿着药品时，提示条、轮廓间隙和状态行也要拦下原版的界外丢弃。 */
    public static boolean inInventoryPanel(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        if (screen instanceof InventoryHealthPanel panel) {
            return panel.isInHealthPanel(mouseX, mouseY);
        }
        Panel panel = panel(screen);
        if (panel == null) return false;
        double x = (mouseX - panel.x()) / panel.scale();
        double y = (mouseY - panel.y()) / panel.scale();
        if (x < 0 || x >= DETAIL_PANEL_WIDTH || y < -HINT_HEIGHT) return false;
        if (y < DETAIL_BASE_HEIGHT) return true;
        var health = HealthApi.getData(Minecraft.getInstance().player);
        return y < panel.height(buildStatusLines(health, panel.maxLines()).size());
    }

    public static BodyPart partAt(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        if (screen instanceof InventoryHealthPanel panel) {
            return panel.healthPartAt(mouseX, mouseY);
        }
        Panel panel = panel(screen);
        if (panel == null) return null;
        int x = (int) Math.floor((mouseX - panel.x()) / panel.scale());
        int y = (int) Math.floor((mouseY - panel.y()) / panel.scale());
        for (BodyPart part : BodyPart.all()) {
            var rect = DETAIL.rect(part);
            if (x >= rect.left() - 1 && x <= rect.right() && y >= rect.top() - 1 && y <= rect.bottom()) return part;
        }
        return null;
    }

    public static void renderTargets(GuiGraphics graphics, AbstractContainerScreen<?> screen,
                                     Set<BodyPart> targets, BodyPart hovered, Component hint) {
        if (screen instanceof InventoryHealthPanel panel) {
            panel.renderHealthTargets(graphics, targets, hovered, hint);
            return;
        }
        Panel panel = panel(screen);
        if (panel == null) return;
        panel.push(graphics, screen);
        boolean invalid = targets.isEmpty() || hovered != null && !targets.contains(hovered);
        PixelUi.section(graphics, 0, -HINT_HEIGHT, DETAIL_PANEL_WIDTH, HINT_HEIGHT);
        graphics.drawCenteredString(Minecraft.getInstance().font, hint, DETAIL_PANEL_WIDTH / 2,
                -HINT_HEIGHT + 3, invalid ? COLOR_FRACTURE : COLOR_TARGET);
        for (BodyPart part : BodyPart.all()) {
            var rect = DETAIL.rect(part);
            boolean valid = targets.contains(part);
            if (!valid) graphics.fill(rect.left(), rect.top(), rect.right(), rect.bottom(), 0x52000000);
            if (valid || hovered == part) {
                int color = !valid ? COLOR_WOUND : hovered == part ? COLOR_TEXT : COLOR_TARGET;
                graphics.renderOutline(rect.left() - 1, rect.top() - 1, rect.width() + 2, rect.height() + 2, color);
                if (hovered == part) graphics.renderOutline(rect.left(), rect.top(), rect.width(), rect.height(), color);
            }
        }
        graphics.pose().popPose();
    }

    private static void drawFigure(GuiGraphics graphics, Font font, PlayerHealth health, Figure figure) {
        boolean detail = figure != MINIMAL;
        for (BodyPart part : BodyPart.all()) {
            var rect = figure.rect(part);
            boolean damaged = health.isBlackedOut(part);
            float hp = health.getHp(part);
            float maxHp = health.getMaxHp(part);
            PixelUi.slot(graphics, rect.left() - 1, rect.top() - 1, rect.width() + 2,
                    rect.height() + 2, !damaged, false);
            graphics.fill(rect.left(), rect.top(), rect.right(), rect.bottom(), healthColor(hp / maxHp, damaged));
            if (!detail) continue;

            // 数值移到右侧引出框后，色块里保留名称与状态图标；有图标时名称贴住底边避让。
            List<StatusIcon> icons = statusIcons(health, part);
            Component label = Component.translatable(part.getShortTranslationKey());
            if (icons.isEmpty()) {
                graphics.drawCenteredString(font, label, rect.left() + rect.width() / 2,
                        rect.top() + Math.max(0, (rect.height() - 9) / 2), damaged ? COLOR_TEXT_DIM : COLOR_TEXT);
            } else {
                drawStatusIcons(graphics, icons, rect);
                graphics.drawCenteredString(font, label, rect.left() + rect.width() / 2,
                        rect.bottom() - 10, damaged ? COLOR_TEXT_DIM : COLOR_TEXT);
            }
        }
        if (detail) {
            drawCallouts(graphics, font, health, figure);
        }
    }

    /** 身体两侧的部位数值引出框，重叠时向下顺延并用折线连回部位边缘。 */
    private static void drawCallouts(GuiGraphics graphics, Font font, PlayerHealth health, Figure figure) {
        drawCalloutColumn(graphics, font, health, figure, LEFT_CALLOUT_ORDER, true);
        drawCalloutColumn(graphics, font, health, figure, RIGHT_CALLOUT_ORDER, false);
    }

    private static void drawCalloutColumn(GuiGraphics graphics, Font font, PlayerHealth health,
                                          Figure figure, BodyPart[] parts, boolean left) {
        int calloutLeft = left ? PADDING : DETAIL_PANEL_WIDTH - PADDING - CALLOUT_WIDTH;
        int previousBottom = Integer.MIN_VALUE;
        for (BodyPart part : parts) {
            var rect = figure.rect(part);
            boolean damaged = health.isBlackedOut(part);
            float hp = health.getHp(part);
            float maxHp = health.getMaxHp(part);
            int partCenterY = rect.top() + rect.height() / 2;
            int center = Math.max(partCenterY, previousBottom + CALLOUT_HEIGHT / 2 + 1);
            previousBottom = center + CALLOUT_HEIGHT / 2;
            int bodyEdge = left ? rect.left() : rect.right();
            drawCalloutLink(graphics, bodyEdge, partCenterY, calloutLeft, center, left);
            drawCalloutBox(graphics, font, part, calloutLeft, center - CALLOUT_HEIGHT / 2, hp, maxHp, damaged);
        }
    }

    private static void drawCalloutLink(GuiGraphics graphics, int startX, int startY, int boxLeft,
                                        int endCenterY, boolean left) {
        int endX = left ? boxLeft + CALLOUT_WIDTH : boxLeft - 1;
        if (startY == endCenterY) {
            int from = Math.min(startX, endX);
            int to = Math.max(startX, endX);
            graphics.fill(from, startY, to, startY + 1, CALLOUT_LINK);
            return;
        }
        int midX = (startX + endX) / 2;
        int top = Math.min(startY, endCenterY);
        int bottom = Math.max(startY, endCenterY) + 1;
        int firstFrom = Math.min(startX, midX);
        int firstTo = Math.max(startX, midX);
        graphics.fill(firstFrom, startY, firstTo, startY + 1, CALLOUT_LINK);
        graphics.fill(midX, top, midX + 1, bottom, CALLOUT_LINK);
        int lastFrom = Math.min(midX, endX);
        int lastTo = Math.max(midX, endX);
        graphics.fill(lastFrom, endCenterY, lastTo, endCenterY + 1, CALLOUT_LINK);
    }

    private static void drawCalloutBox(GuiGraphics graphics, Font font, BodyPart part,
                                       int x, int y, float hp, float maxHp, boolean damaged) {
        graphics.fill(x, y, x + CALLOUT_WIDTH, y + CALLOUT_HEIGHT, CALLOUT_BG);
        graphics.renderOutline(x, y, CALLOUT_WIDTH, CALLOUT_HEIGHT, CALLOUT_FRAME);
        Component label = Component.translatable(part.getShortTranslationKey());
        graphics.drawString(font, label, x + 3, y + 2, damaged ? COLOR_TEXT_DIM : COLOR_TEXT, true);
        String hpText = (int) Math.ceil(hp) + "/" + (int) Math.ceil(maxHp);
        PixelUi.drawTiny(graphics, hpText, x + 3, y + 11, damaged ? COLOR_TEXT_DIM : COLOR_HP_TEXT);
        int barX = x + 3 + PixelUi.tinyWidth(hpText) + 3;
        PixelUi.bar(graphics, barX, y + 13, x + CALLOUT_WIDTH - 3 - barX, 3,
                damaged ? 0.0F : hp / maxHp, healthColor(hp / maxHp, damaged), PixelUi.BORDER_DARK);
    }

    private static List<StatusIcon> statusIcons(PlayerHealth health, BodyPart part) {
        List<StatusIcon> icons = new ArrayList<>();
        if (health.isBlackedOut(part)) icons.add(StatusIcon.DAMAGED);
        if (health.hasStatus(part, StatusType.WOUND)) icons.add(StatusIcon.WOUND);
        if (health.hasStatus(part, StatusType.MINOR_BLEEDING)) icons.add(StatusIcon.MINOR_BLEED);
        if (health.hasStatus(part, StatusType.MAJOR_BLEEDING)) icons.add(StatusIcon.MAJOR_BLEED);
        if (health.hasStatus(part, StatusType.FRACTURE)) icons.add(StatusIcon.FRACTURE);
        if (health.getMaxHpPenalty(part) > 0.0F) icons.add(StatusIcon.MAX_HP_LOSS);
        return icons;
    }

    /** 图标横排在部位色块顶部，放不下时换行，仍放不下则截断（底部文字列表兜底）。 */
    private static void drawStatusIcons(GuiGraphics graphics, List<StatusIcon> icons, ScreenRectangle rect) {
        int perRow = Math.max(1, (rect.width() - 1) / 8);
        int maxRows = Math.max(1, (rect.height() - 12) / 8);
        int index = 0;
        for (int row = 0; row < maxRows && index < icons.size(); row++) {
            int count = Math.min(perRow, icons.size() - index);
            int rowWidth = count * 8 - 1;
            int x = rect.left() + (rect.width() - rowWidth) / 2;
            int y = rect.top() + 1 + row * 8;
            for (int i = 0; i < count; i++) {
                icons.get(index++).draw(graphics, x + i * 8, y);
            }
        }
    }

    /** 7x7 像素状态图标：先铺深色底，再用实心像素画出可辨认的符号。 */
    private enum StatusIcon {
        DAMAGED(0xFF9AA5AA),
        WOUND(0xFFFF5252),
        MINOR_BLEED(0xFFFF8A65),
        MAJOR_BLEED(0xFFFF1744),
        FRACTURE(0xFFFFD54F),
        MAX_HP_LOSS(0xFFE0A34A);

        private final int color;

        StatusIcon(int color) {
            this.color = color;
        }

        void draw(GuiGraphics graphics, int x, int y) {
            graphics.fill(x, y, x + 7, y + 7, 0xB3060B0F);
            switch (this) {
                case DAMAGED -> {
                    for (int i = 1; i <= 5; i++) {
                        point(graphics, x + i, y + i);
                        point(graphics, x + 6 - i, y + i);
                    }
                }
                case WOUND -> {
                    point(graphics, x + 3, y);
                    point(graphics, x + 3, y + 1);
                    point(graphics, x + 2, y + 2);
                    point(graphics, x + 3, y + 3);
                    point(graphics, x + 4, y + 4);
                    point(graphics, x + 3, y + 5);
                    point(graphics, x + 3, y + 6);
                }
                case MINOR_BLEED -> {
                    for (int dx = 2; dx <= 4; dx++) point(graphics, x + dx, y + 1);
                    for (int dx = 1; dx <= 5; dx++) point(graphics, x + dx, y + 2);
                    for (int dx = 1; dx <= 5; dx++) point(graphics, x + dx, y + 3);
                    for (int dx = 2; dx <= 4; dx++) point(graphics, x + dx, y + 4);
                    point(graphics, x + 3, y + 5);
                }
                case MAJOR_BLEED -> {
                    point(graphics, x + 3, y);
                    for (int dx = 2; dx <= 4; dx++) point(graphics, x + dx, y + 1);
                    for (int dx = 1; dx <= 5; dx++) point(graphics, x + dx, y + 2);
                    for (int dx = 0; dx <= 6; dx++) point(graphics, x + dx, y + 3);
                    for (int dx = 1; dx <= 5; dx++) point(graphics, x + dx, y + 4);
                    for (int dx = 2; dx <= 4; dx++) point(graphics, x + dx, y + 5);
                    point(graphics, x + 3, y + 6);
                }
                case FRACTURE -> {
                    point(graphics, x + 1, y);
                    for (int dx = 1; dx <= 3; dx++) point(graphics, x + dx, y + 1);
                    point(graphics, x + 1, y + 2);
                    point(graphics, x + 5, y + 3);
                    for (int dx = 3; dx <= 5; dx++) point(graphics, x + dx, y + 4);
                    point(graphics, x + 5, y + 5);
                }
                case MAX_HP_LOSS -> {
                    for (int dx = 1; dx <= 5; dx++) {
                        point(graphics, x + dx, y + 1);
                        point(graphics, x + dx, y + 2);
                    }
                    point(graphics, x + 3, y + 3);
                    point(graphics, x + 3, y + 4);
                    for (int dx = 2; dx <= 4; dx++) point(graphics, x + dx, y + 5);
                    point(graphics, x + 3, y + 6);
                }
            }
        }

        private void point(GuiGraphics graphics, int x, int y) {
            graphics.fill(x, y, x + 1, y + 1, 0xFF000000 | color);
        }
    }

    private record Figure(int head, int torso, int arm, int leg, int y, int centerX) {
        int width() { return 2 * (arm + PART_GAP) + torso; }

        ScreenRectangle rect(BodyPart part) {
            int center = centerX;
            int chestY = y + HEAD_H + PART_GAP;
            int stomachY = chestY + TORSO_H + PART_GAP;
            int legsY = stomachY + STOMACH_H + PART_GAP;
            return switch (part) {
                case HEAD -> new ScreenRectangle(center - head / 2, y, head, HEAD_H);
                case THORAX -> new ScreenRectangle(center - torso / 2, chestY, torso, TORSO_H);
                case STOMACH -> new ScreenRectangle(center - torso / 2, stomachY, torso, STOMACH_H);
                case LEFT_ARM -> new ScreenRectangle(PADDING, chestY, arm, ARM_H);
                case RIGHT_ARM -> new ScreenRectangle(center + torso / 2 + PART_GAP, chestY, arm, ARM_H);
                case LEFT_LEG -> new ScreenRectangle(center - leg - PART_GAP / 2, legsY, leg, LEG_H);
                case RIGHT_LEG -> new ScreenRectangle(center + PART_GAP / 2, legsY, leg, LEG_H);
            };
        }
    }

    private static List<StatusLine> buildStatusLines(PlayerHealth health, int maxLines) {
        List<StatusLine> all = new ArrayList<>();
        for (BodyPart part : BodyPart.all()) {
            Component partLabel = Component.translatable(part.getShortTranslationKey());
            if (health.isBlackedOut(part)) {
                all.add(new StatusLine(partLabel, Component.translatable("health.escapefromblockov.status.damaged"), COLOR_FRACTURE));
            }
            if (health.hasStatus(part, StatusType.WOUND)) {
                all.add(new StatusLine(partLabel,
                        Component.translatable(StatusType.WOUND.getTranslationKey()), COLOR_WOUND));
            }
            if (health.hasStatus(part, StatusType.MINOR_BLEEDING)) {
                all.add(new StatusLine(partLabel,
                        Component.translatable(StatusType.MINOR_BLEEDING.getTranslationKey()), COLOR_MINOR_BLEED));
            }
            if (health.hasStatus(part, StatusType.MAJOR_BLEEDING)) {
                all.add(new StatusLine(partLabel,
                        Component.translatable(StatusType.MAJOR_BLEEDING.getTranslationKey()), COLOR_MAJOR_BLEED));
            }
            if (health.hasStatus(part, StatusType.FRACTURE)) {
                all.add(new StatusLine(partLabel,
                        Component.translatable(StatusType.FRACTURE.getTranslationKey()), COLOR_FRACTURE));
            }
            if (health.getMaxHpPenalty(part) > 0.0F) {
                all.add(new StatusLine(partLabel, Component.translatable("health.escapefromblockov.hud.max_hp",
                        (int) Math.ceil(health.getMaxHp(part)), (int) part.getMaxHp()), COLOR_FRACTURE));
            }
        }
        if (health.isInPain()) {
            all.add(new StatusLine(null, Component.translatable("health.escapefromblockov.status.pain"), COLOR_PAIN));
        }
        for (var entry : health.medication().entries()) {
            var dose = entry.dose();
            int seconds = ((dose.active() ? dose.ticks() : dose.delay()) + 19) / 20;
            all.add(new StatusLine(null, Component.translatable(dose.effect().key())
                    .append((dose.active() ? " " : " +") + seconds + "s"), dose.active() ? COLOR_HP_TEXT : COLOR_PAIN));
        }
        if (maxLines <= 0) {
            return List.of();
        }
        if (all.isEmpty()) {
            return List.of(new StatusLine(null, Component.translatable("health.escapefromblockov.hud.no_status"), COLOR_TEXT_DIM));
        }
        if (all.size() <= maxLines) {
            return all;
        }
        List<StatusLine> truncated = new ArrayList<>(maxLines);
        for (int i = 0; i < maxLines - 1; i++) {
            truncated.add(all.get(i));
        }
        int hidden = all.size() - (maxLines - 1);
        truncated.add(new StatusLine(null, Component.translatable("health.escapefromblockov.hud.more_status", hidden), COLOR_TEXT_DIM));
        return truncated;
    }

    private static int healthColor(float ratio, boolean blackedOut) {
        if (blackedOut || ratio <= 0.0F) {
            return COLOR_HP_DEAD;
        }
        if (ratio > 0.75F) {
            return COLOR_HP_HIGH;
        }
        if (ratio > 0.50F) {
            return COLOR_HP_MEDIUM;
        }
        if (ratio > 0.25F) {
            return COLOR_HP_LOW;
        }
        return COLOR_HP_CRITICAL;
    }

    private record StatusLine(Component prefix, Component text, int color) {}
}
