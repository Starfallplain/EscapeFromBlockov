package cn.starfallplain.escapefromblockov.mixin;

import cn.starfallplain.escapefromblockov.ui.SlotPositionAccessor;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Lets the tactical inventory reposition vanilla slots while keeping every menu index and
 * interaction handler intact. The fields are made mutable because Slot normally keeps them final.
 */
@Mixin(Slot.class)
public abstract class SlotPositionMixin implements SlotPositionAccessor {
    @Shadow
    @Mutable
    private int x;

    @Shadow
    @Mutable
    private int y;

    @Override
    public void efb$setX(int x) {
        this.x = x;
    }

    @Override
    public void efb$setY(int y) {
        this.y = y;
    }
}
