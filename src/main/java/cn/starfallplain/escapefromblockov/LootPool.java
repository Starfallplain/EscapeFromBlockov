package cn.starfallplain.escapefromblockov;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;

public class LootPool {

    public static void fillHardware(ItemStackHandler inventory, RandomSource random, Level level) {
        Registry<Item> registry = level.registryAccess().registryOrThrow(Registries.ITEM);

        TagKey<Item> tierTag = rollTier(random);
        List<Item> pool = getItems(registry, tierTag);

        if (pool.isEmpty()) {
            pool = getItems(registry, ModTags.HARDWARE_COMMON);
        }
        if (pool.isEmpty()) {
            pool = getItems(registry, ModTags.HARDWARE);
        }
        if (pool.isEmpty()) return;

        int count = 1 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            Item item = pool.get(random.nextInt(pool.size()));
            inventory.setStackInSlot(i, new ItemStack(item));
        }
    }

    private static TagKey<Item> rollTier(RandomSource random) {
        int common = Config.LOOT_COMMON_WEIGHT.get();
        int uncommon = Config.LOOT_UNCOMMON_WEIGHT.get();
        int rare = Config.LOOT_RARE_WEIGHT.get();

        int total = common + uncommon + rare;
        if (total <= 0) return ModTags.HARDWARE_COMMON;

        int roll = random.nextInt(total);
        if (roll < common) return ModTags.HARDWARE_COMMON;
        if (roll < common + uncommon) return ModTags.HARDWARE_RARE;
        return ModTags.HARDWARE_SUPERRARE;
    }

    private static List<Item> getItems(Registry<Item> registry, TagKey<Item> tag) {
        return registry.getTag(tag)
                .map(holderSet -> holderSet.stream().map(Holder::value).toList())
                .orElse(List.of());
    }
}
