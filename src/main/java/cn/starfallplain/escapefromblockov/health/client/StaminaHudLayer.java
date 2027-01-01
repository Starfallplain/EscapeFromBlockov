package cn.starfallplain.escapefromblockov.health.client;

import cn.starfallplain.escapefromblockov.stamina.StaminaApi;
import cn.starfallplain.escapefromblockov.ui.PixelUi;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Compact pixel stamina readout placed above the vanilla hotbar. */
public final class StaminaHudLayer {
    private static final int WIDTH = 132;
    private static final int HEIGHT = 29;
    private static final int HOTBAR_WIDTH = 182;

    private StaminaHudLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || minecraft.screen != null || player.isSpectator()) return;

        int guiWidth = graphics.guiWidth();
        int guiHeight = graphics.guiHeight();
        int hotbarLeft = (guiWidth - HOTBAR_WIDTH) / 2;
        int hotbarRight = hotbarLeft + HOTBAR_WIDTH;
        int x = hotbarRight + 6;
        int y = guiHeight - 50;
        if (x + WIDTH > guiWidth - 2) {
            // 窄窗口没有右侧空间时，移到快捷栏正上方并留出固定间隙。
            x = Math.max(2, (guiWidth - WIDTH) / 2);
            y = Math.max(2, guiHeight - 22 - HEIGHT - 6);
        }

        PixelUi.panel(graphics, x, y, WIDTH, HEIGHT);
        float ratio = StaminaApi.getRatio(player);
        int barX = x + 28;
        int barWidth = WIDTH - 34;
        PixelUi.bar(graphics, barX, y + 4, barWidth, 7, ratio,
                ratio <= 0.2F ? PixelUi.DANGER : PixelUi.ACCENT, PixelUi.BORDER_DARK);
        graphics.drawString(minecraft.font, Component.translatable("stamina.escapefromblockov.hud.stamina"),
                x + 5, y + 4, PixelUi.TEXT, true);
        float foodRatio = player.getFoodData().getFoodLevel() / 20.0F;
        PixelUi.bar(graphics, barX, y + 16, barWidth, 7, foodRatio,
                foodRatio <= 0.2F ? PixelUi.DANGER : PixelUi.WARNING, PixelUi.BORDER_DARK);
        graphics.drawString(minecraft.font, Component.translatable("stamina.escapefromblockov.hud.food"),
                x + 5, y + 16, PixelUi.TEXT, true);
    }
}
