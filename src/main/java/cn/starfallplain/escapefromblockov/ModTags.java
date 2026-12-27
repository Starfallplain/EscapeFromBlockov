package cn.starfallplain.escapefromblockov;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public class ModTags {
    public static final TagKey<Item> ELECTRONICS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "electronics"));

    public static final TagKey<Item> HARDWARE = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "hardware"));

    public static final TagKey<Item> TOOL = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "tool"));

    public static final TagKey<Item> DAILY = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "daily"));

    public static final TagKey<Item> VALUABLE = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "valuable"));
    public static final TagKey<Item> HARDWARE_COMMON = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "hardware_common"));

    public static final TagKey<Item> HARDWARE_RARE = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "hardware_rare"));

    public static final TagKey<Item> HARDWARE_SUPERRARE = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "hardware_superrare"));
}