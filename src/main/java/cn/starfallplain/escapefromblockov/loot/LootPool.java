package cn.starfallplain.escapefromblockov.loot;

import cn.starfallplain.escapefromblockov.Config;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A data-driven loot pool selected by container/location tags and rolled with its own rarity
 * weights.
 *
 * <p>The three tiers reuse {@link LootRoller}'s {@code loot/common}, {@code loot/uncommon} and
 * {@code loot/rare} item tags, so a pool is just a different weight distribution over the same
 * item universe. Container and location tags are both optional; a {@code null} tag means "any".
 * This keeps the system compatible with {@link LootRoller} while allowing different rooms to
 * produce meaningfully different loot.</p>
 */
public final class LootPool {
    public enum Tier {
        COMMON,
        UNCOMMON,
        RARE,
        EMPTY
    }

    private final String key;
    private final String containerTag;
    private final String locationTag;
    private final int commonWeight;
    private final int uncommonWeight;
    private final int rareWeight;

    public LootPool(String key, String containerTag, String locationTag,
                    int commonWeight, int uncommonWeight, int rareWeight) {
        this.key = key == null || key.isBlank() ? "generic" : key;
        this.containerTag = normalize(containerTag);
        this.locationTag = normalize(locationTag);
        this.commonWeight = Math.max(0, commonWeight);
        this.uncommonWeight = Math.max(0, uncommonWeight);
        this.rareWeight = Math.max(0, rareWeight);
    }

    /** The default pool mirrors the global {@link Config} loot weights. */
    public static LootPool generic() {
        return new LootPool("generic", null, null,
                Config.LOOT_COMMON_WEIGHT.get(),
                Config.LOOT_UNCOMMON_WEIGHT.get(),
                Config.LOOT_RARE_WEIGHT.get());
    }

    public static LootPool of(String key, String containerTag, String locationTag,
                              int commonWeight, int uncommonWeight, int rareWeight) {
        return new LootPool(key, containerTag, locationTag, commonWeight, uncommonWeight, rareWeight);
    }

    private static String normalize(String tag) {
        return tag == null || tag.isBlank() ? null : tag;
    }

    public String key() {
        return this.key;
    }

    public String containerTag() {
        return this.containerTag;
    }

    public String locationTag() {
        return this.locationTag;
    }

    public int commonWeight() {
        return this.commonWeight;
    }

    public int uncommonWeight() {
        return this.uncommonWeight;
    }

    public int rareWeight() {
        return this.rareWeight;
    }

    /** How specific this pool is: 0 for a generic pool, 1 for one tag, 2 for both tags. */
    public int specificity() {
        return (this.containerTag != null ? 1 : 0) + (this.locationTag != null ? 1 : 0);
    }

    public boolean matches(String containerTag, String locationTag) {
        if (this.containerTag != null && !this.containerTag.equals(containerTag)) {
            return false;
        }
        return this.locationTag == null || this.locationTag.equals(locationTag);
    }

    /** Weighted tier selection, independent of tag contents so it is easy to unit test. */
    public Tier pickTier(RandomSource random) {
        int total = this.commonWeight + this.uncommonWeight + this.rareWeight;
        if (total <= 0) {
            return Tier.EMPTY;
        }
        int roll = random.nextInt(total);
        if (roll < this.commonWeight) {
            return Tier.COMMON;
        }
        if (roll < this.commonWeight + this.uncommonWeight) {
            return Tier.UNCOMMON;
        }
        return Tier.RARE;
    }

    public ItemStack roll(RandomSource random, RegistryAccess registryAccess) {
        return switch (pickTier(random)) {
            case COMMON -> fromTag(random, registryAccess, LootRoller.COMMON);
            case UNCOMMON -> fromTag(random, registryAccess, LootRoller.UNCOMMON);
            case RARE -> fromTag(random, registryAccess, LootRoller.RARE);
            case EMPTY -> ItemStack.EMPTY;
        };
    }

    private static ItemStack fromTag(RandomSource random, RegistryAccess registryAccess, TagKey<Item> tag) {
        Registry<Item> registry = registryAccess.registryOrThrow(Registries.ITEM);
        List<ItemStack> options = registry.getTag(tag)
                .map(holders -> holders.stream().map(ItemStack::new).toList())
                .orElse(List.of());
        return LootRoller.pick(random, options);
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putString("key", this.key);
        if (this.containerTag != null) {
            tag.putString("containerTag", this.containerTag);
        }
        if (this.locationTag != null) {
            tag.putString("locationTag", this.locationTag);
        }
        tag.putInt("commonWeight", this.commonWeight);
        tag.putInt("uncommonWeight", this.uncommonWeight);
        tag.putInt("rareWeight", this.rareWeight);
        return tag;
    }

    public static LootPool fromNbt(CompoundTag tag) {
        String key = tag.getString("key");
        String container = tag.contains("containerTag") ? tag.getString("containerTag") : null;
        String location = tag.contains("locationTag") ? tag.getString("locationTag") : null;
        return new LootPool(key, container, location,
                tag.getInt("commonWeight"),
                tag.getInt("uncommonWeight"),
                tag.getInt("rareWeight"));
    }
}
