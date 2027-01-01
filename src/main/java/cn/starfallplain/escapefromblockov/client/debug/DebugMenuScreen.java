package cn.starfallplain.escapefromblockov.client.debug;

import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.StatusType;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import cn.starfallplain.escapefromblockov.health.client.DebugCapture;
import cn.starfallplain.escapefromblockov.health.client.HealthClientState;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionRequest;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionType;
import cn.starfallplain.escapefromblockov.stamina.StaminaApi;
import cn.starfallplain.escapefromblockov.survival.SurvivalApi;
import cn.starfallplain.escapefromblockov.ui.ClientUiContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client-only diagnostics screen opened by Alt+V. */
public final class DebugMenuScreen extends Screen {
    private static final int PANEL_MAX_WIDTH = 760;
    private static final int PANEL_MAX_HEIGHT = 470;
    private static final int TITLE_HEIGHT = 30;
    private static final int TAB_HEIGHT = 20;
    private static final int BUTTON_HEIGHT = 20;
    private static final int GAP = 4;

    private enum Tab {
        OVERVIEW("概览"),
        HEALTH("健康"),
        INJURY("受伤"),
        SURVIVAL("生存"),
        TOOLS("工具");

        private final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    private record ActionSpec(String label, Runnable action) {}

    private final Screen parent;
    private Tab activeTab = Tab.OVERVIEW;
    private BodyPart selectedPart = BodyPart.RIGHT_LEG;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int contentTop;
    private int contentBottom;

    public DebugMenuScreen(Screen parent) {
        super(Component.literal("Escape From Blockov 调试菜单"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int margin = Math.max(4, Math.min(16, width / 20));
        panelWidth = Math.max(100, Math.min(PANEL_MAX_WIDTH, width - margin * 2));
        panelHeight = Math.max(100, Math.min(PANEL_MAX_HEIGHT, height - margin * 2));
        panelLeft = (width - panelWidth) / 2;
        panelTop = Math.max(2, (height - panelHeight) / 2);

        Tab[] tabs = Tab.values();
        int tabColumns = Math.max(1, Math.min(tabs.length, panelWidth / 92));
        int tabWidth = Math.max(32, (panelWidth - GAP * (tabColumns - 1)) / tabColumns);
        int tabY = panelTop + TITLE_HEIGHT;
        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            int column = i % tabColumns;
            int row = i / tabColumns;
            Button button = Button.builder(Component.literal(tab.label), ignored -> {
                        activeTab = tab;
                        refreshScreen();
                    })
                    .bounds(panelLeft + column * (tabWidth + GAP),
                            tabY + row * (TAB_HEIGHT + GAP), tabWidth, TAB_HEIGHT)
                    .build();
            button.active = tab != activeTab;
            addRenderableWidget(button);
        }
        int tabRows = (tabs.length + tabColumns - 1) / tabColumns;
        contentTop = tabY + tabRows * (TAB_HEIGHT + GAP) + 4;
        contentBottom = panelTop + panelHeight - 6;

        switch (activeTab) {
            case OVERVIEW -> buildOverviewButtons();
            case HEALTH -> buildHealthButtons();
            case INJURY -> buildInjuryButtons();
            case SURVIVAL -> buildSurvivalButtons();
            case TOOLS -> buildToolButtons();
        }
    }

    private void refreshScreen() {
        clearWidgets();
        init();
    }

    private void buildOverviewButtons() {
        addActionGrid(new ActionSpec[]{
                new ActionSpec("重置健康满血", () -> sendAction(DebugActionPayload.Action.RESET_HEALTH, false)),
                new ActionSpec("体力回满", () -> sendAction(DebugActionPayload.Action.REFILL_STAMINA, false)),
                new ActionSpec("饥饿/饮水回满",
                        () -> sendAction(DebugActionPayload.Action.REFILL_SURVIVAL, false)),
                new ActionSpec("打开/重开战术页", this::openTactical),
                new ActionSpec("3 秒后截图", this::captureAfterClosing),
                new ActionSpec("立即截图", () -> DebugCapture.captureUi(minecraft)),
                new ActionSpec("关闭", this::onClose)
        });
    }

    private void buildHealthButtons() {
        addActionGrid(new ActionSpec[]{
                new ActionSpec("切换选中部位：" + partLabel(selectedPart), () -> {
                    selectedPart = cyclePart();
                    refreshScreen();
                }),
                new ActionSpec("治疗全部部位",
                        () -> sendAction(DebugActionPayload.Action.HEAL_ALL, false)),
                new ActionSpec("重置健康与状态",
                        () -> sendAction(DebugActionPayload.Action.RESET_HEALTH, false)),
                new ActionSpec("选中部位 -30 HP",
                        () -> sendAction(DebugActionPayload.Action.DAMAGE_PART, true)),
                new ActionSpec("选中部位上限 -20",
                        () -> sendAction(DebugActionPayload.Action.REDUCE_MAX_HP, true)),
                new ActionSpec("选中部位上限 +20",
                        () -> sendAction(DebugActionPayload.Action.RESTORE_MAX_HP, true)),
                new ActionSpec("关闭", this::onClose)
        });
    }

    private void buildInjuryButtons() {
        addActionGrid(new ActionSpec[]{
                new ActionSpec("切换选中部位：" + partLabel(selectedPart), () -> {
                    selectedPart = cyclePart();
                    refreshScreen();
                }),
                new ActionSpec("选中部位：骨折",
                        () -> sendAction(DebugActionPayload.Action.FRACTURE_PART, true)),
                new ActionSpec("选中部位：大出血",
                        () -> sendAction(DebugActionPayload.Action.MAJOR_BLEED_PART, true)),
                new ActionSpec("选中部位：小出血",
                        () -> sendAction(DebugActionPayload.Action.MINOR_BLEED_PART, true)),
                new ActionSpec("选中部位：-30 HP",
                        () -> sendAction(DebugActionPayload.Action.DAMAGE_PART, true)),
                new ActionSpec("清除全部受伤状态",
                        () -> sendAction(DebugActionPayload.Action.CLEAR_STATUSES, false)),
                new ActionSpec("关闭", this::onClose)
        });
    }

    private void buildSurvivalButtons() {
        addActionGrid(new ActionSpec[]{
                new ActionSpec("体力回满",
                        () -> sendAction(DebugActionPayload.Action.REFILL_STAMINA, false)),
                new ActionSpec("体力清零",
                        () -> sendAction(DebugActionPayload.Action.DEPLETE_STAMINA, false)),
                new ActionSpec("饥饿/饮水回满",
                        () -> sendAction(DebugActionPayload.Action.REFILL_SURVIVAL, false)),
                new ActionSpec("饥饿/饮水清零",
                        () -> sendAction(DebugActionPayload.Action.DEPLETE_SURVIVAL, false)),
                new ActionSpec("关闭", this::onClose)
        });
    }

    private void buildToolButtons() {
        addActionGrid(new ActionSpec[]{
                new ActionSpec("对局管理", () -> minecraft.setScreen(new RaidAdminScreen(this))),
                new ActionSpec("打开/重开战术页", this::openTactical),
                new ActionSpec("立即截图（含菜单）", () -> DebugCapture.captureUi(minecraft)),
                new ActionSpec("3 秒后截图（返回界面）", this::captureAfterClosing),
                new ActionSpec("健康 HUD：" + (HealthClientState.isHudVisible() ? "开启" : "关闭"), () -> {
                    HealthClientState.toggleHud();
                    refreshScreen();
                }),
                new ActionSpec("关闭", this::onClose)
        });
    }

    private void addActionGrid(ActionSpec[] specs) {
        int columns = panelWidth >= 430 ? 2 : 1;
        int availableHeight = Math.max(BUTTON_HEIGHT, contentBottom - contentTop);
        int buttonRowsFit = Math.max(1, availableHeight / (BUTTON_HEIGHT + GAP));
        while (columns < specs.length
                && (specs.length + columns - 1) / columns > buttonRowsFit
                && panelWidth / (columns + 1) >= 56) {
            columns++;
        }
        int buttonWidth = Math.max(24, (panelWidth - GAP * (columns - 1)) / columns);
        int rows = (specs.length + columns - 1) / columns;
        int gridHeight = rows * (BUTTON_HEIGHT + GAP) - GAP;
        int startY = Math.max(contentTop, contentBottom - gridHeight);
        for (int i = 0; i < specs.length; i++) {
            int column = i % columns;
            int row = i / columns;
            ActionSpec spec = specs[i];
            Button button = Button.builder(Component.literal(spec.label), ignored -> spec.action().run())
                    .bounds(panelLeft + column * (buttonWidth + GAP),
                            startY + row * (BUTTON_HEIGHT + GAP),
                            buttonWidth, BUTTON_HEIGHT)
                    .build();
            addRenderableWidget(button);
        }
    }

    private void sendAction(DebugActionPayload.Action action, boolean includePart) {
        if (!ClientUiContext.isGameplaySession(minecraft)) return;
        PacketDistributor.sendToServer(new DebugActionPayload(
                action.id(), includePart ? selectedPart.getId() : ""));
    }

    private void openTactical() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ClientUiContext.isGameplaySession(minecraft)) return;
        minecraft.setScreen(null);
        PacketDistributor.sendToServer(new QuickActionRequest(QuickActionType.OPEN_TACTICAL.id()));
    }

    private void captureAfterClosing() {
        Minecraft minecraft = Minecraft.getInstance();
        DebugClientEvents.scheduleScreenshot(3 * 20);
        minecraft.setScreen(parent);
    }

    private BodyPart cyclePart() {
        BodyPart[] parts = BodyPart.all();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] == selectedPart) {
                return parts[(i + 1) % parts.length];
            }
        }
        return parts[0];
    }

    private static String partLabel(BodyPart part) {
        return switch (part) {
            case HEAD -> "头部";
            case THORAX -> "胸部";
            case STOMACH -> "胃部";
            case LEFT_ARM -> "左臂";
            case RIGHT_ARM -> "右臂";
            case LEFT_LEG -> "左腿";
            case RIGHT_LEG -> "右腿";
        };
    }

    private static String statusLabel(StatusType type) {
        return switch (type) {
            case WOUND -> "创口";
            case MINOR_BLEEDING -> "小出血";
            case MAJOR_BLEEDING -> "大出血";
            case FRACTURE -> "骨折";
        };
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        int panelRight = panelLeft + panelWidth;
        int panelBottom = panelTop + panelHeight;
        graphics.fill(panelLeft - 1, panelTop - 1, panelRight + 1, panelBottom + 1, 0xD80A0D12);
        graphics.fill(panelLeft, panelTop, panelRight, panelBottom, 0xF0181C24);
        graphics.fill(panelLeft, panelTop, panelRight, panelTop + TITLE_HEIGHT - 2, 0xFF263041);
        graphics.drawString(font, title, panelLeft + 10, panelTop + 8, 0xFFFFFFFF, false);
        String hint = "Alt+V 开关";
        graphics.drawString(font, hint, panelRight - font.width(hint) - 10, panelTop + 8, 0xFF9AAABD, false);

        int textX = panelLeft + 10;
        int textWidth = Math.max(40, panelWidth - 20);
        if (minecraft.player != null) {
            switch (activeTab) {
                case OVERVIEW -> renderOverview(graphics, textX, contentTop, textWidth);
                case HEALTH -> renderHealthDetails(graphics, textX, contentTop, textWidth);
                case INJURY -> renderInjuryDetails(graphics, textX, contentTop, textWidth);
                case SURVIVAL -> renderSurvivalDetails(graphics, textX, contentTop, textWidth);
                case TOOLS -> renderToolDetails(graphics, textX, contentTop, textWidth);
            }
        }
    }

    private void renderOverview(GuiGraphics graphics, int x, int y, int maxWidth) {
        var player = minecraft.player;
        String totals = String.format(Locale.ROOT,
                "生命 %.1f/%.1f   体力 %.1f/%.1f   饥饿 %d/%d   饮水 %.1f/%.1f",
                HealthApi.getTotalHp(player), HealthApi.getTotalMaxHp(player),
                StaminaApi.getCurrent(player), StaminaApi.getMax(player),
                SurvivalApi.getHunger(player), SurvivalApi.VANILLA_MAX_FOOD,
                SurvivalApi.getThirst(player), SurvivalApi.getMaxThirst(player));
        y = drawWrapped(graphics, totals, x, y, maxWidth, 0xFFB8C7D9);
        y = drawWrapped(graphics, "受伤状态：" + injuriesSummary(player, false),
                x, y, maxWidth, 0xFFFFD37A);
        y = drawWrapped(graphics, windowSummary(), x, y, maxWidth, 0xFF9CC7E8);
        String parentName = parent == null ? "无" : parent.getClass().getSimpleName();
        drawWrapped(graphics, "返回界面：" + parentName, x, y, maxWidth, 0xFF8D9AAA);
    }

    private void renderHealthDetails(GuiGraphics graphics, int x, int y, int maxWidth) {
        var player = minecraft.player;
        y = drawWrapped(graphics, String.format(Locale.ROOT,
                        "总生命 %.1f/%.1f   疼痛：%s（剩余 %d tick）",
                        HealthApi.getTotalHp(player), HealthApi.getTotalMaxHp(player),
                        HealthApi.isInPain(player) ? "是" : "否", HealthApi.getPainTicks(player)),
                x, y, maxWidth, 0xFFE5EDF7);
        for (BodyPart part : BodyPart.all()) {
            if (y >= contentBottom) break;
            float penalty = HealthApi.getPartMaxHpPenalty(player, part);
            String penaltyText = penalty > 0.0F
                    ? String.format(Locale.ROOT, "  上限-%.0f", penalty)
                    : "";
            String line = String.format(Locale.ROOT, "%s %s %.1f/%.1f%s",
                    part == selectedPart ? ">" : " ",
                    partLabel(part),
                    HealthApi.getPartHp(player, part),
                    HealthApi.getPartMaxHp(player, part),
                    penaltyText);
            y = drawWrapped(graphics, line, x, y, maxWidth,
                    HealthApi.isBlackedOut(player, part) ? 0xFFFF7B72 : 0xFFD6E1EE);
        }
    }

    private void renderInjuryDetails(GuiGraphics graphics, int x, int y, int maxWidth) {
        var player = minecraft.player;
        y = drawWrapped(graphics, "选中部位：" + partLabel(selectedPart)
                        + "  " + String.format(Locale.ROOT, "%.1f/%.1f",
                        HealthApi.getPartHp(player, selectedPart), HealthApi.getPartMaxHp(player, selectedPart))
                        + (HealthApi.isBlackedOut(player, selectedPart) ? "  [损坏]" : ""),
                x, y, maxWidth, 0xFFFFD37A);
        y = drawWrapped(graphics, "全部受伤状态：" + injuriesSummary(player, true),
                x, y, maxWidth, 0xFFFFB86B);
        drawWrapped(graphics, "动作仅在单机房主或 OP 权限下生效。受伤按钮会直接修改服务端真实状态。",
                x, y, maxWidth, 0xFF8D9AAA);
    }

    private void renderSurvivalDetails(GuiGraphics graphics, int x, int y, int maxWidth) {
        var player = minecraft.player;
        y = drawWrapped(graphics, String.format(Locale.ROOT,
                        "体力 %.1f/%.1f   可起跑：%s   力竭：%s",
                        StaminaApi.getCurrent(player), StaminaApi.getMax(player),
                        StaminaApi.canStartSprinting(player) ? "是" : "否",
                        StaminaApi.isDepleted(player) ? "是" : "否"),
                x, y, maxWidth, 0xFFB8C7D9);
        y = drawWrapped(graphics, String.format(Locale.ROOT,
                        "饥饿 %d/%d（归一化 %.1f/%.0f）   饱和 %.1f",
                        SurvivalApi.getHunger(player), SurvivalApi.VANILLA_MAX_FOOD,
                        SurvivalApi.getNormalizedHunger(player), SurvivalApi.NORMALIZED_MAX_HUNGER,
                        player.getFoodData().getSaturationLevel()),
                x, y, maxWidth, 0xFFB8C7D9);
        drawWrapped(graphics, String.format(Locale.ROOT,
                        "饮水 %.1f/%.1f   脱水：%s   冲刺中：%s",
                        SurvivalApi.getThirst(player), SurvivalApi.getMaxThirst(player),
                        SurvivalApi.isDehydrated(player) ? "是" : "否",
                        player.isSprinting() ? "是" : "否"),
                x, y, maxWidth, 0xFFB8C7D9);
    }

    private void renderToolDetails(GuiGraphics graphics, int x, int y, int maxWidth) {
        var player = minecraft.player;
        y = drawWrapped(graphics, windowSummary(), x, y, maxWidth, 0xFF9CC7E8);
        y = drawWrapped(graphics, String.format(Locale.ROOT,
                        "坐标 %.1f, %.1f, %.1f   冲刺：%s   飞行：%s",
                        player.getX(), player.getY(), player.getZ(),
                        player.isSprinting() ? "是" : "否",
                        player.getAbilities().flying ? "是" : "否"),
                x, y, maxWidth, 0xFF8D9AAA);
        drawWrapped(graphics, "健康 HUD：" + (HealthClientState.isHudVisible() ? "开启" : "关闭")
                        + "   返回界面：" + (parent == null ? "无" : parent.getClass().getSimpleName()),
                x, y, maxWidth, 0xFF8D9AAA);
    }

    private String windowSummary() {
        return String.format(Locale.ROOT,
                "窗口 %d×%d   GUI缩放 %.1f   逻辑画面 %d×%d",
                minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(),
                minecraft.getWindow().getGuiScale(), width, height);
    }

    private static String injuriesSummary(net.minecraft.world.entity.player.Player player,
                                          boolean includeBlackout) {
        List<String> parts = new ArrayList<>();
        for (BodyPart part : BodyPart.all()) {
            List<String> statuses = new ArrayList<>();
            if (includeBlackout && HealthApi.isBlackedOut(player, part)) statuses.add("损坏");
            for (StatusType type : StatusType.values()) {
                if (HealthApi.hasStatus(player, part, type)) statuses.add(statusLabel(type));
            }
            if (!statuses.isEmpty()) {
                parts.add(partLabel(part) + "[" + String.join("/", statuses) + "]");
            }
        }
        if (HealthApi.isInPain(player)) parts.add("疼痛(" + HealthApi.getPainTicks(player) + ")");
        return parts.isEmpty() ? "无" : String.join("  ", parts);
    }

    private int drawWrapped(GuiGraphics graphics, String text, int x, int y, int maxWidth, int color) {
        if (y >= contentBottom) return y;
        for (String paragraph : text.split("\n")) {
            if (paragraph.isEmpty()) {
                y += 10;
                continue;
            }
            StringBuilder line = new StringBuilder();
            int offset = 0;
            while (offset < paragraph.length()) {
                int codePoint = paragraph.codePointAt(offset);
                String glyph = new String(Character.toChars(codePoint));
                offset += Character.charCount(codePoint);
                if (line.length() > 0 && font.width(line + glyph) > maxWidth) {
                    graphics.drawString(font, line.toString(), x, y, color, false);
                    y += 10;
                    if (y >= contentBottom) return y;
                    line.setLength(0);
                }
                line.append(glyph);
            }
            if (line.length() > 0) {
                graphics.drawString(font, line.toString(), x, y, color, false);
                y += 10;
            }
        }
        return y;
    }

    @Override
    public void onClose() {
        DebugClientEvents.cancelPendingScreenshot();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
