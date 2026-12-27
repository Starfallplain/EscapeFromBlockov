package cn.starfallplain.escapefromblockov.shortcut;

/**
 * Server-recognized quick actions. The client sends only the action id and the server re-runs
 * every check, so a keybinding can never bypass the authoritative flow.
 */
public enum QuickActionType {
    OPEN_TACTICAL("open_tactical"),
    USE_MEDICAL("use_medical"),
    OPEN_STASH("open_stash");

    private final String id;

    QuickActionType(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static QuickActionType byId(String id) {
        for (QuickActionType action : values()) {
            if (action.id.equals(id)) return action;
        }
        return null;
    }
}
