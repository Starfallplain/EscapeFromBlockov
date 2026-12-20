package cn.starfallplain.escapefromblockov.item.medical;

import cn.starfallplain.escapefromblockov.health.DrugEffect;
import cn.starfallplain.escapefromblockov.health.StatusType;
import cn.starfallplain.escapefromblockov.health.api.Treatment;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import static cn.starfallplain.escapefromblockov.health.DrugEffect.*;
import static cn.starfallplain.escapefromblockov.health.StatusType.*;

public record MedicalCatalog(String id, String model, int ticks, int capacity, Treatment treatment) {
    public static final int COOLDOWN = 10;
    public static final List<MedicalCatalog> ALL = List.of(
            new MedicalCatalog("field_band", "wrap", 60, 1, major()),
            new MedicalCatalog("windlass", "strap", 40, 1, major()),
            new MedicalCatalog("clot_wrap", "wrap", 50, 3, major()),
            new MedicalCatalog("pocket_kit", "pouch", 60, 100, kit(30, 0, 0)),
            new MedicalCatalog("rescue_kit", "pouch", 70, 250, kit(45, 40, 0)),
            new MedicalCatalog("trauma_kit", "pouch", 90, 500, kit(60, 35, 50)),
            new MedicalCatalog("suture_kit", "surgery", 160, 5, surgery(5, false)),
            new MedicalCatalog("surgical_roll", "surgery", 220, 8, surgery(15, true)),
            new MedicalCatalog("aid_pen", "injector", 40, 1, inject(dose(REGEN, 1, 5))),
            new MedicalCatalog("relief_pen", "injector", 40, 1, inject(dose(PAIN_RELIEF, 1, 90))),
            new MedicalCatalog("renew_pen", "injector", 40, 1, inject(dose(REGEN, 1, 25), dose(PAIN_RELIEF, 1, 50), dose(FATIGUE, 10, 20, 50))),
            new MedicalCatalog("clot_pen", "injector", 40, 1, inject(dose(CLOTTING, 1, 100), dose(SLOWNESS, 8, 15, 100))),
            new MedicalCatalog("rush_pen", "injector", 40, 1, inject(dose(SPEED, 15, 35), dose(STRENGTH, 20, 35), dose(FATIGUE, 20, 15, 35))),
            new MedicalCatalog("seal_pen", "injector", 40, 1, inject(dose(CLOTTING, 1, 50), dose(REGEN, 1, 10))),
            new MedicalCatalog("regrowth_pen", "injector", 40, 1, inject(dose(REGEN, 2, 28, 2), dose(SLOWNESS, 20, 25, 30))),
            new MedicalCatalog("flow_pen", "injector", 40, 1, inject(dose(REGEN, 1, 15), dose(CLOTTING, 1, 75))),
            new MedicalCatalog("guard_pen", "injector", 40, 1, inject(dose(RESISTANCE, 12, 65), dose(SLOWNESS, 10, 20, 65))),
            new MedicalCatalog("respite_pen", "injector", 40, 1, inject(dose(PAIN_RELIEF, 1, 160, 2), dose(FATIGUE, 15, 30, 162))),
            new MedicalCatalog("fort_pen", "injector", 40, 1, inject(dose(RESISTANCE, 18, 35), dose(PAIN_RELIEF, 1, 35))),
            new MedicalCatalog("focus_pen", "injector", 40, 1, inject(dose(STRENGTH, 25, 55))),
            new MedicalCatalog("dash_pen", "injector", 40, 1, inject(dose(SPEED, 12, 75), dose(AGILITY, 10, 75))),
            new MedicalCatalog("lift_pen", "injector", 40, 1, inject(dose(AGILITY, 25, 55), dose(SLOWNESS, 10, 10, 55))),
            new MedicalCatalog("pace_pen", "injector", 40, 1, inject(dose(SPEED, 8, 120))),
            new MedicalCatalog("haul_pen", "injector", 40, 1, inject(dose(STRENGTH, 40, 60), dose(FATIGUE, 20, 25, 60))),
            new MedicalCatalog("trial_one", "injector", 40, 1, inject(dose(AGILITY, 30, 20), dose(SPEED, 25, 20), dose(SLOWNESS, 30, 20, 20))),
            new MedicalCatalog("trial_two", "injector", 40, 1, inject(dose(RESISTANCE, 20, 20), dose(STRENGTH, 35, 20), dose(FATIGUE, 35, 35, 20))),
            new MedicalCatalog("climb_pen", "injector", 40, 1, inject(dose(STRENGTH, 15, 60), dose(AGILITY, 18, 60))),
            new MedicalCatalog("sprint_pen", "injector", 40, 1, inject(dose(SPEED, 20, 50), dose(SLOWNESS, 15, 15, 50))),
            new MedicalCatalog("veil_pen", "injector", 40, 1, inject(dose(AGILITY, 12, 85), dose(RESISTANCE, 6, 85))),
            new MedicalCatalog("stabilizer_pen", "injector", 40, 1, inject(dose(REGEN, 1, 12), dose(RESISTANCE, 8, 45))),
            new MedicalCatalog("shield_pen", "injector", 40, 1, inject(dose(CLOTTING, 1, 40), dose(RESISTANCE, 10, 40))));

    private static Treatment major() {
        return new Treatment(0, 0, Map.of(MAJOR_BLEEDING, 0), List.of());
    }

    private static Treatment kit(int hp, int majorCost, int fractureCost) {
        var fees = new EnumMap<StatusType, Integer>(StatusType.class);
        fees.put(WOUND, 5);
        fees.put(MINOR_BLEEDING, 15);
        if (majorCost > 0) fees.put(MAJOR_BLEEDING, majorCost);
        if (fractureCost > 0) fees.put(FRACTURE, fractureCost);
        return new Treatment(hp, 0, fees, List.of());
    }

    private static Treatment surgery(int hp, boolean splint) {
        return new Treatment(0, hp, splint ? Map.of(FRACTURE, 0) : Map.of(), List.of());
    }

    private static Treatment inject(Dose... doses) {
        return new Treatment(0, 0, Map.of(), List.of(doses));
    }

    private static Dose dose(DrugEffect effect, int strength, int seconds) {
        return dose(effect, strength, seconds, 0);
    }

    private static Dose dose(DrugEffect effect, int strength, int seconds, int delay) {
        return new Dose(effect, strength, seconds * 20, delay * 20);
    }
}
