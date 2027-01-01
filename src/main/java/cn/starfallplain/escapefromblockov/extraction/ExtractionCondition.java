package cn.starfallplain.escapefromblockov.extraction;

import cn.starfallplain.escapefromblockov.raid.RaidManager;
import net.minecraft.server.level.ServerPlayer;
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
    },
    COOP {
        @Override
        public boolean allows(Player player) {
            return player instanceof ServerPlayer serverPlayer
                    && RaidManager.aliveParticipants(serverPlayer) >= 2;
        }
    };

    public abstract boolean allows(Player player);
}
