package cn.starfallplain.escapefromblockov.loot;

import cn.starfallplain.escapefromblockov.Config;
import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Weighted random loot selection backed by item tags.
 *
 * <p>Items are grouped into three tiers through the
 * {@code data/escapefromblockov/tags/item/loot/*} tags. Adding an item to a tag makes it eligible
 * to spawn without touching Java code. Empty tags are handled gracefully so loot never throws.</p>
 */
public final class LootRoller {
    public static final TagKey<Item> COMMON =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "loot/common"));
    public static final TagKey<Item> UNCOMMON =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "loot/uncommon"));
    public static final TagKey<Item> RARE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "loot/rare"));

    private LootRoller() {}

    /** Uniformly picks one option, or {@link ItemStack#EMPTY} for an empty list. */
    public static ItemStack pick(RandomSource random, List<ItemStack> options) {
        if (options == null || options.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return options.get(random.nextInt(options.size())).copy();
    }

    /** Rolls a random item from the weighted common/uncommon/rare tiers. */
    public static ItemStack roll(RandomSource random, RegistryAccess registryAccess) {
        int common = Config.LOOT_COMMON_WEIGHT.get();
        int uncommon = Config.LOOT_UNCOMMON_WEIGHT.get();
        int rare = Config.LOOT_RARE_WEIGHT.get();
        int total = common + uncommon + rare;
        if (total <= 0) {
            return ItemStack.EMPTY;
        }
        int roll = random.nextInt(total);
        if (roll < common) {
            return randomFromTag(random, registryAccess, COMMON);
        }
        if (roll < common + uncommon) {
            return randomFromTag(random, registryAccess, UNCOMMON);
        }
        return randomFromTag(random, registryAccess, RARE);
    }

    private static ItemStack randomFromTag(RandomSource random, RegistryAccess registryAccess, TagKey<Item> tag) {
        Registry<Item> registry = registryAccess.registryOrThrow(Registries.ITEM);
        List<ItemStack> options = registry.getTag(tag)
                .map(holders -> holders.stream().map(ItemStack::new).toList())
                .orElse(List.of());
        return pick(random, options);
    }
}
