package cn.starfallplain.escapefromblockov.health.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

public final class HealthKeybinds {
    public static final String CATEGORY = "key.categories.escapefromblockov";

    public static final KeyMapping TOGGLE_HUD = new KeyMapping(
            "key.escapefromblockov.toggle_health_hud",
            InputConstants.KEY_H,
            CATEGORY);

    public static final KeyMapping CAPTURE_UI = new KeyMapping(
            "key.escapefromblockov.capture_ui",
            InputConstants.KEY_F8,
            CATEGORY);

    private HealthKeybinds() {}
}
