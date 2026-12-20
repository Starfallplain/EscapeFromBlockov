package cn.starfallplain.escapefromblockov.health.api;

import cn.starfallplain.escapefromblockov.health.*;
import java.util.*;
import static cn.starfallplain.escapefromblockov.health.StatusType.*;

/** Positive repair HP selects surgery. Doses target the whole player. */
public record Treatment(int heal, int repair, Map<StatusType, Integer> fees, List<DrugEffect.Dose> doses) {
    private static final List<StatusType> ORDER = List.of(MAJOR_BLEEDING, MINOR_BLEEDING, WOUND, FRACTURE);
    public static final Result NONE = new Result(null, 0, 0, List.of(), List.of(), Integer.MAX_VALUE);

    public Treatment {
        fees = Map.copyOf(fees);
        doses = List.copyOf(doses);
        if (heal < 0 || repair < 0 || fees.values().stream().anyMatch(i -> i < 0))
            throw new IllegalArgumentException("Negative treatment values");
    }

    public record Result(BodyPart part, float restored, int cost, List<StatusType> removed,
                         List<DrugEffect.Dose> applied, int priority) {
        public boolean valid() { return cost > 0; }
    }

    public boolean systemic() { return !doses.isEmpty(); }

    public Result preview(PlayerHealth health, BodyPart target, int available) {
        if (available <= 0 || health.isVitalPartDead()) return NONE;
        if (systemic()) {
            if (target != null) return NONE;
            var effects = doses.stream().filter(health.medication()::wouldApply).toList();
            if (effects.stream().noneMatch(d -> d.effect() != DrugEffect.FATIGUE && d.effect() != DrugEffect.SLOWNESS))
                return NONE;
            return new Result(null, 0, 1, List.of(), effects, 0);
        }
        if (target != null) return forPart(health, target, available);
        Result best = NONE;
        float lowest = 2;
        for (BodyPart part : BodyPart.all()) {
            Result candidate = forPart(health, part, available);
            float ratio = health.getHp(part) / part.getMaxHp();
            if (candidate.valid() && (candidate.priority < best.priority
                    || candidate.priority == best.priority && ratio < lowest)) {
                best = candidate;
                lowest = ratio;
            }
        }
        return best;
    }

    private Result forPart(PlayerHealth health, BodyPart part, int available) {
        if (health.isBlackedOut(part) != (repair > 0) || repair > 0 && part.isVital()) return NONE;
        int spent = 0;
        List<StatusType> removed = new ArrayList<>();
        for (StatusType status : ORDER) {
            Integer fee = fees.get(status);
            if (fee != null && health.hasStatus(part, status) && fee <= available - spent) {
                removed.add(status);
                spent += fee;
            }
        }
        float restored = repair > 0 ? Math.min(repair, part.getMaxHp())
                : Math.min(Math.min(heal, available - spent), part.getMaxHp() - health.getHp(part));
        if (restored <= 0 && removed.isEmpty()) return NONE;
        int cost = heal > 0 ? spent + (int) Math.ceil(restored) : 1;
        return new Result(part, restored, Math.max(1, cost), List.copyOf(removed), List.of(),
                removed.isEmpty() ? ORDER.size() : ORDER.indexOf(removed.getFirst()));
    }
}
