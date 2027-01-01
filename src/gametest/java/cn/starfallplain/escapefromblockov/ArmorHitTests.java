package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.compat.tacz.TaczHealthBridge;
import cn.starfallplain.escapefromblockov.health.ArmorProtection;
import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.HealthManager;
import cn.starfallplain.escapefromblockov.health.HitLocationResolver;
import cn.starfallplain.escapefromblockov.health.PlayerHealth;
import com.mojang.authlib.GameProfile;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.fml.LogicalSide;
import org.apache.commons.lang3.tuple.Pair;

@GameTestHolder(EscapeFromBlockov.MODID)
@PrefixGameTestTemplate(false)
public final class ArmorHitTests {
    @GameTest(template = "empty")
    public static void actualImpactHeightMapsToBodyPart(GameTestHelper test) {
        FakePlayer player = player(test, "impact");
        double height = player.getBbHeight();
        Vec3 center = player.position();
        test.assertTrue(HitLocationResolver.resolveImpact(player,
                        new Vec3(center.x, center.y + height * 0.90D, center.z), false) == BodyPart.HEAD,
                "high projectile impact resolves to head");
        test.assertTrue(HitLocationResolver.resolveImpact(player,
                        new Vec3(center.x, center.y + height * 0.66D, center.z), false) == BodyPart.THORAX,
                "chest-height center impact resolves to thorax");
        BodyPart low = HitLocationResolver.resolveImpact(player,
                new Vec3(center.x, center.y + height * 0.10D, center.z), false);
        test.assertTrue(low.isLeg(), "low impact resolves to a leg");
        test.assertTrue(HitLocationResolver.resolveImpact(player,
                        new Vec3(center.x, center.y + 0.1D, center.z), true) == BodyPart.HEAD,
                "explicit headshot flag wins over impact height");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "armor_hit")
    public static void armorCoveragePenetrationDurabilityAndSingleHit(GameTestHelper test) {
        FakePlayer exposed = player(test, "exposed");
        PlayerHealth health = HealthManager.getHealth(exposed);
        float before = health.getHp(BodyPart.LEFT_ARM);
        ArmorProtection.Hit exposedHit = ArmorProtection.resolve(exposed, BodyPart.LEFT_ARM, 10.0F, 0.0F);
        test.assertTrue(exposedHit.finalDamage() == 10.0F && exposedHit.pieces().isEmpty(),
                "uncovered arm takes full bullet damage");
        HealthManager.applyGunHit(exposed, BodyPart.LEFT_ARM, exposedHit.finalDamage(),
                exposed.damageSources().generic());
        test.assertTrue(Math.abs((before - health.getHp(BodyPart.LEFT_ARM)) - 10.0F) < 0.001F,
                "uncovered hit is applied exactly once");

        FakePlayer protectedPlayer = player(test, "protected");
        protectedPlayer.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        ArmorProtection.Hit fresh = ArmorProtection.resolve(protectedPlayer, BodyPart.THORAX, 10.0F, 0.0F);
        test.assertTrue(fresh.finalDamage() < 10.0F && fresh.absorbed() > 0.0F
                        && fresh.durabilityLost() > 0
                        && protectedPlayer.getItemBySlot(EquipmentSlot.CHEST).getDamageValue()
                        == fresh.durabilityLost(),
                "covered thorax absorbs part of the hit and wears the armor");
        PlayerHealth protectedHealth = HealthManager.getHealth(protectedPlayer);
        float protectedBefore = protectedHealth.getHp(BodyPart.THORAX);
        HealthManager.applyGunHit(protectedPlayer, BodyPart.THORAX, fresh.finalDamage(),
                protectedPlayer.damageSources().generic());
        test.assertTrue(Math.abs((protectedBefore - protectedHealth.getHp(BodyPart.THORAX))
                        - fresh.finalDamage()) < 0.001F,
                "protected hit is not double-applied");

        ItemStack damaged = protectedPlayer.getItemBySlot(EquipmentSlot.CHEST);
        damaged.setDamageValue(Math.max(1, damaged.getMaxDamage() - 1));
        ArmorProtection.Hit damagedHit = ArmorProtection.resolve(protectedPlayer, BodyPart.THORAX, 10.0F, 0.0F);
        test.assertTrue(damagedHit.finalDamage() > fresh.finalDamage()
                        && damagedHit.finalDamage() <= 10.0F,
                "damaged armor protects less than fresh armor");
        ArmorProtection.Hit pierced = ArmorProtection.resolve(playerWithChest(test, "pierced"),
                BodyPart.THORAX, 10.0F, 0.8F);
        ArmorProtection.Hit unpierced = ArmorProtection.resolve(playerWithChest(test, "unpierced"),
                BodyPart.THORAX, 10.0F, 0.0F);
        test.assertTrue(pierced.finalDamage() > unpierced.finalDamage(),
                "armor penetration reduces armor protection");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "armor_hit")
    public static void taczBridgeAppliesOneBodyPartHit(GameTestHelper test) {
        FakePlayer player = player(test, "tacz-bridge");
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        PlayerHealth health = HealthManager.getHealth(player);
        float before = health.getHp(BodyPart.THORAX);
        Vec3 impact = new Vec3(player.getX(), player.getY() + player.getBbHeight() * 0.66D, player.getZ());
        ItemEntity bullet = new ItemEntity(player.level(), impact.x, impact.y, impact.z,
                new ItemStack(Items.IRON_INGOT));
        DamageSource source = player.damageSources().generic();
        FakePlayer expectedPlayer = player(test, "expected-mitigation");
        expectedPlayer.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        float expected = ArmorProtection.resolve(expectedPlayer, BodyPart.THORAX,
                10.0F, 0.0F).finalDamage();
        EntityHurtByGunEvent.Pre event = new EntityHurtByGunEvent.Pre(bullet, player, player,
                ResourceLocation.fromNamespaceAndPath("tacz", "m4a1"),
                ResourceLocation.fromNamespaceAndPath("tacz", "m4a1"),
                10.0F, Pair.of(source, source), false, 1.0F, LogicalSide.SERVER);

        TaczHealthBridge.onGunHit(event);
        test.assertTrue(event.isCanceled(), "bridge cancels TaCZ's split damage calls");
        float lost = before - health.getHp(BodyPart.THORAX);
        test.assertTrue(Math.abs(lost - expected) < 0.001F && lost < 10.0F,
                "bridge applies one adjusted hit and preserves armor mitigation");
        test.succeed();
    }

    private static FakePlayer playerWithChest(GameTestHelper test, String name) {
        FakePlayer player = player(test, name);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        return player;
    }

    private static FakePlayer player(GameTestHelper test, String name) {
        return new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), name));
    }
}
