package cn.starfallplain.escapefromblockov.health.client;

import cn.starfallplain.escapefromblockov.health.HealthAttachments;
import cn.starfallplain.escapefromblockov.health.PlayerHealth;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * 创口/出血屏幕流血特效：任意部位带有“创口”“小出血”或“大出血”状态时，
 * 在屏幕四周绘制脉动的暗红色血晕与轻微整体泛红。
 * 严重程度：仅创口 &lt; 小出血 &lt; 大出血（脉动更快、颜色更重）。
 */
public final class WoundOverlayLayer {
    private static final int BANDS = 16;
    private static final int BAND_THICKNESS = 2;
    private static final int MAX_ALPHA = 140;
    private static final int TINT_ALPHA = 14;
    private static final int BLOOD_RGB = 0x8B0000;

    private WoundOverlayLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || minecraft.screen != null || player.isSpectator()) {
            return;
        }
        PlayerHealth health = player.getData(HealthAttachments.PLAYER_HEALTH.get());
        boolean majorBleeding = health.hasAnyMajorBleeding();
        boolean minorBleeding = health.hasAnyMinorBleeding();
        boolean wound = health.hasAnyWound();
        if (!majorBleeding && !minorBleeding && !wound) {
            return;
        }

        int width = graphics.guiWidth();
        int height = graphics.guiHeight();

        // 仅创口：原有强度；小出血：略强；大出血：更强且心跳更快
        long periodMs;
        float intensity;
        if (majorBleeding) {
            periodMs = 900L;
            intensity = 1.6F;
        } else if (minorBleeding) {
            periodMs = 1300L;
            intensity = 1.2F;
        } else {
            periodMs = 1600L;
            intensity = 1.0F;
        }

        // 呼吸式脉动，0.3 ~ 1.0
        float phase = (System.currentTimeMillis() % periodMs) / (float) periodMs;
        float pulse = 0.65F + 0.35F * Mth.sin(phase * (float) (Math.PI * 2.0));

        int tintAlpha = Math.min(255, Math.round(TINT_ALPHA * intensity * pulse));
        if (tintAlpha > 0) {
            graphics.fill(0, 0, width, height, (tintAlpha << 24) | BLOOD_RGB);
        }

        for (int i = 0; i < BANDS; i++) {
            float fade = 1.0F - (float) i / BANDS;
            int alpha = Math.min(255, Math.round(MAX_ALPHA * intensity * fade * fade * pulse));
            if (alpha <= 0) {
                continue;
            }
            int color = (alpha << 24) | BLOOD_RGB;
            int inset = i * BAND_THICKNESS;
            int outer = inset + BAND_THICKNESS;
            if (outer * 2 >= Math.min(width, height)) {
                break;
            }
            graphics.fill(inset, inset, width - inset, outer, color);
            graphics.fill(inset, height - outer, width - inset, height - inset, color);
            graphics.fill(inset, outer, outer, height - outer, color);
            graphics.fill(width - outer, outer, width - inset, height - outer, color);
        }
    }
}
