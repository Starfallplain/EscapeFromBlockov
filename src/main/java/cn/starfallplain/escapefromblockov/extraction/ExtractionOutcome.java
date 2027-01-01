package cn.starfallplain.escapefromblockov.extraction;

/** What a successful extraction does with the player. */
public enum ExtractionOutcome {
    /** Safely teleport the player to the point's destination. */
    TELEPORT,
    /** Move the player's carried loot to a configurable sink (for example the stash). */
    RECOVER_LOOT
    ,
    /** The caller owns returning the player (used by the formal raid flow). */
    NONE
}
