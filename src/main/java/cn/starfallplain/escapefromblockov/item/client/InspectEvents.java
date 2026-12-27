package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.item.api.ItemInspectApi;
import cn.starfallplain.escapefromblockov.ui.PixelUi;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class InspectEvents {
    private InspectEvents() {}

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (stack.isEmpty() || stack.has(DataComponents.HIDE_TOOLTIP) || stack.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP)
                || event.getToolTip().isEmpty()) return;
        var info = ItemInspectApi.inspect(stack, event.getEntity());
        if (!info.lines().isEmpty()) event.getToolTip().addAll(1, info.lines());
    }

    @SubscribeEvent
    public static void wrap(RenderTooltipEvent.GatherComponents event) {
        var stack = event.getItemStack();
        if (stack.isEmpty() || !ItemInspectApi.hasProvider(stack.getItem())) return;
        int width = Math.min(240, Math.max(1, event.getScreenWidth() - 24));
        if (event.getMaxWidth() < 0 || event.getMaxWidth() > width) event.setMaxWidth(width);
    }

    @SubscribeEvent
    public static void colors(RenderTooltipEvent.Color event) {
        var stack = event.getItemStack();
        if (stack.isEmpty() || !ItemInspectApi.hasProvider(stack.getItem())) return;
        event.setBackgroundStart(PixelUi.PANEL_DEEP);
        event.setBackgroundEnd(PixelUi.PANEL_DEEP);
        event.setBorderStart(PixelUi.ACCENT_DARK);
        event.setBorderEnd(PixelUi.BORDER);
    }

    @EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        public static void init(FMLClientSetupEvent event) {
            event.enqueueWork(Setup::registerLoot);
        }

        private static void registerLoot() {
            var stream = Setup.class.getResourceAsStream("/Items.csv");
            if (stream == null) return;
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                reader.readLine();
                for (String row; (row = reader.readLine()) != null;) {
                    if (row.isBlank()) continue;

                    String[] data = row.strip().split(",");
                    if (data.length < 2) {
                        data = row.strip().split("\\t+");
                    }

                    for (int i = 0; i < data.length; i++) {
                        data[i] = data[i].trim();
                    }

                    if (data.length < 5) continue;

                    final String idStr = data[0];
                    final String typeStr = data[2];
                    final String priceStr = data[3];
                    final String levelStr = data[4];

                    ResourceLocation id = ResourceLocation.tryBuild(EscapeFromBlockov.MODID, idStr);
                    if (id == null) continue;

                    BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> ItemInspectApi.register(item, (stack, viewer) ->
                            List.of(
                                    Component.translatable("inspect.escapefromblockov.category",
                                            Component.translatable("inspect.escapefromblockov." + typeStr),
                                            Component.translatable("inspect.escapefromblockov." + levelStr)).withStyle(ChatFormatting.GRAY),
                                    Component.translatable("inspect.escapefromblockov.price", priceStr).withStyle(ChatFormatting.GOLD)
                            )));
                }
            } catch (IOException ex) {
                EscapeFromBlockov.LOGGER.warn("Unable to load loot details", ex);
            }
        }
    }
}
