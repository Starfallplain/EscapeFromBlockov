package cn.starfallplain.escapefromblockov.ModMusic;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, EscapeFromBlockov.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> MENU_MUSIC =
            SOUNDS.register("menu_music", () ->
                    SoundEvent.createVariableRangeEvent(
                            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "menu_music")));

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
