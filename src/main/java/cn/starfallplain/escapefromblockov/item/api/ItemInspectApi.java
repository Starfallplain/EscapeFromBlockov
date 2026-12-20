package cn.starfallplain.escapefromblockov.item.api;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Read-only. Providers must also work without a player during creative search indexing. */
public final class ItemInspectApi {
    private ItemInspectApi() {}

    @FunctionalInterface
    public interface Provider {
        List<Component> details(ItemStack stack, @Nullable Player viewer);
    }

    public record Details(Component title, List<Component> lines) {}

    private static final Map<Item, Provider> overrides = new ConcurrentHashMap<>();

    public static void register(Item item, Provider provider) {
        overrides.put(item, provider);
    }

    public static boolean hasProvider(Item item) {
        return overrides.containsKey(item) || item instanceof Provider;
    }

    public static Details inspect(ItemStack stack, @Nullable Player viewer) {
        Provider provider = overrides.get(stack.getItem());
        if (provider == null && stack.getItem() instanceof Provider category) provider = category;
        return new Details(stack.getHoverName(), provider == null ? List.of() : List.copyOf(provider.details(stack, viewer)));
    }
}
