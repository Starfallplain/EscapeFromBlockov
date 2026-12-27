package cn.starfallplain.escapefromblockov.hideout;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/** 藏身处设施成功升级后广播。 */
public final class HideoutUpgradeEvent extends Event {
    private final ServerPlayer player;
    private final HideoutFacility facility;
    private final int fromLevel;
    private final int toLevel;

    public HideoutUpgradeEvent(ServerPlayer player, HideoutFacility facility, int fromLevel, int toLevel) {
        this.player = player;
        this.facility = facility;
        this.fromLevel = fromLevel;
        this.toLevel = toLevel;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    public HideoutFacility getFacility() {
        return facility;
    }

    public int getFromLevel() {
        return fromLevel;
    }

    public int getToLevel() {
        return toLevel;
    }
}