package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.health.*;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import cn.starfallplain.escapefromblockov.item.api.ItemInspectApi;
import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import cn.starfallplain.escapefromblockov.item.medical.MedicalCatalog;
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
        test.assertTrue(ModItems.MEDICAL.size() == 31, "catalog size");
        for (var ref : ModItems.MEDICAL) {
            var item = ref.get();
            var spec = item.spec;
            var stack = new ItemStack(item);
            test.assertTrue(!ItemInspectApi.inspect(stack, null).lines().isEmpty(), spec.id() + " missing details");
            var health = new PlayerHealth();
            health.addStatus(LEFT_LEG, MAJOR_BLEEDING);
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
        var kit = find("rescue_kit").treatment();
        var auto = kit.preview(health, null, 45);
        test.assertTrue(auto.part() == LEFT_LEG && auto.cost() == 45 && auto.removed().size() == 2, "triage");
        test.assertTrue(!kit.preview(health, RIGHT_ARM, 45).valid(), "no ordinary repair");
        test.assertTrue(kit.preview(health, LEFT_ARM, 3).restored() == 3, "last points");
        test.assertTrue(find("suture_kit").treatment().preview(health, RIGHT_ARM, 1).restored() == 5, "suture");
        test.assertTrue(find("surgical_roll").treatment().preview(health, RIGHT_ARM, 1).restored() == 15, "roll");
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

    @GameTest(template = "empty", timeoutTicks = 140)
    public static void useAndCancel(GameTestHelper test) {
        var player = new net.neoforged.neoforge.common.util.FakePlayer(test.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "medic"));
        player.getAbilities().instabuild = false;
        var kit = ModItems.MEDICAL.stream().map(ref -> ref.get()).filter(i -> i.spec.id().equals("pocket_kit")).findFirst().orElseThrow();
        var stack = new ItemStack(kit);
        player.getInventory().setItem(12, stack);
        HealthApi.addStatus(player, LEFT_ARM, MINOR_BLEEDING);
        test.assertTrue(ItemUseApi.begin(player, 12, "left_arm"), "start");
        ItemUseApi.cancel(player);
        test.assertTrue(HealthApi.hasMinorBleeding(player, LEFT_ARM) && kit.remaining(stack) == 100, "cancel");
        test.assertTrue(!ItemUseApi.begin(player, 12, "right_arm"), "invalid target");
        test.assertTrue(ItemUseApi.begin(player, 12, ""), "auto");
        test.assertTrue(!ItemUseApi.begin(player, 12, ""), "duplicate");
        test.runAfterDelay(65, () -> {
            ItemUseApi.tick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
            test.assertTrue(!HealthApi.hasMinorBleeding(player, LEFT_ARM) && kit.remaining(stack) == 85, "commit once");
            test.assertTrue(ItemUseApi.current(player) == null, "cleared");
            test.succeed();
        });
    }
}
