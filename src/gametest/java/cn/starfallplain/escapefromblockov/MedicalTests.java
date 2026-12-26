package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.health.*;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import cn.starfallplain.escapefromblockov.item.api.ItemInspectApi;
import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import cn.starfallplain.escapefromblockov.item.medical.MedicalCatalog;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static cn.starfallplain.escapefromblockov.health.BodyPart.*;
import static cn.starfallplain.escapefromblockov.health.StatusType.*;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class MedicalTests {
    private static MedicalCatalog find(String id) {
        return MedicalCatalog.ALL.stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
    }

    @GameTest(template = "empty")
    public static void catalog(GameTestHelper test) {
        test.assertTrue(ModItems.MEDICAL.size() == 43, "catalog size");
        var ibuprofen = find("ibuprofen");
        test.assertTrue(ibuprofen.grid().equals("1x1") && ibuprofen.price() == 165555
                && Math.abs(ibuprofen.weight() - 0.07F) < 0.001F, "csv metadata");
        var surv12 = find("surv12");
        test.assertTrue(surv12.grid().equals("3x1") && surv12.price() == 95000
                && surv12.pricePerSlot() == 31667 && surv12.traderBuy() == 29376, "multi-slot metadata");
        var grizzly = find("grizzly");
        test.assertTrue(grizzly.grid().equals("2x2") && grizzly.price() == 60000
                && Math.abs(grizzly.weight() - 1.60F) < 0.001F, "grizzly metadata");
        for (var ref : ModItems.MEDICAL) {
            var item = ref.get();
            var spec = item.spec;
            var stack = new ItemStack(item);
            test.assertTrue(!ItemInspectApi.inspect(stack, null).lines().isEmpty(), spec.id() + " missing details");
            var health = new PlayerHealth();
            health.addStatus(LEFT_LEG, MAJOR_BLEEDING);
            health.addStatus(LEFT_ARM, FRACTURE);
            health.setHp(RIGHT_LEG, 0);
            health.setHp(LEFT_ARM, 10);
            var result = spec.treatment().preview(health, null, item.remaining(stack));
            test.assertTrue(result.valid() && result.cost() <= spec.capacity(), spec.id());
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void treatment(GameTestHelper test) {
        var health = new PlayerHealth();
        health.setHp(LEFT_ARM, 1);
        health.setHp(RIGHT_ARM, 0);
        health.addStatus(LEFT_LEG, MAJOR_BLEEDING);
        health.addStatus(LEFT_LEG, WOUND);
        var kit = find("salewa").treatment();
        var auto = kit.preview(health, null, 45);
        test.assertTrue(auto.part() == LEFT_LEG && auto.cost() == 45 && auto.removed().size() == 2, "triage");
        test.assertTrue(!kit.preview(health, RIGHT_ARM, 45).valid(), "no ordinary repair");
        test.assertTrue(kit.preview(health, LEFT_ARM, 3).restored() == 3, "last points");
        test.assertTrue(find("cms").treatment().preview(health, RIGHT_ARM, 1).restored() == 1
                && find("cms").treatment().maxHpPenalty() == 15, "cms");
        test.assertTrue(find("surv12").treatment().preview(health, RIGHT_ARM, 1).restored() == 1
                && find("surv12").treatment().maxHpPenalty() == 8, "surv12");
        test.assertTrue(health.getHp(LEFT_ARM) == 1 && health.hasWound(LEFT_LEG), "preview mutated state");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void medication(GameTestHelper test) {
        var health = new PlayerHealth();
        health.addStatus(LEFT_LEG, FRACTURE);
        health.setHp(RIGHT_LEG, 0);
        health.setHp(STOMACH, 12);
        health.medication().apply(new DrugEffect.Dose(DrugEffect.PAIN_RELIEF, 1, 2, 0), "test");
        health.medication().apply(new DrugEffect.Dose(DrugEffect.REGEN, 2, 20, 1), "test");
        var copy = new PlayerHealth();
        copy.deserializeNBT(null, health.serializeNBT(null));
        test.assertTrue(!copy.blocksSprint() && !copy.isInPain() && copy.hasPainSource(), "analgesia");
        copy.medication().tick(copy);
        test.assertTrue(copy.getHp(STOMACH) == 12, "delay");
        copy.medication().tick(copy);
        test.assertTrue(copy.getHp(RIGHT_LEG) == 0 && copy.getHp(STOMACH) == 14, "regeneration");
        test.assertTrue(copy.blocksSprint() && copy.hasFracture() && copy.isInPain(), "expiry");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void medicalRules(GameTestHelper test) {
        var player = new net.neoforged.neoforge.common.util.FakePlayer(test.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "rules"));
        player.getAbilities().instabuild = false;

        HealthApi.addStatus(player, LEFT_LEG, MAJOR_BLEEDING);
        HealthApi.addStatus(player, LEFT_LEG, MINOR_BLEEDING);
        HealthApi.addStatus(player, LEFT_LEG, WOUND);
        var tourniquet = find("esmarch");
        var tourniquetPreview = HealthApi.preview(player, tourniquet.treatment(), LEFT_LEG, 1);
        test.assertTrue(tourniquetPreview.valid() && tourniquetPreview.removed().equals(List.of(MAJOR_BLEEDING))
                && tourniquetPreview.cost() == 1, "tourniquet preview");
        test.assertTrue(HealthApi.treat(player, tourniquet.treatment(), LEFT_LEG, 1, "esmarch").valid(), "tourniquet apply");
        test.assertTrue(!HealthApi.hasMajorBleeding(player, LEFT_LEG) && HealthApi.hasMinorBleeding(player, LEFT_LEG)
                && HealthApi.hasWound(player, LEFT_LEG), "tourniquet only major");

        HealthApi.damagePart(player, LEFT_ARM, 20.0F, null);
        HealthApi.addStatus(player, LEFT_ARM, MINOR_BLEEDING);
        HealthApi.addStatus(player, LEFT_ARM, WOUND);
        var afak = find("afak");
        var afakPreview = HealthApi.preview(player, afak.treatment(), LEFT_ARM, afak.capacity());
        test.assertTrue(afakPreview.valid() && afakPreview.restored() == 20.0F && afakPreview.cost() == 37,
                "medkit cost follows actual heal");
        var afakResult = HealthApi.treat(player, afak.treatment(), LEFT_ARM, afak.capacity(), "afak");
        test.assertTrue(afakResult.valid() && HealthApi.getPartHp(player, LEFT_ARM) == 60.0F
                && !HealthApi.hasMinorBleeding(player, LEFT_ARM) && !HealthApi.hasWound(player, LEFT_ARM),
                "medkit settlement");

        HealthApi.addStatus(player, RIGHT_ARM, FRACTURE);
        var splint = find("splint");
        var splintPreview = HealthApi.preview(player, splint.treatment(), RIGHT_ARM, 1);
        test.assertTrue(splintPreview.valid() && splintPreview.removed().equals(List.of(FRACTURE))
                && splintPreview.cost() == 1, "splint fracture");

        HealthApi.damagePart(player, LEFT_ARM, 60.0F, null);
        var cmsResult = HealthApi.treat(player, find("cms").treatment(), LEFT_ARM, 1, "cms");
        test.assertTrue(cmsResult.valid() && HealthApi.getPartHp(player, LEFT_ARM) == 1.0F
                && HealthApi.getPartMaxHp(player, LEFT_ARM) == 45.0F
                && HealthApi.getPartMaxHpPenalty(player, LEFT_ARM) == 15.0F, "cms sets 1 hp and lowers cap");
        test.assertTrue(HealthApi.restoreMaxHp(player, LEFT_ARM, 10.0F) == 10.0F
                && HealthApi.getPartMaxHp(player, LEFT_ARM) == 55.0F, "restore max hp api");

        HealthApi.damagePart(player, RIGHT_LEG, 65.0F, null);
        HealthApi.addStatus(player, RIGHT_LEG, FRACTURE);
        var survResult = HealthApi.treat(player, find("surv12").treatment(), RIGHT_LEG, 1, "surv12");
        test.assertTrue(survResult.valid() && HealthApi.getPartHp(player, RIGHT_LEG) == 1.0F
                && HealthApi.getPartMaxHp(player, RIGHT_LEG) == 57.0F
                && !HealthApi.hasFracture(player, RIGHT_LEG), "surv12 repairs fracture and lowers cap");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void fallRules(GameTestHelper test) {
        test.assertTrue(HealthManager.fallDamagePerLeg(0, 1, 12) == 6, "fallback splits total across legs");
        test.assertTrue(HealthManager.fallFractureChance(HealthManager.fallDamagePerLeg(10, .2F, 0)) == 0,
                "soft landing reduces fracture risk");
        test.assertTrue(Math.abs(HealthManager.fallFractureChance(15.0F) - 0.10F) < 0.001F, "5-block fracture chance");
        test.assertTrue(Math.abs(HealthManager.fallFractureChance(65.0F) - 1.0F) < 0.001F, "10-block fracture chance");

        var player = new net.neoforged.neoforge.common.util.FakePlayer(test.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "fall20"));
        player.getAbilities().instabuild = false;
        test.assertTrue(!HealthApi.applyFallDamage(player, 20.0F), "20-block fall should be survivable");
        test.assertTrue(HealthApi.getPartHp(player, LEFT_LEG) == 0.0F
                && HealthApi.getPartHp(player, RIGHT_LEG) == 0.0F, "legs damaged");
        test.assertTrue(HealthApi.getPartHp(player, STOMACH) == 0.0F, "stomach absorbs leg overflow");
        test.assertTrue(Math.abs(HealthApi.getPartHp(player, THORAX) - 68.2F) < 0.05F, "thorax gets stomach overflow");
        test.assertTrue(HealthApi.hasFracture(player, LEFT_LEG) && HealthApi.hasFracture(player, RIGHT_LEG),
                "20-block fall fractures both legs");

        var lethalPlayer = new net.neoforged.neoforge.common.util.FakePlayer(test.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "fall30"));
        lethalPlayer.getAbilities().instabuild = false;
        test.assertTrue(HealthApi.applyFallDamage(lethalPlayer, 30.0F), "30-block fall should be lethal");
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 140)
    public static void useAndCancel(GameTestHelper test) {
        var player = new net.neoforged.neoforge.common.util.FakePlayer(test.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "medic"));
        player.getAbilities().instabuild = false;
        var kit = ModItems.MEDICAL.stream().map(ref -> ref.get()).filter(i -> i.spec.id().equals("afak")).findFirst().orElseThrow();
        var stack = new ItemStack(kit);
        player.getInventory().setItem(12, stack);
        HealthApi.addStatus(player, LEFT_ARM, MINOR_BLEEDING);
        test.assertTrue(ItemUseApi.begin(player, 12, "left_arm"), "start");
        ItemUseApi.cancel(player);
        test.assertTrue(HealthApi.hasMinorBleeding(player, LEFT_ARM) && kit.remaining(stack) == 120, "cancel");
        test.assertTrue(!ItemUseApi.begin(player, 12, "right_arm"), "invalid target");
        test.assertTrue(ItemUseApi.begin(player, 12, ""), "auto");
        test.assertTrue(!ItemUseApi.begin(player, 12, ""), "duplicate");
        test.runAfterDelay(65, () -> {
            ItemUseApi.tick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
            test.assertTrue(!HealthApi.hasMinorBleeding(player, LEFT_ARM) && kit.remaining(stack) == 108, "commit once");
            test.assertTrue(ItemUseApi.current(player) == null, "cleared");
            test.succeed();
        });
    }
}
