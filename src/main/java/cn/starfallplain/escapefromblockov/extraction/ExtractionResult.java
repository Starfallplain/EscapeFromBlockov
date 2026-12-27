package cn.starfallplain.escapefromblockov.extraction;

/** Terminal result of an extraction attempt, carrying a success flag for callers. */
public enum ExtractionResult {
    SUCCESS(true),
    UNKNOWN_POINT(false),
    CONDITION_REJECTED(false),
    NOT_OPEN(false),
    ALREADY_USED(false),
    ON_COOLDOWN(false),
    INSUFFICIENT_FUNDS(false);

    private final boolean success;

    ExtractionResult(boolean success) {
        this.success = success;
    }

    public boolean isSuccess() {
        return this.success;
    }
}
