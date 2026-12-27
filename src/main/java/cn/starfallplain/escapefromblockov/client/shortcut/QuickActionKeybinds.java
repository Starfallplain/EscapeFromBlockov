package cn.starfallplain.escapefromblockov.client.shortcut;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

/** Client-only key mappings for the quick actions. */
public final class QuickActionKeybinds {
    public static final String CATEGORY = "key.categories.escapefromblockov";

    public static final KeyMapping OPEN_TACTICAL = new KeyMapping(
            "key.escapefromblockov.open_tactical", InputConstants.KEY_B, CATEGORY);
    public static final KeyMapping USE_MEDICAL = new KeyMapping(
            "key.escapefromblockov.use_medical", InputConstants.KEY_V, CATEGORY);
    public static final KeyMapping OPEN_STASH = new KeyMapping(
            "key.escapefromblockov.open_stash", InputConstants.KEY_K, CATEGORY);

    private QuickActionKeybinds() {}
}
