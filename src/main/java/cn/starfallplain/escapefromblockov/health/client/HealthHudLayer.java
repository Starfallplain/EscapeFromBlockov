package cn.starfallplain.escapefromblockov.health.client;

import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.HealthAttachments;
import cn.starfallplain.escapefromblockov.health.PlayerHealth;
import cn.starfallplain.escapefromblockov.health.StatusType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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
    private static final int HEAD_W = 24;
    private static final int HEAD_H = 24;
    private static final int TORSO_W = 44;
    private static final int TORSO_H = 24;
    private static final int STOMACH_H = 22;
    private static final int ARM_W = 20;
    private static final int ARM_H = TORSO_H + PART_GAP + STOMACH_H;
    private static final int LEG_W = 21;
    private static final int LEG_H = 38;

    private static final int FIGURE_WIDTH = ARM_W + PART_GAP + TORSO_W + PART_GAP + ARM_W;
    private static final int FIGURE_HEIGHT = HEAD_H + PART_GAP + TORSO_H + PART_GAP + STOMACH_H + PART_GAP + LEG_H;

    // 背包外极简 HUD：只有人体轮廓，缩小后贴在快捷栏左侧底部，小窗口按可用空间自适应缩放
    private static final float MINIMAL_SCALE = 0.75F;
    private static final float MINIMAL_MIN_SCALE = 0.1F;
    /** 小窗口/高 guiScale 下，极简 HUD 高度最多占屏幕逻辑高度的比例。 */
    private static final float MINIMAL_MAX_HEIGHT_FRACTION = 0.25F;
    private static final int MINIMAL_WIDTH = FIGURE_WIDTH + PADDING * 2;
    private static final int MINIMAL_HEIGHT = FIGURE_HEIGHT + PADDING * 2;
    private static final int HOTBAR_WIDTH = 182;
    private static final int HOTBAR_GAP = 6;
    private static final int SCREEN_EDGE_MARGIN = 2;

    // 背包左侧详细面板：纵向布局，底部为损伤状态列表
    private static final int DETAIL_CONTENT_WIDTH = 100;
    private static final int DETAIL_PANEL_WIDTH = DETAIL_CONTENT_WIDTH + PADDING * 2;
    private static final int DETAIL_PANEL_GAP = 6;

    private static final int COLOR_PANEL_BG = 0x99000000;
    private static final int COLOR_DIVIDER = 0x55FFFFFF;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_TEXT_DIM = 0xFF9E9E9E;
    private static final int COLOR_HP_TEXT = 0xFFF2F2F2;
    private static final int COLOR_PART_OUTLINE = 0xCC0A0A0A;

    private static final int COLOR_HP_HIGH = 0xFF2E7D32;
    private static final int COLOR_HP_MEDIUM = 0xFF9E9D24;
    private static final int COLOR_HP_LOW = 0xFFEF6C00;
    private static final int COLOR_HP_CRITICAL = 0xFFC62828;
    private static final int COLOR_HP_DEAD = 0xFF424242;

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

        PlayerHealth health = player.getData(HealthAttachments.PLAYER_HEALTH.get());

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
        float scale = Math.min(MINIMAL_SCALE, Math.max(MINIMAL_MIN_SCALE, fitScale));
        int scaledWidth = Math.round(MINIMAL_WIDTH * scale);
        int scaledHeight = Math.round(MINIMAL_HEIGHT * scale);
        int x = Math.max(SCREEN_EDGE_MARGIN, hotbarLeft - scaledWidth - HOTBAR_GAP);
        int y = screenHeight - scaledHeight;

        graphics.pose().pushPose();
        graphics.pose().translate((float) x, (float) y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.fill(0, 0, MINIMAL_WIDTH, MINIMAL_HEIGHT, COLOR_PANEL_BG);
        drawFigure(graphics, minecraft.font, health, PADDING, PADDING, false);
        graphics.pose().popPose();
    }

    /**
     * 背包（生存物品栏 / 创造物品栏）左侧的详细面板。
     * 调用时 GuiGraphics 的坐标原点已经平移到物品栏左上角，因此面板使用相对坐标绘制在物品栏左侧。
     */
    public static void renderInventoryPanel(GuiGraphics graphics, AbstractContainerScreen<?> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator()) {
            return;
        }

        PlayerHealth health = player.getData(HealthAttachments.PLAYER_HEALTH.get());
        Font font = minecraft.font;

        int guiLeft = screen.getGuiLeft();
        int guiTop = screen.getGuiTop();
        // 正常情况下放在物品栏左侧；屏幕过窄时贴到屏幕左边缘，尽量不遮挡物品栏
        int panelX = Math.max(2 - guiLeft, -(DETAIL_PANEL_WIDTH + DETAIL_PANEL_GAP));
        int panelY = 0;

        int baseHeight = PADDING + HEADER_HEIGHT + FIGURE_HEIGHT + PADDING;
        int availableHeight = screen.height - guiTop - 2;
        int maxStatusLines = Math.max(0, Math.min(MAX_STATUS_LINES,
                (availableHeight - baseHeight - STATUS_GAP) / STATUS_LINE_HEIGHT));
        List<StatusLine> statusLines = buildStatusLines(health, maxStatusLines);
        int panelHeight = baseHeight + (statusLines.isEmpty() ? 0 : STATUS_GAP + statusLines.size() * STATUS_LINE_HEIGHT);

        graphics.fill(panelX, panelY, panelX + DETAIL_PANEL_WIDTH, panelY + panelHeight, COLOR_PANEL_BG);

        // 标题与总血量
        Component title = Component.translatable("health.escapefromblockov.hud.title");
        graphics.drawString(font, title, panelX + PADDING, panelY + PADDING, COLOR_TEXT, true);
        String totalText = String.format(Locale.ROOT, "%.0f / %.0f", health.getTotalHp(), health.getTotalMaxHp());
        graphics.drawString(font, totalText, panelX + DETAIL_PANEL_WIDTH - PADDING - font.width(totalText),
                panelY + PADDING, COLOR_HP_TEXT, true);
        int dividerY = panelY + PADDING + 11;
        graphics.fill(panelX + PADDING, dividerY, panelX + DETAIL_PANEL_WIDTH - PADDING, dividerY + 1, COLOR_DIVIDER);

        // 人体部位轮廓：颜色表示血量比例，同时显示部位名称与具体剩余血量
        int figureX = panelX + (DETAIL_PANEL_WIDTH - FIGURE_WIDTH) / 2;
        int figureY = panelY + PADDING + HEADER_HEIGHT;
        drawFigure(graphics, font, health, figureX, figureY, true);

        // 损伤状态列表
        int statusY = figureY + FIGURE_HEIGHT + STATUS_GAP;
        for (StatusLine line : statusLines) {
            int cursorX = panelX + PADDING;
            if (line.prefix() != null) {
                graphics.drawString(font, line.prefix(), cursorX, statusY, COLOR_TEXT, true);
                cursorX += font.width(line.prefix()) + 3;
            }
            graphics.drawString(font, line.text(), cursorX, statusY, line.color(), true);
            statusY += STATUS_LINE_HEIGHT;
        }
    }

    /** 将物品栏界面中的鼠标位置映射到左侧健康面板的人体部位，用于拖拽快捷使用。 */
    public static BodyPart partAt(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.player.isSpectator()) {
            return null;
        }
        int panelX = Math.max(2 - screen.getGuiLeft(), -(DETAIL_PANEL_WIDTH + DETAIL_PANEL_GAP));
        int figureX = panelX + (DETAIL_PANEL_WIDTH - FIGURE_WIDTH) / 2;
        int figureY = PADDING + HEADER_HEIGHT;
        double localX = mouseX - screen.getGuiLeft();
        double localY = mouseY - screen.getGuiTop();
        for (BodyPart part : BodyPart.all()) {
            int[] rect = partRect(part, figureX, figureY);
            if (localX >= rect[0] - 1 && localX < rect[0] + rect[2] + 1
                    && localY >= rect[1] - 1 && localY < rect[1] + rect[3] + 1) {
                return part;
            }
        }
        return null;
    }

    private static void drawFigure(GuiGraphics graphics, Font font, PlayerHealth health, int figureX, int figureY, boolean detailed) {
        for (BodyPart part : BodyPart.all()) {
            drawPart(graphics, font, health, part, figureX, figureY, detailed);
        }
    }

    private static void drawPart(GuiGraphics graphics, Font font, PlayerHealth health, BodyPart part,
                                 int figureX, int figureY, boolean detailed) {
        int[] rect = partRect(part, figureX, figureY);
        int rx = rect[0];
        int ry = rect[1];
        int rw = rect[2];
        int rh = rect[3];

        boolean blackedOut = health.isBlackedOut(part);
        float ratio = Math.max(0.0F, Math.min(1.0F, health.getHp(part) / health.getMaxHp(part)));

        // 1 像素深色描边 + 部位颜色填充
        graphics.fill(rx - 1, ry - 1, rx + rw + 1, ry + rh + 1, COLOR_PART_OUTLINE);
        graphics.fill(rx, ry, rx + rw, ry + rh, healthColor(ratio, blackedOut));
        if (!detailed) {
            return;
        }

        Component label = Component.translatable(part.getShortTranslationKey());
        String hpText = blackedOut ? "0" : String.valueOf((int) Math.ceil(health.getHp(part)));
        int startY = ry + Math.max(2, (rh - 19) / 2);
        int centerX = rx + rw / 2;
        graphics.drawString(font, label, centerX - font.width(label) / 2, startY, blackedOut ? COLOR_TEXT_DIM : COLOR_TEXT, true);
        graphics.drawString(font, hpText, centerX - font.width(hpText) / 2, startY + 10,
                blackedOut ? COLOR_TEXT_DIM : COLOR_HP_TEXT, true);
    }

    private static int[] partRect(BodyPart part, int figureX, int figureY) {
        int centerX = figureX + FIGURE_WIDTH / 2;
        int thoraxY = figureY + HEAD_H + PART_GAP;
        int stomachY = thoraxY + TORSO_H + PART_GAP;
        int legsY = stomachY + STOMACH_H + PART_GAP;
        return switch (part) {
            case HEAD -> new int[] {centerX - HEAD_W / 2, figureY, HEAD_W, HEAD_H};
            case THORAX -> new int[] {centerX - TORSO_W / 2, thoraxY, TORSO_W, TORSO_H};
            case STOMACH -> new int[] {centerX - TORSO_W / 2, stomachY, TORSO_W, STOMACH_H};
            case LEFT_ARM -> new int[] {centerX - TORSO_W / 2 - PART_GAP - ARM_W, thoraxY, ARM_W, ARM_H};
            case RIGHT_ARM -> new int[] {centerX + TORSO_W / 2 + PART_GAP, thoraxY, ARM_W, ARM_H};
            case LEFT_LEG -> new int[] {centerX - LEG_W - PART_GAP / 2, legsY, LEG_W, LEG_H};
            case RIGHT_LEG -> new int[] {centerX + PART_GAP / 2, legsY, LEG_W, LEG_H};
        };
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
