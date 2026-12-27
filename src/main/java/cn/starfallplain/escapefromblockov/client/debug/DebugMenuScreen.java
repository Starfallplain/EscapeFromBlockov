package cn.starfallplain.escapefromblockov.client.debug;

import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import cn.starfallplain.escapefromblockov.health.client.DebugCapture;
import cn.starfallplain.escapefromblockov.health.client.HealthClientState;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionRequest;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionType;
import cn.starfallplain.escapefromblockov.stamina.StaminaApi;
import cn.starfallplain.escapefromblockov.survival.SurvivalApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Small client-only tools screen opened by Alt+V. */
public final class DebugMenuScreen extends Screen {
    private final Screen parent;

    public DebugMenuScreen(Screen parent) {
        super(Component.literal("Escape From Blockov 调试菜单"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = width / 2 - 110;
        int y = height / 2 - 48;

        addRenderableWidget(Button.builder(Component.literal("截取当前界面"), button ->
                DebugCapture.captureUi(Minecraft.getInstance())).bounds(x, y, 220, 20).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.literal("切换健康 HUD"), button -> {
            HealthClientState.toggleHud();
            button.setMessage(Component.literal("健康 HUD："
                    + (HealthClientState.isHudVisible() ? "开启" : "关闭")));
        }).bounds(x, y, 220, 20).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.literal("打开战术装备页"), button -> {
            if (minecraft.getConnection() != null) {
                PacketDistributor.sendToServer(new QuickActionRequest(QuickActionType.OPEN_TACTICAL.id()));
            }
        }).bounds(x, y, 220, 20).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.literal("关闭"), button -> onClose())
                .bounds(x, y, 220, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 92, 0xFFFFFF);
        if (minecraft.player != null) {
            float health = HealthApi.getTotalHp(minecraft.player);
            float maxHealth = HealthApi.getTotalMaxHp(minecraft.player);
            String status = String.format("生命 %.1f/%.1f   体力 %.0f/%.0f   饥饿 %d/20   饮水 %.0f/%.0f",
                    health, maxHealth,
                    StaminaApi.getCurrent(minecraft.player), StaminaApi.getMax(minecraft.player),
                    SurvivalApi.getHunger(minecraft.player),
                    SurvivalApi.getThirst(minecraft.player), SurvivalApi.getMaxThirst(minecraft.player));
            graphics.drawCenteredString(font, Component.literal(status), width / 2, height / 2 - 72, 0xB8C7D9);
            String position = String.format("坐标 %.1f, %.1f, %.1f   冲刺 %s",
                    minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ(),
                    minecraft.player.isSprinting() ? "是" : "否");
            graphics.drawCenteredString(font, Component.literal(position), width / 2, height / 2 - 60, 0x8D9AAA);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
