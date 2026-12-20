package cn.starfallplain.escapefromblockov.health;

import java.util.Locale;

/** Intensities are percentages, except regeneration (HP per second) and binary effects. */
public enum DrugEffect {
    PAIN_RELIEF, REGEN, CLOTTING, SPEED, STRENGTH, AGILITY, FATIGUE, SLOWNESS, RESISTANCE;

    public String key() {
        return "health.escapefromblockov.drug." + name().toLowerCase(Locale.ROOT);
    }

    public record Dose(DrugEffect effect, int strength, int ticks, int delay) {
        public Dose {
            if (effect == null || strength < 1 || strength > 100 || ticks < 1 || delay < 0)
                throw new IllegalArgumentException("Invalid medication");
        }

        public boolean active() {
            return delay == 0;
        }

        Dose next() {
            return active() ? new Dose(effect, strength, ticks - 1, 0)
                    : new Dose(effect, strength, ticks, delay - 1);
        }
    }
}
