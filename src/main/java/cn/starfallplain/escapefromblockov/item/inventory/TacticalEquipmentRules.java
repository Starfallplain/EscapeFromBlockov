package cn.starfallplain.escapefromblockov.item.inventory;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.compat.tacz.WeaponAmmoAdapters;
import cn.starfallplain.escapefromblockov.compat.tacz.WeaponClass;
import cn.starfallplain.escapefromblockov.item.api.TacticalContainerLayout;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.CustomData;

/**
 * Server-side item predicates used by the tactical equipment slots.
 *
 * <p>Items may be classified by a data-pack tag, an explicit
 * {@code escapefromblockov:tactical_equipment} custom-data string, or the registry API below.
 * The vanilla-friendly fallbacks keep the slots usable before dedicated gear items are added.</p>
 */
public final class TacticalEquipmentRules {
    public static final String DATA_EQUIPMENT = "escapefromblockov:tactical_equipment";
    public static final TagKey<Item> CHEST_RIG_TAG = tag("equipment/chest_rig");
    public static final TagKey<Item> BACKPACK_TAG = tag("equipment/backpack");
    public static final TagKey<Item> SPECIAL_TAG = tag("equipment/special");
    public static final TagKey<Item> FACE_MASK_TAG = tag("equipment/face_mask");
    public static final TagKey<Item> HEADSET_TAG = tag("equipment/headset");
    public static final TagKey<Item> PRIMARY_WEAPON_TAG = tag("equipment/primary_weapon");
    public static final TagKey<Item> SECONDARY_WEAPON_TAG = tag("equipment/secondary_weapon");

    private static final Set<Item> CHEST_RIGS = ConcurrentHashMap.newKeySet();
    private static final Set<Item> BACKPACKS = ConcurrentHashMap.newKeySet();
    private static final Set<Item> SPECIALS = ConcurrentHashMap.newKeySet();
    private static final Set<Item> FACE_MASKS = ConcurrentHashMap.newKeySet();
    private static final Set<Item> HEADSETS = ConcurrentHashMap.newKeySet();
    private static final Set<Item> PRIMARY_WEAPONS = ConcurrentHashMap.newKeySet();
    private static final Set<Item> SECONDARY_WEAPONS = ConcurrentHashMap.newKeySet();

    private TacticalEquipmentRules() {}

    public static boolean accepts(TacticalGearSlot slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        return switch (slot) {
            case CHEST_RIG -> acceptsChestRig(stack);
            case BACKPACK -> acceptsBackpack(stack);
            case SPECIAL -> acceptsSpecial(stack);
            case FACE_MASK -> acceptsFaceMask(stack);
            case HEADSET -> acceptsHeadset(stack);
            case PRIMARY_WEAPON -> acceptsPrimaryWeapon(stack);
            case SECONDARY_WEAPON -> acceptsSecondaryWeapon(stack);
        };
    }

    public static boolean acceptsChestRig(ItemStack stack) {
        return markedFor(stack, TacticalGearSlot.CHEST_RIG)
                || stack.is(CHEST_RIG_TAG)
                || CHEST_RIGS.contains(stack.getItem())
                || hasRegisteredLayout(stack, TacticalContainerLayout.Kind.CHEST_RIG);
    }

    public static boolean acceptsBackpack(ItemStack stack) {
        return markedFor(stack, TacticalGearSlot.BACKPACK)
                || stack.is(BACKPACK_TAG)
                || BACKPACKS.contains(stack.getItem())
                || hasRegisteredLayout(stack, TacticalContainerLayout.Kind.BACKPACK);
    }

    public static boolean acceptsSpecial(ItemStack stack) {
        return markedFor(stack, TacticalGearSlot.SPECIAL)
                || stack.is(SPECIAL_TAG)
                || SPECIALS.contains(stack.getItem())
                || hasRegisteredLayout(stack, TacticalContainerLayout.Kind.SPECIAL);
    }

    public static boolean acceptsFaceMask(ItemStack stack) {
        return markedFor(stack, TacticalGearSlot.FACE_MASK)
                || stack.is(FACE_MASK_TAG)
                || FACE_MASKS.contains(stack.getItem())
                || idPathContains(stack, "mask");
    }

    public static boolean acceptsHeadset(ItemStack stack) {
        return markedFor(stack, TacticalGearSlot.HEADSET)
                || stack.is(HEADSET_TAG)
                || HEADSETS.contains(stack.getItem())
                || idPathContains(stack, "headset")
                || idPathContains(stack, "headphones")
                || idPathContains(stack, "earpiece")
                || idPathContains(stack, "earbuds");
    }

    public static boolean acceptsPrimaryWeapon(ItemStack stack) {
        WeaponClass classified = WeaponAmmoAdapters.classify(stack);
        if (classified != WeaponClass.UNKNOWN) return classified == WeaponClass.PRIMARY_WEAPON;
        if (markedFor(stack, TacticalGearSlot.PRIMARY_WEAPON)
                || stack.is(PRIMARY_WEAPON_TAG)
                || PRIMARY_WEAPONS.contains(stack.getItem())) return true;
        return stack.getItem() instanceof SwordItem
                || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof BowItem
                || stack.getItem() instanceof TridentItem
                || stack.getItem() instanceof MaceItem;
    }

    public static boolean acceptsSecondaryWeapon(ItemStack stack) {
        WeaponClass classified = WeaponAmmoAdapters.classify(stack);
        if (classified != WeaponClass.UNKNOWN) return classified == WeaponClass.SECONDARY_WEAPON;
        if (markedFor(stack, TacticalGearSlot.SECONDARY_WEAPON)
                || stack.is(SECONDARY_WEAPON_TAG)
                || SECONDARY_WEAPONS.contains(stack.getItem())) return true;
        if (stack.getItem() instanceof CrossbowItem) return true;
        ResourceLocation id = stack.getItemHolder().unwrapKey().map(key -> key.location()).orElse(null);
        if (id == null) return false;
        String path = id.getPath().toLowerCase(Locale.ROOT);
        return path.contains("pistol")
                || path.contains("handgun")
                || path.contains("revolver")
                || path.contains("sidearm")
                || path.contains("smg");
    }

    public static void registerChestRig(Item item) {
        CHEST_RIGS.add(item);
    }

    public static void registerBackpack(Item item) {
        BACKPACKS.add(item);
    }

    public static void registerSpecial(Item item) {
        SPECIALS.add(item);
    }

    public static void registerFaceMask(Item item) {
        FACE_MASKS.add(item);
    }

    public static void registerHeadset(Item item) {
        HEADSETS.add(item);
    }

    public static void registerPrimaryWeapon(Item item) {
        PRIMARY_WEAPONS.add(item);
    }

    public static void registerSecondaryWeapon(Item item) {
        SECONDARY_WEAPONS.add(item);
    }

    public static void unregisterSecondaryWeapon(Item item) {
        SECONDARY_WEAPONS.remove(item);
    }

    public static void registerContainerGear(Item item, TacticalGearSlot slot,
                                            TacticalContainerLayout.Kind kind,
                                            int columns, int rows) {
        TacticalContainerLayout.register(item, kind, columns, rows);
        switch (slot) {
            case CHEST_RIG -> registerChestRig(item);
            case BACKPACK -> registerBackpack(item);
            case SPECIAL -> registerSpecial(item);
            case FACE_MASK, HEADSET ->
                    throw new IllegalArgumentException("Face masks and headsets never provide container cells");
            case PRIMARY_WEAPON, SECONDARY_WEAPON ->
                    throw new IllegalArgumentException("Container capacity requires a container gear slot");
        }
    }

    private static boolean markedFor(ItemStack stack, TacticalGearSlot slot) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || data.isEmpty()) return false;
        CompoundTag tag = data.copyTag();
        return tag.contains(DATA_EQUIPMENT)
                && slot.id().equals(tag.getString(DATA_EQUIPMENT));
    }

    private static boolean idPathContains(ItemStack stack, String token) {
        ResourceLocation id = stack.getItemHolder().unwrapKey().map(key -> key.location()).orElse(null);
        if (id == null) return false;
        return id.getPath().toLowerCase(Locale.ROOT).contains(token);
    }

    /**
     * A non-default layout proves the item was registered or carries explicit container data.
     * Either is sufficient to opt an item into the matching equipment slot.
     */
    private static boolean hasRegisteredLayout(ItemStack stack, TacticalContainerLayout.Kind kind) {
        return !TacticalContainerLayout.layout(kind, stack).usingDefault();
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, path));
    }
}
