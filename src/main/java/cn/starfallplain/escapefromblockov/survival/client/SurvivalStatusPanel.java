package cn.starfallplain.escapefromblockov.survival.client;

import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.PlayerHealth;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import cn.starfallplain.escapefromblockov.stamina.StaminaApi;
import cn.starfallplain.escapefromblockov.survival.SurvivalApi;
import cn.starfallplain.escapefromblockov.ui.PixelUi;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Tarkov-inspired pixel survival panel for inventory screens.
 *
 * <p>Call {@link #render(GuiGraphics, Player, int, int, int, int)} and place it beside the item
 * grid. The health body diagram and equipment summary occupy separate returned bounds, so callers
 * can reserve tooltip or hit-test space without overlapping them. Every icon is drawn from code,
 * requiring no external texture atlas.</p>
 */
public final class SurvivalStatusPanel {
    public static final int MIN_WIDTH = 188;
    public static final int MIN_HEIGHT = 228;
    public static final int RECOMMENDED_WIDTH = 204;
    public static final int RECOMMENDED_HEIGHT = 242;

    private static final int PADDING = 6;
    private static final int METRIC_GAP = 4;
    private static final int METRIC_HEIGHT = 30;
    private static final int BODY_TOP_OFFSET = 55;
    private static final int EQUIPMENT_HEIGHT = 58;

    private static final int HEAD_W = 28;
    private static final int TORSO_W = 46;
    private static final int ARM_W = 28;
    private static final int LEG_W = 28;
    private static final int PART_GAP = 3;
    private static final int HEAD_H = 15;
    private static final int TORSO_H = 19;
    private static final int STOMACH_H = 18;
    private static final int LEG_H = 26;
    private static final int ARM_H = TORSO_H + PART_GAP + STOMACH_H;
    private static final int BODY_H = HEAD_H + PART_GAP + TORSO_H + PART_GAP + STOMACH_H
            + PART_GAP + LEG_H;
    private static final int BODY_W = ARM_W + PART_GAP + TORSO_W + PART_GAP + ARM_W;

    private static final int COLOR_STAMINA = 0xFFE0B84A;
    private static final int COLOR_WATER = 0xFF4AA7D8;
    private static final int COLOR_FOOD = 0xFFBC7447;
    private static final int COLOR_SAFE = 0xFF6D9A52;
    private static final int COLOR_WARN = 0xFFD6A14A;
    private static final int COLOR_DANGER = 0xFFD45B52;
    private static final int COLOR_DEAD = 0xFF41494D;
    private static final int COLOR_MARK = 0xFF0B0F12;

    private SurvivalStatusPanel() {}

    /**
     * Compact health module used by the full equipment screen. It deliberately shares the
     * surrounding blue-black surface instead of drawing a separate red or green card.
     */
    public static CompactLayout renderCompact(GuiGraphics graphics, Player player,
                                              int x, int y, int width, int height) {
        CompactLayout layout = compactLayout(x, y, width, height);
        if (player == null) return layout;

        Font font = net.minecraft.client.Minecraft.getInstance().font;
        PlayerHealth health = HealthApi.getData(player);
        drawCompactHeader(graphics, font, health, x, y, width);
        drawCompactMetrics(graphics, font, player, x, y, width);
        for (BodyPart part : BodyPart.all()) {
            drawCompactPart(graphics, font, health, part, layout.parts().get(part));
        }
        drawCompactLegend(graphics, font, health, x, y, width);
        drawCompactArmor(graphics, font, player, x, y, width);
        return layout;
    }

    public static void renderCompactTargets(GuiGraphics graphics, CompactLayout layout,
                                            Set<BodyPart> targets, @Nullable BodyPart hovered,
                                            Component hint) {
        for (BodyPart part : BodyPart.all()) {
            Bounds rect = layout.parts().get(part);
            boolean valid = targets.contains(part);
            if (!valid) {
                graphics.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), 0x8A000000);
            }
            if (valid || hovered == part) {
                int color = !valid ? PixelUi.DANGER
                        : hovered == part ? PixelUi.TEXT : PixelUi.INFO;
                graphics.renderOutline(rect.x() - 1, rect.y() - 1,
                        rect.width() + 2, rect.height() + 2, color);
                if (hovered == part) {
                    graphics.renderOutline(rect.x(), rect.y(), rect.width(), rect.height(), color);
                }
            }
        }

        Bounds hintBox = layout.hint();
        graphics.fill(hintBox.x(), hintBox.y(), hintBox.right(), hintBox.bottom(), 0xD6050A0E);
        graphics.fill(hintBox.x(), hintBox.y(), hintBox.right(), hintBox.y() + 1,
                targets.isEmpty() ? PixelUi.DANGER : PixelUi.INFO);
        Font font = net.minecraft.client.Minecraft.getInstance().font;
        var lines = font.split(hint, hintBox.width() - 6);
        int color = targets.isEmpty() ? PixelUi.WARNING : PixelUi.TEXT;
        int lineY = hintBox.y() + (lines.size() > 1 ? 1 : 4);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            graphics.drawCenteredString(font, lines.get(i),
                    hintBox.x() + hintBox.width() / 2, lineY + i * 9, color);
        }
    }

    /** Rectangle in screen GUI coordinates. */
    public record Bounds(int x, int y, int width, int height) {
        public int right() {
            return this.x + this.width;
        }

        public int bottom() {
            return this.y + this.height;
        }

        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= this.x && mouseX < this.right()
                    && mouseY >= this.y && mouseY < this.bottom();
        }

        public boolean isEmpty() {
            return this.width <= 0 || this.height <= 0;
        }
    }

    /** Separate health and equipment regions returned by the panel layout. */
    public record Layout(Bounds status, Bounds equipment) {}

    /** Compact equipment-page hit map. The panel stays part of the surrounding inventory surface. */
    public record CompactLayout(int x, int y, int width, int height,
                                Map<BodyPart, Bounds> parts, Bounds hint) {
        public CompactLayout {
            EnumMap<BodyPart, Bounds> copy = new EnumMap<>(BodyPart.class);
            copy.putAll(parts);
            parts = Map.copyOf(copy);
        }

        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= this.x && mouseX < this.x + this.width
                    && mouseY >= this.y && mouseY < this.y + this.height;
        }

        @Nullable
        public BodyPart partAt(double mouseX, double mouseY) {
            for (var entry : this.parts.entrySet()) {
                if (entry.getValue().contains(mouseX, mouseY)) return entry.getKey();
            }
            return null;
        }
    }

    public static CompactLayout compactLayout(int x, int y, int width, int height) {
        EnumMap<BodyPart, Bounds> parts = new EnumMap<>(BodyPart.class);
        parts.put(BodyPart.HEAD, new Bounds(x + 32, y + 54, 22, 13));
        parts.put(BodyPart.THORAX, new Bounds(x + 28, y + 69, 30, 17));
        parts.put(BodyPart.STOMACH, new Bounds(x + 28, y + 88, 30, 16));
        parts.put(BodyPart.LEFT_ARM, new Bounds(x + 6, y + 69, 20, 35));
        parts.put(BodyPart.RIGHT_ARM, new Bounds(x + 60, y + 69, 20, 35));
        parts.put(BodyPart.LEFT_LEG, new Bounds(x + 27, y + 106, 15, 25));
        parts.put(BodyPart.RIGHT_LEG, new Bounds(x + 44, y + 106, 15, 25));
        return new CompactLayout(x, y, width, height, parts,
                new Bounds(x + 4, y + height - 21, width - 8, 18));
    }

    private static void drawCompactHeader(GuiGraphics graphics, Font font, PlayerHealth health,
                                          int x, int y, int width) {
        drawHealthIcon(graphics, x + 5, y + 4);
        graphics.drawString(font, Component.translatable("health.escapefromblockov.hud.title"),
                x + 15, y + 2, PixelUi.TEXT, true);
        String total = compactPair(health.getTotalHp(), health.getTotalMaxHp());
        PixelUi.drawTinyRight(graphics, total, x + width - 5, y + 5,
                healthColor(health.getHealthRatio(), health.isVitalPartDead()));
        graphics.fill(x + 4, y + 14, x + width - 4, y + 15, PixelUi.BORDER_DARK);
        PixelUi.bar(graphics, x + 4, y + 16, width - 8, 2, health.getHealthRatio(),
                healthColor(health.getHealthRatio(), false), PixelUi.PANEL_DEEP);
    }

    private static void drawCompactMetrics(GuiGraphics graphics, Font font, Player player,
                                           int x, int y, int width) {
        drawCompactMetric(graphics, font, x, y + 20, width, "stamina",
                StaminaApi.getRatio(player), StaminaApi.getCurrent(player),
                StaminaApi.getMax(player), 0xFFE0B84A);
        drawCompactMetric(graphics, font, x, y + 30, width, "hydration",
                SurvivalApi.getThirstRatio(player), SurvivalApi.getThirst(player),
                SurvivalApi.getMaxThirst(player), 0xFF56A9D2);
        drawCompactMetric(graphics, font, x, y + 40, width, "hunger",
                SurvivalApi.getHungerRatio(player), SurvivalApi.getNormalizedHunger(player),
                SurvivalApi.NORMALIZED_MAX_HUNGER, 0xFFC57A48);
    }

    private static void drawCompactMetric(GuiGraphics graphics, Font font, int x, int y, int width,
                                          String key, float ratio, float current, float max,
                                          int accent) {
        drawMetricIcon(graphics, key, x + 5, y, accent);
        graphics.drawString(font, Component.translatable(
                        "survival.escapefromblockov.hud." + key + ".short"),
                x + 15, y, PixelUi.TEXT_DIM, false);
        String value = compactPair(current, max);
        PixelUi.drawTinyRight(graphics, value, x + width - 5, y + 2,
                ratio <= 0.2F ? PixelUi.DANGER : PixelUi.TEXT);
        graphics.fill(x + 15, y + 8, x + width - 5, y + 9, PixelUi.PANEL_DEEP);
        int filled = Math.round((width - 20) * Math.max(0.0F, Math.min(1.0F, ratio)));
        if (filled > 0) {
            graphics.fill(x + 15, y + 8, x + 15 + filled, y + 9,
                    ratio <= 0.2F ? PixelUi.DANGER : accent);
        }
    }

    private static void drawCompactPart(GuiGraphics graphics, Font font, PlayerHealth health,
                                        BodyPart part, Bounds rect) {
        float hp = health.getHp(part);
        float max = Math.max(1.0F, health.getMaxHp(part));
        boolean damaged = health.isBlackedOut(part);
        boolean fractured = health.hasFracture(part);
        int healthColor = healthColor(hp / max, damaged);
        int fill = PixelUi.mixColor(0xFF0A1117, healthColor, 0.52F);

        graphics.fill(rect.x() - 1, rect.y() - 1, rect.right() + 1, rect.bottom() + 1,
                PixelUi.BORDER_DARK);
        graphics.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), fill);
        graphics.fill(rect.x(), rect.y(), rect.right(), rect.y() + 1,
                PixelUi.mixColor(fill, 0xFFF0F4F4, 0.20F));
        graphics.fill(rect.x(), rect.bottom() - 1, rect.right(), rect.bottom(), 0x66000000);
        if (damaged) {
            graphics.renderOutline(rect.x(), rect.y(), rect.width(), rect.height(), PixelUi.DANGER);
        } else if (fractured) {
            graphics.renderOutline(rect.x(), rect.y(), rect.width(), rect.height(), PixelUi.WARNING);
        }

        Component label = Component.translatable(part.getShortTranslationKey());
        int labelY = rect.height() <= 16 ? rect.y() + 1 : rect.y() + 3;
        graphics.drawCenteredString(font, label, rect.x() + rect.width() / 2, labelY,
                damaged ? PixelUi.TEXT_DIM : PixelUi.TEXT);
        PixelUi.drawTinyCentered(graphics, compactPair(hp, max), rect.x() + rect.width() / 2,
                labelY + 9, damaged ? PixelUi.TEXT_DIM : 0xFFF0F2F2);
        if (fractured) {
            drawFractureMark(graphics, rect.right() - 7, rect.y() + 2);
        }
        if (damaged) {
            graphics.fill(rect.right() - 5, rect.y() + 2, rect.right() - 2, rect.y() + 3,
                    PixelUi.DANGER);
            graphics.fill(rect.right() - 4, rect.y() + 1, rect.right() - 3, rect.y() + 4,
                    PixelUi.DANGER);
        }
    }

    private static void drawCompactLegend(GuiGraphics graphics, Font font, PlayerHealth health,
                                          int x, int y, int width) {
        int damagedCount = 0;
        int fractureCount = 0;
        for (BodyPart part : BodyPart.all()) {
            if (health.isBlackedOut(part)) damagedCount++;
            if (health.hasFracture(part)) fractureCount++;
        }
        graphics.fill(x + 4, y + 132, x + width - 4, y + 133, PixelUi.BORDER_DARK);
        int cursor = x + 6;
        graphics.fill(cursor + 2, y + 138, cursor + 5, y + 139, PixelUi.DANGER);
        graphics.fill(cursor + 3, y + 137, cursor + 4, y + 140, PixelUi.DANGER);
        cursor += 7;
        Component damagedLabel = Component.translatable("survival.escapefromblockov.hud.damaged");
        graphics.drawString(font, damagedLabel, cursor, y + 136,
                damagedCount > 0 ? PixelUi.DANGER : PixelUi.TEXT_DIM, false);
        cursor += font.width(damagedLabel) + 2;
        PixelUi.drawTiny(graphics, Integer.toString(damagedCount), cursor, y + 138,
                damagedCount > 0 ? PixelUi.TEXT : PixelUi.TEXT_DIM);
        cursor += 9;
        drawFractureMark(graphics, cursor, y + 136);
        cursor += 7;
        Component fractureLabel = Component.translatable("survival.escapefromblockov.hud.fracture");
        graphics.drawString(font, fractureLabel, cursor, y + 136,
                fractureCount > 0 ? PixelUi.WARNING : PixelUi.TEXT_DIM, false);
        cursor += font.width(fractureLabel) + 2;
        PixelUi.drawTiny(graphics, Integer.toString(fractureCount), cursor, y + 138,
                fractureCount > 0 ? PixelUi.WARNING : PixelUi.TEXT_DIM);
    }

    private static void drawCompactArmor(GuiGraphics graphics, Font font, Player player,
                                         int x, int y, int width) {
        graphics.fill(x + 4, y + 148, x + width - 4, y + 149, PixelUi.BORDER_DARK);
        int armor = player.getArmorValue();
        graphics.drawString(font, Component.translatable("survival.escapefromblockov.hud.armor"),
                x + 6, y + 152, armor > 0 ? PixelUi.TEXT : PixelUi.TEXT_DIM, false);
        PixelUi.drawTiny(graphics, Integer.toString(armor), x + 32, y + 155,
                armor > 0 ? PixelUi.ACCENT : PixelUi.TEXT_DIM);

        long current = 0L;
        long max = 0L;
        for (ItemStack stack : player.getInventory().armor) {
            if (!stack.isEmpty() && stack.isDamageableItem() && stack.getMaxDamage() > 0) {
                current += Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
                max += stack.getMaxDamage();
            }
        }
        String durability = max > 0L ? Math.round(100.0F * current / max) + "%" : "--";
        graphics.drawString(font, Component.translatable("survival.escapefromblockov.hud.durability"),
                x + 48, y + 152, max > 0L ? PixelUi.TEXT_DIM : PixelUi.TEXT_FAINT, false);
        PixelUi.drawTinyRight(graphics, durability, x + width - 6, y + 155,
                max > 0L ? PixelUi.INFO : PixelUi.TEXT_FAINT);
    }

    private static String compactPair(float current, float max) {
        return String.format(Locale.ROOT, "%.0f/%.0f",
                Math.ceil(Math.max(0.0F, current)), Math.ceil(Math.max(0.0F, max)));
    }

    /**
     * Computes the two non-overlapping regions without drawing. The equipment strip is placed
     * against the bottom edge and dropped cleanly when the supplied height is too short for it.
     */
    public static Layout layout(int x, int y, int width, int height) {
        int equipmentHeight = Math.min(EQUIPMENT_HEIGHT, Math.max(0, height - 170));
        if (equipmentHeight < 42) {
            equipmentHeight = 0;
        }
        int equipmentY = height <= 0 ? y : y + height - PADDING + 2 - equipmentHeight;
        int statusHeight = Math.max(0, (equipmentHeight > 0 ? equipmentY - 3 : y + height - PADDING)
                - (y + PADDING));
        Bounds status = new Bounds(x + PADDING - 2, y + PADDING - 2,
                Math.max(0, width - (PADDING - 2) * 2), statusHeight);
        Bounds equipment = equipmentHeight > 0
                ? new Bounds(x + PADDING - 2, equipmentY,
                        Math.max(0, width - (PADDING - 2) * 2), equipmentHeight)
                : new Bounds(x, y, 0, 0);
        return new Layout(status, equipment);
    }

    /**
     * Draws the full survival and equipment panel. Returns the exact regions used.
     */
    public static Layout render(GuiGraphics graphics, Player player,
                                int x, int y, int width, int height) {
        Layout layout = layout(x, y, width, height);
        if (player == null || width < MIN_WIDTH || height < 190) {
            return layout;
        }

        PixelUi.panel(graphics, x, y, width, height);
        Font font = net.minecraft.client.Minecraft.getInstance().font;
        PlayerHealth health = HealthApi.getData(player);
        int innerX = x + PADDING;
        int innerWidth = width - PADDING * 2;

        drawHeader(graphics, font, health, innerX, y + 5, innerWidth);
        drawMetrics(graphics, font, player, innerX, y + 22, innerWidth);
        drawBodyFigure(graphics, font, health, x + width / 2, y + BODY_TOP_OFFSET);
        drawStatusLegend(graphics, font, health, innerX, y + 146, innerWidth);

        if (!layout.equipment().isEmpty()) {
            drawEquipmentSummary(graphics, font, player, layout.equipment());
        }
        return layout;
    }

    /** Draws the panel at its recommended dimensions. */
    public static Layout render(GuiGraphics graphics, Player player, int x, int y) {
        return render(graphics, player, x, y, RECOMMENDED_WIDTH, RECOMMENDED_HEIGHT);
    }

    private static void drawHeader(GuiGraphics graphics, Font font, PlayerHealth health,
                                   int x, int y, int width) {
        drawHealthIcon(graphics, x, y + 1);
        graphics.drawString(font, Component.translatable("survival.escapefromblockov.hud.title"),
                x + 13, y, PixelUi.TEXT, true);
        String total = formatPair(health.getTotalHp(), health.getTotalMaxHp());
        graphics.drawString(font, total, x + width - font.width(total), y,
                healthColor(health.getHealthRatio(), health.isVitalPartDead()), true);
        graphics.fill(x, y + 11, x + width, y + 12, PixelUi.BORDER_DARK);
        PixelUi.bar(graphics, x, y + 13, width, 3, health.getHealthRatio(),
                healthColor(health.getHealthRatio(), false), PixelUi.PANEL_DEEP);
    }

    private static void drawMetrics(GuiGraphics graphics, Font font, Player player,
                                    int x, int y, int width) {
        int metricWidth = (width - METRIC_GAP * 2) / 3;
        drawMetric(graphics, font, x, y, metricWidth, "stamina", StaminaApi.getRatio(player),
                StaminaApi.getCurrent(player), StaminaApi.getMax(player), COLOR_STAMINA);
        int waterX = x + metricWidth + METRIC_GAP;
        drawMetric(graphics, font, waterX, y, metricWidth, "hydration", SurvivalApi.getThirstRatio(player),
                SurvivalApi.getThirst(player), SurvivalApi.getMaxThirst(player), COLOR_WATER);
        int foodX = x + (metricWidth + METRIC_GAP) * 2;
        drawMetric(graphics, font, foodX, y, metricWidth, "hunger", SurvivalApi.getHungerRatio(player),
                SurvivalApi.getNormalizedHunger(player), SurvivalApi.NORMALIZED_MAX_HUNGER, COLOR_FOOD);
    }

    private static void drawMetric(GuiGraphics graphics, Font font, int x, int y, int width,
                                   String key, float ratio, float current, float max, int accent) {
        PixelUi.section(graphics, x, y, width, METRIC_HEIGHT);
        drawMetricIcon(graphics, key, x + 4, y + 4, accent);
        String value = formatPair(current, max);
        graphics.drawString(font, value, x + 18, y + 4,
                ratio <= 0.2F ? COLOR_DANGER : PixelUi.TEXT, true);
        graphics.drawString(font, Component.translatable(
                        "survival.escapefromblockov.hud." + key + ".short"),
                x + 4, y + 15, PixelUi.TEXT_DIM, false);
        PixelUi.bar(graphics, x + 3, y + 25, width - 6, 3, ratio,
                ratio <= 0.2F ? COLOR_DANGER : accent, PixelUi.PANEL_DEEP);
    }

    private static void drawBodyFigure(GuiGraphics graphics, Font font, PlayerHealth health,
                                       int centerX, int topY) {
        int chestY = topY + HEAD_H + PART_GAP;
        int stomachY = chestY + TORSO_H + PART_GAP;
        int legsY = stomachY + STOMACH_H + PART_GAP;
        int left = centerX - BODY_W / 2;

        drawPartCell(graphics, font, health, BodyPart.HEAD,
                centerX - HEAD_W / 2, topY, HEAD_W, HEAD_H);
        drawPartCell(graphics, font, health, BodyPart.THORAX,
                centerX - TORSO_W / 2, chestY, TORSO_W, TORSO_H);
        drawPartCell(graphics, font, health, BodyPart.STOMACH,
                centerX - TORSO_W / 2, stomachY, TORSO_W, STOMACH_H);
        drawPartCell(graphics, font, health, BodyPart.LEFT_ARM,
                left, chestY, ARM_W, ARM_H);
        drawPartCell(graphics, font, health, BodyPart.RIGHT_ARM,
                left + ARM_W + PART_GAP + TORSO_W + PART_GAP, chestY, ARM_W, ARM_H);
        drawPartCell(graphics, font, health, BodyPart.LEFT_LEG,
                centerX - LEG_W - PART_GAP / 2, legsY, LEG_W, LEG_H);
        drawPartCell(graphics, font, health, BodyPart.RIGHT_LEG,
                centerX + PART_GAP / 2, legsY, LEG_W, LEG_H);
    }

    private static void drawPartCell(GuiGraphics graphics, Font font, PlayerHealth health,
                                     BodyPart part, int x, int y, int width, int height) {
        float hp = health.getHp(part);
        float max = health.getMaxHp(part);
        boolean damaged = health.isBlackedOut(part);
        boolean fractured = health.hasFracture(part);

        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, PixelUi.BORDER_DARK);
        graphics.fill(x, y, x + width, y + height, healthColor(hp / max, damaged));
        if (damaged) {
            graphics.renderOutline(x, y, width, height, COLOR_DANGER);
        } else if (fractured) {
            graphics.renderOutline(x, y, width, height, PixelUi.WARNING);
        }
        if (damaged && fractured) {
            drawFractureMark(graphics, x + width - 6, y + 1);
        }

        Component label = Component.translatable(part.getShortTranslationKey());
        String value = formatPair(hp, max);
        int labelY = height <= 16 ? y : y + Math.max(1, (height - 18) / 2);
        graphics.drawCenteredString(font, label, x + width / 2, labelY,
                damaged ? PixelUi.TEXT_DIM : PixelUi.TEXT);
        graphics.drawCenteredString(font, value, x + width / 2, labelY + 9,
                damaged ? PixelUi.TEXT_DIM : PixelUi.TEXT);
    }

    private static void drawStatusLegend(GuiGraphics graphics, Font font, PlayerHealth health,
                                         int x, int y, int width) {
        int damagedCount = 0;
        int fractureCount = 0;
        for (BodyPart part : BodyPart.all()) {
            if (health.isBlackedOut(part)) damagedCount++;
            if (health.hasFracture(part)) fractureCount++;
        }
        graphics.fill(x, y - 3, x + width, y - 2, PixelUi.BORDER_DARK);
        int cursor = x;
        graphics.fill(cursor, y + 4, cursor + 6, y + 6, COLOR_DANGER);
        graphics.fill(cursor, y + 4, cursor + 2, y + 9, COLOR_DANGER);
        graphics.fill(cursor + 4, y + 4, cursor + 6, y + 9, COLOR_DANGER);
        graphics.fill(cursor + 2, y + 6, cursor + 4, y + 7, COLOR_DANGER);
        cursor += 9;
        String damagedText = Component.translatable("survival.escapefromblockov.hud.damaged")
                .getString() + " " + damagedCount;
        graphics.drawString(font, damagedText, cursor, y + 1,
                damagedCount > 0 ? COLOR_DANGER : PixelUi.TEXT_DIM, false);
        cursor += font.width(damagedText) + 12;
        drawFractureMark(graphics, cursor, y + 2);
        cursor += 8;
        String fractureText = Component.translatable("survival.escapefromblockov.hud.fracture")
                .getString() + " " + fractureCount;
        graphics.drawString(font, fractureText, cursor, y + 1,
                fractureCount > 0 ? PixelUi.WARNING : PixelUi.TEXT_DIM, false);
    }

    private static void drawEquipmentSummary(GuiGraphics graphics, Font font, Player player,
                                             Bounds bounds) {
        int x = bounds.x();
        int y = bounds.y();
        int width = bounds.width();
        graphics.fill(x, y, x + width, y + 1, PixelUi.BORDER);
        graphics.drawString(font, Component.translatable("survival.escapefromblockov.hud.equipment"),
                x, y + 5, PixelUi.TEXT, true);

        int slotSize = 20;
        int gap = 3;
        int slotsX = x + 2;
        int slotsY = y + 20;
        var armor = player.getInventory().armor;
        long currentDurability = 0L;
        long maxDurability = 0L;
        for (int slot = 0; slot < 4; slot++) {
            ItemStack stack = armor.get(3 - slot);
            int slotX = slotsX + slot * (slotSize + gap);
            PixelUi.slot(graphics, slotX, slotsY, slotSize, !stack.isEmpty(), false);
            if (stack.isEmpty()) {
                drawArmorGlyph(graphics, slot, slotX + 6, slotsY + 5);
            } else {
                graphics.renderItem(stack, slotX + 2, slotsY + 2);
                graphics.renderItemDecorations(font, stack, slotX + 2, slotsY + 2);
                if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
                    currentDurability += Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
                    maxDurability += stack.getMaxDamage();
                }
            }
        }

        int summaryX = slotsX + 4 * slotSize + 3 * gap + 7;
        if (summaryX + 34 <= x + width) {
            int armorValue = player.getArmorValue();
            String armorText = Component.translatable("survival.escapefromblockov.hud.armor")
                    .getString() + " " + armorValue;
            graphics.drawString(font, armorText, summaryX, y + 20,
                    armorValue > 0 ? PixelUi.TEXT : PixelUi.TEXT_DIM, true);
            String durability = maxDurability > 0
                    ? Component.translatable("survival.escapefromblockov.hud.durability").getString()
                            + " " + Math.round(100.0F * currentDurability / maxDurability) + "%"
                    : Component.translatable("survival.escapefromblockov.hud.no_armor").getString();
            graphics.drawString(font, durability, summaryX, y + 31,
                    maxDurability > 0 ? PixelUi.ACCENT : PixelUi.TEXT_DIM, false);
        }
    }

    private static void drawHealthIcon(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y + 2, x + 9, y + 8, COLOR_DANGER);
        graphics.fill(x + 2, y, x + 7, y + 10, COLOR_DANGER);
        graphics.fill(x + 3, y + 4, x + 6, y + 6, PixelUi.TEXT);
    }

    private static void drawMetricIcon(GuiGraphics graphics, String key,
                                       int x, int y, int color) {
        switch (key) {
            case "stamina" -> {
                graphics.fill(x + 5, y, x + 8, y + 4, color);
                graphics.fill(x + 2, y + 3, x + 7, y + 6, color);
                graphics.fill(x + 3, y + 5, x + 6, y + 8, color);
                graphics.fill(x + 1, y + 7, x + 4, y + 10, color);
            }
            case "hydration" -> {
                graphics.fill(x + 5, y, x + 7, y + 3, color);
                graphics.fill(x + 3, y + 2, x + 9, y + 7, color);
                graphics.fill(x + 2, y + 5, x + 10, y + 9, color);
                graphics.fill(x + 4, y + 8, x + 8, y + 10, color);
                graphics.fill(x + 4, y + 4, x + 5, y + 6, PixelUi.HIGHLIGHT);
            }
            default -> {
                graphics.fill(x + 2, y + 2, x + 9, y + 8, color);
                graphics.fill(x + 1, y + 4, x + 10, y + 7, color);
                graphics.fill(x + 8, y + 6, x + 11, y + 8, PixelUi.TEXT);
                graphics.fill(x + 10, y + 7, x + 12, y + 9, PixelUi.TEXT);
            }
        }
    }

    private static void drawFractureMark(GuiGraphics graphics, int x, int y) {
        graphics.fill(x + 3, y, x + 5, y + 2, PixelUi.WARNING);
        graphics.fill(x + 1, y + 2, x + 4, y + 4, PixelUi.WARNING);
        graphics.fill(x + 2, y + 4, x + 5, y + 6, PixelUi.WARNING);
        graphics.fill(x, y + 5, x + 3, y + 7, PixelUi.WARNING);
    }

    private static void drawArmorGlyph(GuiGraphics graphics, int slot, int x, int y) {
        int dim = PixelUi.BORDER;
        if (slot == 0) { // helmet
            graphics.fill(x + 2, y, x + 7, y + 2, dim);
            graphics.fill(x, y + 2, x + 9, y + 7, dim);
            graphics.fill(x + 2, y + 5, x + 7, y + 7, COLOR_MARK);
        } else if (slot == 1) { // chest
            graphics.fill(x, y, x + 9, y + 8, dim);
            graphics.fill(x, y, x + 2, y + 3, dim);
            graphics.fill(x + 7, y, x + 9, y + 3, dim);
            graphics.fill(x + 3, y + 2, x + 6, y + 6, COLOR_MARK);
        } else if (slot == 2) { // leggings
            graphics.fill(x + 1, y, x + 8, y + 3, dim);
            graphics.fill(x + 1, y + 2, x + 4, y + 9, dim);
            graphics.fill(x + 5, y + 2, x + 8, y + 9, dim);
        } else { // boots
            graphics.fill(x + 1, y, x + 4, y + 6, dim);
            graphics.fill(x + 5, y, x + 8, y + 4, dim);
            graphics.fill(x, y + 5, x + 9, y + 9, dim);
        }
    }

    private static String formatPair(float current, float max) {
        return String.format(Locale.ROOT, "%.0f/%.0f",
                Math.ceil(Math.max(0.0F, current)), Math.ceil(Math.max(0.0F, max)));
    }

    private static int healthColor(float ratio, boolean disabled) {
        if (disabled || ratio <= 0.0F) return COLOR_DEAD;
        if (ratio > 0.75F) return COLOR_SAFE;
        if (ratio > 0.50F) return COLOR_WARN;
        if (ratio > 0.25F) return 0xFFD27B45;
        return COLOR_DANGER;
    }
}
