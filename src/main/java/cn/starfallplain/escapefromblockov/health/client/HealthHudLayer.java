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

    private static final Figure MINIMAL = new Figure(24, 44, 20, 21, PADDING);
    // 背包内至少留 32 像素给两位数的当前值/上限。背包外仍用原来的小轮廓。
    private static final Figure DETAIL = new Figure(34, 52, 32, 32, PADDING + HEADER_HEIGHT + 11);
    private static final int FIGURE_HEIGHT = HEAD_H + PART_GAP + TORSO_H + PART_GAP + STOMACH_H + PART_GAP + LEG_H;

    // 背包外极简 HUD：只有人体轮廓，缩小后贴在快捷栏左侧底部，小窗口按可用空间自适应缩放
    private static final float MINIMAL_SCALE = 0.75F;
    private static final float MINIMAL_MIN_SCALE = 0.1F;
    /** 小窗口/高 guiScale 下，极简 HUD 高度最多占屏幕逻辑高度的比例。 */
    private static final float MINIMAL_MAX_HEIGHT_FRACTION = 0.25F;
    private static final int MINIMAL_WIDTH = MINIMAL.width() + PADDING * 2;
    private static final int MINIMAL_HEIGHT = FIGURE_HEIGHT + PADDING * 2;
    private static final int HOTBAR_WIDTH = 182;
    private static final int HOTBAR_GAP = 6;
    private static final int SCREEN_EDGE_MARGIN = 2;

    // 背包左侧详细面板：纵向布局，底部为损伤状态列表
    private static final int DETAIL_PANEL_WIDTH = DETAIL.width() + PADDING * 2;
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
        float scale = Math.min(MINIMAL_SCALE, Math.max(MINIMAL_MIN_SCALE, fitScale));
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
        float scale = Math.min(1f, (float) available / DETAIL_PANEL_WIDTH);
        int x = right - Math.round(DETAIL_PANEL_WIDTH * scale);
        int y = Math.max(screen.getGuiTop(), SCREEN_EDGE_MARGIN + HINT_HEIGHT);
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
        for (BodyPart part : BodyPart.all()) {
            var rect = figure.rect(part);
            boolean damaged = health.isBlackedOut(part);
            float hp = health.getHp(part);
            float maxHp = health.getMaxHp(part);
            PixelUi.slot(graphics, rect.left() - 1, rect.top() - 1, rect.width() + 2,
                    rect.height() + 2, !damaged, false);
            graphics.fill(rect.left(), rect.top(), rect.right(), rect.bottom(), healthColor(hp / maxHp, damaged));
            if (figure == MINIMAL) continue;

            Component label = Component.translatable(part.getShortTranslationKey());
            String hpText = (int) Math.ceil(hp) + "/" + (int) Math.ceil(maxHp);
            int startY = rect.top() + Math.max(2, (rect.height() - 19) / 2);
            int centerX = rect.left() + rect.width() / 2;
            graphics.drawCenteredString(font, label, centerX, startY, damaged ? COLOR_TEXT_DIM : COLOR_TEXT);
            graphics.drawCenteredString(font, hpText, centerX, startY + 10, COLOR_HP_TEXT);
        }
    }

    private record Figure(int head, int torso, int arm, int leg, int y) {
        int width() { return 2 * (arm + PART_GAP) + torso; }

        ScreenRectangle rect(BodyPart part) {
            int center = PADDING + width() / 2;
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
