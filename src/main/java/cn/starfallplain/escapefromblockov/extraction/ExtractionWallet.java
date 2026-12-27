package cn.starfallplain.escapefromblockov.extraction;

/**
 * Pluggable fee source. The command layer backs this with the economy attachment; tests can use a
 * simple mutable balance instead.
 */
@FunctionalInterface
public interface ExtractionWallet {
    /**
     * Attempts to charge {@code amount}.
     *
     * @return {@code true} when the charge succeeded (or the amount was zero), otherwise {@code false}.
     */
    boolean charge(long amount);

    /** A wallet that accepts any charge without recording it; useful when the fee is zero. */
    ExtractionWallet NO_COST = amount -> true;
}
