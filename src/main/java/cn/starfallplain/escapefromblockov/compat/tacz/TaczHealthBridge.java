package cn.starfallplain.escapefromblockov.compat.tacz;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.ArmorProtection;
import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.HealthManager;
import cn.starfallplain.escapefromblockov.health.HitLocationResolver;
import com.tacz.guns.api.GunProperties;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.GunDamageSourcePart;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Converts a TaCZ bullet event into one authoritative seven-part hit. Cancelling the pre-event
 * prevents TaCZ's separate normal/AP damage calls from double-applying the same bullet.
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class TaczHealthBridge {
    private TaczHealthBridge() {}

    @SubscribeEvent
    public static void onGunHit(EntityHurtByGunEvent.Pre event) {
        if (event.getLogicalSide().isClient()
                || !(event.getHurtEntity() instanceof ServerPlayer player)) return;
        event.setCanceled(true);
        float damage = event.getBaseAmount();
        if (event.isHeadShot()) damage *= Math.max(0.0F, event.getHeadshotMultiplier());
        if (damage <= 0.0F || player.isDeadOrDying()) return;

        BodyPart part = HitLocationResolver.resolveImpact(player, event.getBullet().position(),
                event.isHeadShot());
        float armorIgnore = armorIgnore(event.getAttacker());
        ArmorProtection.Hit hit = ArmorProtection.resolve(player, part, damage, armorIgnore);
        DamageSource source = event.getDamageSource(GunDamageSourcePart.NON_ARMOR_PIERCING);
        if (source == null) source = player.damageSources().generic();
        HealthManager.applyGunHit(player, part, hit.finalDamage(), source);
    }

    private static float armorIgnore(LivingEntity attacker) {
        if (attacker == null || !TaczCompat.available()) return 0.0F;
        try {
            var cache = IGunOperator.fromLivingEntity(attacker).getCacheProperty();
            if (cache == null) return 0.0F;
            Float value = cache.getCache(GunProperties.ARMOR_IGNORE);
            return value == null ? 0.0F : Math.clamp(value, 0.0F, 1.0F);
        } catch (RuntimeException ignored) {
            return 0.0F;
        }
    }
}
