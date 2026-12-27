package cn.starfallplain.escapefromblockov.dimension;

import javax.annotation.Nullable;

/**
 * Outcome of a best-effort dynamic dimension removal.
 *
 * @param success      whether the dimension was removed from the running server.
 * @param dataDeleted  whether the dimension's on-disk data was deleted (or was already absent).
 * @param note         a human-readable note about any residual state, or {@code null}.
 */
public record RemoveResult(boolean success, boolean dataDeleted, @Nullable String note) {
    public static RemoveResult failed(String reason) {
        return new RemoveResult(false, false, reason);
    }
}
