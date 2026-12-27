package cn.starfallplain.escapefromblockov.health.client;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;

/** Small client-only helpers used while tuning the pixel UI. */
public final class DebugCapture {
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private DebugCapture() {}

    public static void captureUi(Minecraft minecraft) {
        if (minecraft == null || minecraft.getMainRenderTarget() == null) return;
        String name = "efb-ui-" + FILE_TIME.format(LocalDateTime.now());
        Screenshot.grab(minecraft.gameDirectory, name, minecraft.getMainRenderTarget(), ignored -> {
            if (minecraft.gui != null) {
                minecraft.gui.getChat().addMessage(Component.literal(
                        "EFB UI screenshot saved: screenshots/" + name + ".png"));
            }
        });
    }
}
