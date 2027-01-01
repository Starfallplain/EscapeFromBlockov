package cn.starfallplain.escapefromblockov.extraction;

/** Terminal result of an extraction attempt, carrying a success flag for callers. */
public enum ExtractionResult {
    SUCCESS(true),
    UNKNOWN_POINT(false),
    CONDITION_REJECTED(false),
    NOT_OPEN(false),
    ALREADY_USED(false),
    ON_COOLDOWN(false),
    INSUFFICIENT_FUNDS(false),
    WRONG_GROUP(false),
    COOP_NOT_MET(false);

    private final boolean success;

    ExtractionResult(boolean success) {
        this.success = success;
    }

    public boolean isSuccess() {
        return this.success;
    }

    public String message() {
        return switch (this) {
            case SUCCESS -> "撤离成功";
            case UNKNOWN_POINT -> "撤离点不存在";
            case CONDITION_REJECTED -> "当前条件不满足";
            case NOT_OPEN -> "撤离点尚未开放";
            case ALREADY_USED -> "该一次性撤离点已使用";
            case ON_COOLDOWN -> "撤离点冷却中";
            case INSUFFICIENT_FUNDS -> "卢布不足，无法支付撤离费用";
            case WRONG_GROUP -> "该出口不属于你的出生组";
            case COOP_NOT_MET -> "需要至少两名存活队员同行撤离";
        };
    }
}
