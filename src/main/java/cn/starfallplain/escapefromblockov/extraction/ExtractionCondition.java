package cn.starfallplain.escapefromblockov.extraction;

import net.minecraft.world.entity.player.Player;

/**
 * Global gate applied to an extraction point before time/fee/cooldown checks.
 *
 * <p>{@link #ALL} is the default and allows everyone. New faction or team conditions can be added
 * as additional constants without changing the surrounding API; no BEAR/SCAV/PMC system is
 * fabricated here.</p>
 */
public enum ExtractionCondition {
    ALL {
        @Override
        public boolean allows(Player player) {
            return true;
        }
    },
    NONE {
        @Override
        public boolean allows(Player player) {
            return false;
        }
    };

    public abstract boolean allows(Player player);
}
