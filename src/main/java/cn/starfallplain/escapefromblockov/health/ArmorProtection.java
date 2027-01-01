package cn.starfallplain.escapefromblockov.health;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** Vanilla armor coverage, condition and penetration calculation for a resolved bullet hit. */
public final class ArmorProtection {
    public record Hit(BodyPart part, float incomingDamage, float finalDamage, float absorbed,
                      int durabilityLost, boolean broke, List<EquipmentSlot> pieces) {}

    private ArmorProtection() {}

    public static Hit resolve(Player player, BodyPart part, float damage, float penetration) {
        float safeDamage = Math.max(0.0F, damage);
        float safePenetration = Math.clamp(penetration, 0.0F, 1.0F);
        List<EquipmentSlot> slots = coverage(part);
        float defense = 0.0F;
        float toughness = 0.0F;
        float condition = 1.0F;
        List<EquipmentSlot> activePieces = new ArrayList<>();
        for (EquipmentSlot slot : slots) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty() || !(stack.getItem() instanceof ArmorItem armor)) continue;
            activePieces.add(slot);
            defense += armor.getDefense();
            toughness += armor.getToughness();
            condition = Math.min(condition, durabilityRatio(stack));
        }
        if (activePieces.isEmpty() || safeDamage <= 0.0F) {
            return new Hit(part, safeDamage, safeDamage, 0.0F, 0, false, List.of());
        }

        float baseReduction = Math.min(0.80F,
                defense / 20.0F * 0.65F + toughness / 20.0F * 0.20F);
        float effectiveReduction = baseReduction * condition * (1.0F - safePenetration);
        float finalDamage = safeDamage * (1.0F - effectiveReduction);
        int durabilityLoss = Math.max(1, (int) Math.ceil(safeDamage * (0.25F + safePenetration * 0.25F)));
        boolean broke = false;
        for (EquipmentSlot slot : activePieces) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty() || !(stack.getItem() instanceof ArmorItem)) continue;
            if (stack.isDamageableItem()) {
                int max = stack.getMaxDamage();
                int next = Math.min(max, stack.getDamageValue() + durabilityLoss);
                if (next >= max) {
                    broke = true;
                    player.setItemSlot(slot, ItemStack.EMPTY);
                } else {
                    stack.setDamageValue(next);
                }
            }
        }
        return new Hit(part, safeDamage, Math.max(0.0F, finalDamage),
                Math.max(0.0F, safeDamage - finalDamage), durabilityLoss, broke, List.copyOf(activePieces));
    }

    private static List<EquipmentSlot> coverage(BodyPart part) {
        return switch (part) {
            case HEAD -> List.of(EquipmentSlot.HEAD);
            case THORAX, STOMACH -> List.of(EquipmentSlot.CHEST);
            case LEFT_ARM, RIGHT_ARM -> List.of();
            case LEFT_LEG, RIGHT_LEG -> List.of(EquipmentSlot.LEGS);
        };
    }

    private static float durabilityRatio(ItemStack stack) {
        if (!stack.isDamageableItem() || stack.getMaxDamage() <= 0) return 1.0F;
        return Math.clamp(1.0F - (float) stack.getDamageValue() / stack.getMaxDamage(), 0.0F, 1.0F);
    }
}
