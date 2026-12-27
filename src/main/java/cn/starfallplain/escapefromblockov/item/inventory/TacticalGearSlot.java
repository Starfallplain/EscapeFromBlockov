package cn.starfallplain.escapefromblockov.item.inventory;

/** Custom equipment slots backed by the server-side tactical inventory attachment. */
public enum TacticalGearSlot {
    CHEST_RIG("chest_rig"),
    BACKPACK("backpack"),
    SPECIAL("special"),
    FACE_MASK("face_mask"),
    HEADSET("headset"),
    PRIMARY_WEAPON("primary_weapon"),
    SECONDARY_WEAPON("secondary_weapon");

    private final String id;

    TacticalGearSlot(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }
}
