package cn.starfallplain.escapefromblockov.health;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

import static cn.starfallplain.escapefromblockov.health.DrugEffect.*;

public final class Medication {
    public record Entry(Dose dose, String source) {}
    private final EnumMap<DrugEffect, Entry> entries = new EnumMap<>(DrugEffect.class);

    public Collection<Entry> entries() {
        return List.copyOf(entries.values());
    }

    public int strength(DrugEffect effect) {
        Entry entry = entries.get(effect);
        return entry != null && entry.dose.active() ? entry.dose.strength() : 0;
    }

    public boolean wouldApply(Dose dose) {
        Entry entry = entries.get(dose.effect());
        if (entry == null) return true;
        Dose old = entry.dose;
        if (old.active() != dose.active()) return dose.active();
        return dose.strength() > old.strength()
                || dose.strength() == old.strength() && (dose.ticks() > old.ticks() || dose.delay() < old.delay());
    }

    public boolean apply(Dose dose, String source) {
        if (!wouldApply(dose)) return false;
        entries.put(dose.effect(), new Entry(dose, source));
        return true;
    }

    public boolean remove(DrugEffect effect) {
        return entries.remove(effect) != null;
    }

    public void clear() {
        entries.clear();
    }

    /** Notify clients at effect boundaries and once per second, never per frame. */
    public boolean tick(PlayerHealth health) {
        boolean changed = false;
        var iterator = entries.entrySet().iterator();
        while (iterator.hasNext()) {
            var slot = iterator.next();
            var entry = slot.getValue();
            var dose = entry.dose;
            if (dose.active() && dose.effect() == REGEN && dose.ticks() % 20 == 0) {
                for (BodyPart part : BodyPart.all()) {
                    if (!health.isBlackedOut(part)) health.healPart(part, dose.strength());
                }
                changed = true;
            }
            if (dose.active() && dose.ticks() == 1) {
                iterator.remove();
                changed = true;
            } else {
                Dose next = dose.next();
                slot.setValue(new Entry(next, entry.source));
                changed |= (next.active() ? next.ticks() : next.delay()) % 20 == 0 || dose.delay() == 1;
            }
        }
        return changed;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        entries.forEach((effect, entry) -> {
            CompoundTag data = new CompoundTag();
            data.putInt("ticks", entry.dose.ticks());
            data.putInt("delay", entry.dose.delay());
            data.putInt("strength", entry.dose.strength());
            data.putString("source", entry.source);
            tag.put(effect.name(), data);
        });
        return tag;
    }

    public void load(CompoundTag tag) {
        clear();
        if (tag == null) return;
        for (DrugEffect effect : DrugEffect.values()) {
            CompoundTag data = tag.getCompound(effect.name());
            int ticks = data.getInt("ticks");
            int strength = data.getInt("strength");
            if (ticks > 0 && strength > 0 && strength <= 100)
                apply(new Dose(effect, strength, ticks, Math.max(0, data.getInt("delay"))), data.getString("source"));
        }
    }
}
