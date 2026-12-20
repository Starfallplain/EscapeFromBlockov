package cn.starfallplain.escapefromblockov.item.medical;

import cn.starfallplain.escapefromblockov.health.DrugEffect;
import cn.starfallplain.escapefromblockov.health.StatusType;
import cn.starfallplain.escapefromblockov.health.api.Treatment;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import static cn.starfallplain.escapefromblockov.health.DrugEffect.*;
import static cn.starfallplain.escapefromblockov.health.StatusType.*;

/**
 * 医疗用品定义。
 *
 * <p>ID、名称、占格、价格、重量与解锁等级与仓库根目录的 Medicine.csv 对齐；
 * 运行时不读取 CSV，避免把参考数据变成发布包依赖。
 */
public record MedicalCatalog(String id, String model, int ticks, int capacity, Treatment treatment,
                             String grid, int price, int pricePerSlot, int traderBuy, float weight,
                             int unlockLevel) {
    public static final int COOLDOWN = 10;
    public static final List<MedicalCatalog> ALL = List.of(
            // 药片与外用药
            entry("ibuprofen", "blister", 30, 4, inject(dose(PAIN_RELIEF, 1, 120)),
                    "1x1", 165555, 165555, 10295, 0.07f, 20),
            entry("analgin", "blister", 30, 4, inject(dose(PAIN_RELIEF, 1, 90)),
                    "1x1", 9887, 9887, 2325, 0.01f, 20),
            entry("augmentin", "blister", 35, 4, inject(dose(REGEN, 1, 20), dose(RESISTANCE, 10, 90)),
                    "1x1", 42999, 42999, 5615, 0.07f, 20),
            entry("golden_star_balm", "salve", 45, 6, inject(dose(PAIN_RELIEF, 1, 120), dose(REGEN, 1, 20)),
                    "1x1", 110908, 110908, 11786, 0.02f, 20),
            entry("vaseline", "salve", 45, 5, inject(dose(PAIN_RELIEF, 1, 150)),
                    "1x1", 43333, 43333, 6056, 0.02f, 20),

            // 止血带、绷带与敷料
            entry("esmarch", "strap", 55, 1, majorOnly(),
                    "1x1", 3992, 3992, 783, 0.13f, 20),
            entry("cat", "strap", 35, 1, majorOnly(),
                    "1x1", 9800, 9800, 1305, 0.08f, 20),
            entry("army_bandage", "wrap", 30, 24, bandage(12, 10),
                    "1x1", 2400, 2400, 835, 0.04f, 20),
            entry("sterile_bandage", "wrap", 35, 36, bandage(18, 10),
                    "1x1", 2186, 2186, 594, 0.04f, 20),
            entry("calok_b", "wrap", 30, 3, bleedOnly(),
                    "1x1", 26222, 26222, 2330, 0.04f, 20),

            // 急救包
            entry("ai2", "pouch", 50, 80, kit(20, 0, 12),
                    "1x1", 6000, 6000, 2121, 0.14f, 20),
            entry("afak", "pouch", 60, 120, kit(25, 0, 12),
                    "1x1", 29999, 29999, 16972, 0.80f, 20),
            entry("ifak", "pouch", 65, 180, kit(30, 30, 12),
                    "1x1", 18900, 18900, 9695, 0.50f, 20),
            entry("car_medkit", "pouch", 75, 220, kit(35, 35, 15),
                    "2x1", 17777, 8889, 3769, 1.00f, 20),
            entry("salewa", "pouch", 70, 300, kit(45, 40, 15),
                    "1x2", 33900, 16950, 7695, 0.60f, 20),
            entry("grizzly", "pouch", 90, 500, kit(60, 35, 15, 40),
                    "2x2", 60000, 15000, 14297, 1.60f, 20),

            // 手术包与夹板
            entry("cms", "surgery", 160, 5, surgery(15, false),
                    "2x1", 16000, 8000, 14688, 0.40f, 20),
            entry("surv12", "surgery", 220, 8, surgery(8, true),
                    "3x1", 95000, 31667, 29376, 1.20f, 20),
            entry("splint", "splint", 45, 1, splintOnly(),
                    "1x1", 4288, 4288, 1210, 0.17f, 20),
            entry("alu_splint", "splint", 55, 2, splintOnly(),
                    "1x1", 20000, 20000, 3394, 0.22f, 20),
            entry("tigzresq", "splint", 65, 3, splintOnly(),
                    "1x1", 44444, 44444, 5478, 0.22f, 20),

            // 战斗兴奋剂与治疗针剂
            entry("trimadol", "injector", 40, 1, inject(dose(PAIN_RELIEF, 1, 120), dose(FATIGUE, 8, 40)),
                    "1x1", 132322, 132322, 30600, 0.05f, 20),
            entry("mule", "injector", 40, 1, inject(dose(STRENGTH, 25, 90), dose(SPEED, 10, 90), dose(FATIGUE, 18, 100)),
                    "1x1", 115000, 115000, 22210, 0.05f, 20),
            entry("sj6", "injector", 40, 1, inject(dose(SPEED, 20, 60), dose(STRENGTH, 15, 60), dose(AGILITY, 15, 60), dose(FATIGUE, 15, 75)),
                    "1x1", 98990, 98990, 14254, 0.05f, 20),
            entry("etg_change", "injector", 40, 1, inject(dose(REGEN, 2, 30), dose(PAIN_RELIEF, 1, 90), dose(RESISTANCE, 8, 30)),
                    "1x1", 85000, 85000, 19293, 0.05f, 20),
            entry("propital", "injector", 40, 1, inject(dose(REGEN, 1, 30), dose(PAIN_RELIEF, 1, 90), dose(SPEED, 8, 60)),
                    "1x1", 52222, 52222, 10740, 0.05f, 20),
            entry("obdolbos_2", "injector", 40, 1, inject(dose(STRENGTH, 25, 60), dose(SPEED, 20, 60), dose(AGILITY, 15, 60), dose(RESISTANCE, 10, 60), dose(FATIGUE, 25, 75)),
                    "1x1", 51000, 51000, 34170, 0.05f, 20),
            entry("meldonin", "injector", 40, 1, inject(dose(STRENGTH, 12, 90), dose(AGILITY, 10, 90), dose(RESISTANCE, 8, 90)),
                    "1x1", 50200, 50200, 28509, 0.05f, 20),
            entry("xtg_12", "injector", 40, 1, inject(dose(REGEN, 1, 20), dose(RESISTANCE, 25, 60)),
                    "1x1", 48997, 48997, 41106, 0.05f, 20),
            entry("sj9", "injector", 40, 1, inject(dose(STRENGTH, 30, 50), dose(SPEED, 18, 50), dose(FATIGUE, 25, 65)),
                    "1x1", 45555, 45555, 45747, 0.05f, 20),
            entry("2a2_btg", "injector", 40, 1, inject(dose(STRENGTH, 28, 55), dose(AGILITY, 20, 55), dose(FATIGUE, 20, 70)),
                    "1x1", 45555, 45555, 44604, 0.05f, 20),
            entry("sj12", "injector", 40, 1, inject(dose(SPEED, 25, 80), dose(AGILITY, 20, 80), dose(FATIGUE, 15, 90)),
                    "1x1", 40000, 40000, 20910, 0.05f, 20),
            entry("blue_blood", "injector", 40, 1, inject(dose(REGEN, 3, 25), dose(RESISTANCE, 10, 45)),
                    "1x1", 39950, 39950, 33660, 0.05f, 20),
            entry("sj1", "injector", 40, 1, inject(dose(AGILITY, 25, 65), dose(SPEED, 15, 65), dose(FATIGUE, 10, 75)),
                    "1x1", 38888, 38888, 18305, 0.05f, 20),
            entry("pnb", "injector", 40, 1, inject(dose(RESISTANCE, 20, 70), dose(STRENGTH, 20, 70), dose(FATIGUE, 20, 85)),
                    "1x1", 33111, 33111, 33303, 0.05f, 20),
            entry("obdolbos", "injector", 40, 1, inject(dose(STRENGTH, 20, 55), dose(SPEED, 20, 55), dose(AGILITY, 10, 55), dose(RESISTANCE, 10, 55), dose(FATIGUE, 25, 70)),
                    "1x1", 31969, 31969, 31565, 0.05f, 20),
            entry("3_btg", "injector", 40, 1, inject(dose(STRENGTH, 22, 55), dose(RESISTANCE, 8, 55), dose(FATIGUE, 15, 70)),
                    "1x1", 25555, 25555, 15653, 0.05f, 20),
            entry("zagustin", "injector", 40, 1, inject(dose(CLOTTING, 1, 100), dose(REGEN, 1, 20), dose(SLOWNESS, 8, 60)),
                    "1x1", 24222, 24222, 17105, 0.05f, 20),
            entry("ahf1_m", "injector", 40, 1, inject(dose(REGEN, 2, 30), dose(CLOTTING, 1, 60), dose(STRENGTH, 10, 60)),
                    "1x1", 23222, 23222, 23205, 0.05f, 20),
            entry("p22", "injector", 40, 1, inject(dose(SPEED, 20, 70), dose(REGEN, 1, 30), dose(FATIGUE, 15, 85)),
                    "1x1", 20300, 20300, 20553, 0.05f, 20),
            entry("morphine", "injector", 40, 1, inject(dose(PAIN_RELIEF, 1, 180), dose(FATIGUE, 10, 90)),
                    "1x1", 18888, 18888, 10324, 0.05f, 20),
            entry("adrenaline", "injector", 40, 1, inject(dose(REGEN, 1, 20), dose(SPEED, 25, 45), dose(STRENGTH, 15, 45), dose(FATIGUE, 20, 65)),
                    "1x1", 17777, 17777, 16044, 0.05f, 20),
            entry("l1", "injector", 40, 1, inject(dose(STRENGTH, 15, 80), dose(SPEED, 10, 80), dose(AGILITY, 10, 80), dose(RESISTANCE, 5, 80)),
                    "1x1", 15555, 15555, 19160, 0.05f, 20));

    private static MedicalCatalog entry(String id, String model, int ticks, int capacity, Treatment treatment,
                                        String grid, int price, int pricePerSlot, int traderBuy, float weight,
                                        int unlockLevel) {
        return new MedicalCatalog(id, model, ticks, capacity, treatment,
                grid, price, pricePerSlot, traderBuy, weight, unlockLevel);
    }

    private static Treatment majorOnly() {
        return new Treatment(0, 0, Map.of(MAJOR_BLEEDING, 0), List.of(), 0);
    }

    private static Treatment bleedOnly() {
        return new Treatment(0, 0, Map.of(MAJOR_BLEEDING, 0, MINOR_BLEEDING, 0), List.of(), 0);
    }

    private static Treatment bandage(int hp, int minorCost) {
        return new Treatment(hp, 0, Map.of(WOUND, 5, MINOR_BLEEDING, minorCost), List.of(), 0);
    }

    private static Treatment kit(int hp, int majorCost, int minorCost) {
        return kit(hp, majorCost, minorCost, 0);
    }

    private static Treatment kit(int hp, int majorCost, int minorCost, int fractureCost) {
        var fees = new EnumMap<StatusType, Integer>(StatusType.class);
        fees.put(WOUND, 5);
        fees.put(MINOR_BLEEDING, minorCost);
        if (majorCost > 0) fees.put(MAJOR_BLEEDING, majorCost);
        if (fractureCost > 0) fees.put(FRACTURE, fractureCost);
        return new Treatment(hp, 0, fees, List.of(), 0);
    }

    private static Treatment surgery(int maxHpPenalty, boolean splint) {
        return new Treatment(0, 1, splint ? Map.of(FRACTURE, 0) : Map.of(), List.of(), maxHpPenalty);
    }

    private static Treatment splintOnly() {
        return new Treatment(0, 0, Map.of(FRACTURE, 0), List.of(), 0);
    }

    private static Treatment inject(Dose... doses) {
        return new Treatment(0, 0, Map.of(), List.of(doses), 0);
    }

    private static Dose dose(DrugEffect effect, int strength, int seconds) {
        return dose(effect, strength, seconds, 0);
    }

    private static Dose dose(DrugEffect effect, int strength, int seconds, int delay) {
        return new Dose(effect, strength, seconds * 20, delay * 20);
    }
}
