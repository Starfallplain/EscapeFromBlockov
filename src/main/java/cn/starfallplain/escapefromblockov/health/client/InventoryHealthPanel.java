package cn.starfallplain.escapefromblockov.health.client;

import cn.starfallplain.escapefromblockov.health.BodyPart;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Bridges the medical drag-and-drop overlay to an inventory screen that draws the compact
 * survival panel itself. All coordinates are screen GUI coordinates.
 */
public interface InventoryHealthPanel {
    boolean isInHealthPanel(double mouseX, double mouseY);

    @Nullable
    BodyPart healthPartAt(double mouseX, double mouseY);

    void renderHealthTargets(GuiGraphics graphics, Set<BodyPart> targets,
                             @Nullable BodyPart hovered, Component hint);
}
