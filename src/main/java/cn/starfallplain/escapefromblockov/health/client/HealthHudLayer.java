package cn.starfallplain.escapefromblockov.health.client;

import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.HealthAttachments;
import cn.starfallplain.escapefromblockov.health.PlayerHealth;
import cn.starfallplain.escapefromblockov.health.StatusType;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * 左上角人体部位健康面板：
 * 7 个部位按人体轮廓排布，部位自身的颜色表示该部位剩余血量比例（绿/黄绿/橙/红/灰）。
 * 右侧状态栏列出当前出血、骨折与疼痛状态。
 */
public final class HealthHudLayer {
    private static final int MARGIN_X = 8;
    private static final int MARGIN_Y = 8;
    private static final int PADDING = 4;
    private static final int HEADER_HEIGHT = 14;
    private static final int PART_GAP = 2;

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
    private static final int STATUS_COL_WIDTH = 78;
    private static final int COLUMN_GAP = 6;
    private static final int PANEL_WIDTH = PADDING + FIGURE_WIDTH + COLUMN_GAP + STATUS_COL_WIDTH + PADDING;
    private static final int PANEL_HEIGHT = PADDING + HEADER_HEIGHT + FIGURE_HEIGHT + PADDING;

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

    private static final int COLOR_LIGHT_BLEED = 0xFFFF8A8A;
    private static final int COLOR_HEAVY_BLEED = 0xFFFF5252;
    private static final int COLOR_FRACTURE = 0xFFFFD54F;
    private static final int COLOR_PAIN = 0xFFFF9F43;

    private HealthHudLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator()) {
            return;
        }
        if (!HealthClientState.isHudVisible()) {
            return;
        }

        PlayerHealth health = player.getData(HealthAttachments.PLAYER_HEALTH.get());
        Font font = minecraft.font;

        int x = MARGIN_X;
        int y = MARGIN_Y;
        graphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, COLOR_PANEL_BG);

        // 标题与总血量
        Component title = Component.translatable("health.escapefromblockov.hud.title");
        graphics.drawString(font, title, x + PADDING, y + PADDING, COLOR_TEXT, true);
        String totalText = String.format(Locale.ROOT, "%.0f / %.0f", health.getTotalHp(), health.getTotalMaxHp());
        graphics.drawString(font, totalText, x + PANEL_WIDTH - PADDING - font.width(totalText), y + PADDING, COLOR_HP_TEXT, true);
        int dividerY = y + PADDING + 11;
        graphics.fill(x + PADDING, dividerY, x + PANEL_WIDTH - PADDING, dividerY + 1, COLOR_DIVIDER);

        int figureX = x + PADDING;
        int figureY = y + PADDING + HEADER_HEIGHT;

        // 人体部位轮廓：颜色即血量
        for (BodyPart part : BodyPart.all()) {
            drawPart(graphics, font, health, part, figureX, figureY);
        }

        // 右侧状态栏
        int statusX = figureX + FIGURE_WIDTH + COLUMN_GAP;
        int statusY = figureY;
        boolean anyStatus = false;
        for (BodyPart part : BodyPart.all()) {
            boolean light = health.hasStatus(part, StatusType.LIGHT_BLEEDING);
            boolean heavy = health.hasStatus(part, StatusType.HEAVY_BLEEDING);
            boolean fracture = health.hasStatus(part, StatusType.FRACTURE);
            if (!light && !heavy && !fracture) {
                continue;
            }
            anyStatus = true;
            Component partName = Component.translatable(part.getShortTranslationKey());
            graphics.drawString(font, partName, statusX, statusY, COLOR_TEXT, true);
            int cursorX = statusX + font.width(partName) + 3;
            if (light) {
                Component marker = Component.translatable(StatusType.LIGHT_BLEEDING.getShortTranslationKey());
                graphics.drawString(font, marker, cursorX, statusY, COLOR_LIGHT_BLEED, true);
                cursorX += font.width(marker) + 2;
            }
            if (heavy) {
                Component marker = Component.translatable(StatusType.HEAVY_BLEEDING.getShortTranslationKey());
                graphics.drawString(font, marker, cursorX, statusY, COLOR_HEAVY_BLEED, true);
                cursorX += font.width(marker) + 2;
            }
            if (fracture) {
                Component marker = Component.translatable(StatusType.FRACTURE.getShortTranslationKey());
                graphics.drawString(font, marker, cursorX, statusY, COLOR_FRACTURE, true);
            }
            statusY += 10;
        }
        if (health.isInPain() && statusY <= figureY + FIGURE_HEIGHT - 10) {
            anyStatus = true;
            Component pain = Component.translatable("health.escapefromblockov.status.pain");
            graphics.drawString(font, pain, statusX, statusY, COLOR_PAIN, true);
        }
        if (!anyStatus) {
            Component noStatus = Component.translatable("health.escapefromblockov.hud.no_status");
            graphics.drawString(font, noStatus, statusX, figureY + 2, COLOR_TEXT_DIM, true);
        }
    }

    private static void drawPart(GuiGraphics graphics, Font font, PlayerHealth health, BodyPart part, int figureX, int figureY) {
        int[] rect = partRect(part, figureX, figureY);
        int rx = rect[0];
        int ry = rect[1];
        int rw = rect[2];
        int rh = rect[3];

        boolean blackedOut = health.isBlackedOut(part);
        float ratio = Math.max(0.0F, Math.min(1.0F, health.getHp(part) / part.getMaxHp()));

        // 1 像素深色描边 + 部位颜色填充
        graphics.fill(rx - 1, ry - 1, rx + rw + 1, ry + rh + 1, COLOR_PART_OUTLINE);
        graphics.fill(rx, ry, rx + rw, ry + rh, healthColor(ratio, blackedOut));

        Component label = Component.translatable(part.getShortTranslationKey());
        String hpText = blackedOut ? "0" : String.valueOf((int) Math.ceil(health.getHp(part)));
        int startY = ry + Math.max(2, (rh - 19) / 2);
        int centerX = rx + rw / 2;
        graphics.drawString(font, label, centerX - font.width(label) / 2, startY, blackedOut ? COLOR_TEXT_DIM : COLOR_TEXT, true);
        graphics.drawString(font, hpText, centerX - font.width(hpText) / 2, startY + 10, blackedOut ? COLOR_TEXT_DIM : COLOR_HP_TEXT, true);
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
}
