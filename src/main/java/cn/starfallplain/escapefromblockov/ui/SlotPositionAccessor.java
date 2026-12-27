package cn.starfallplain.escapefromblockov.ui;

/** Allows the tactical inventory subclass to arrange vanilla slots without changing menu indexes. */
public interface SlotPositionAccessor {
    void efb$setX(int x);

    void efb$setY(int y);
}
