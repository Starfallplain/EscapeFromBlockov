package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.ModMusic.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = EscapeFromBlockov.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public class EscapeFromBlockovClient {

    private static boolean playingMenuMusic = false;
    private static SoundInstance menuMusicInstance = null;
    private static AbstractWidget lastHoveredWidget = null;
    private static void playUiSound(net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(new SimpleSoundInstance(
                event.getLocation(),
                net.minecraft.sounds.SoundSource.MASTER,
                volume,
                pitch,
                SoundInstance.createUnseededRandom(),
                false,
                0,
                SoundInstance.Attenuation.NONE,
                0.0D, 0.0D, 0.0D,
                true
        ));
    }

    public EscapeFromBlockovClient(ModContainer container) {
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        EscapeFromBlockov.LOGGER.info("HELLO FROM CLIENT SETUP");
        EscapeFromBlockov.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean inMenuPhase = mc.level == null;

        if (inMenuPhase) {
            if (!playingMenuMusic || menuMusicInstance == null
                    || !mc.getSoundManager().isActive(menuMusicInstance)) {
                menuMusicInstance = SimpleSoundInstance.forUI(ModSounds.MENU_MUSIC.get(), 1.0f);
                mc.getSoundManager().play(menuMusicInstance);
                playingMenuMusic = true;
            }
        } else {
            if (playingMenuMusic && menuMusicInstance != null) {
                mc.getSoundManager().stop(menuMusicInstance);
            }
            playingMenuMusic = false;
            menuMusicInstance = null;
        }
    }
    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance original = event.getOriginalSound();
        if (!SoundEvents.UI_BUTTON_CLICK.value().getLocation().equals(original.getLocation())) return;

        float volume = 1.0f;
        try {
            volume = Config.UI_HOVER_VOLUME.get().floatValue();
        } catch (IllegalStateException ignored) {
        }

        event.setSound(null);
        playUiSound(ModSounds.UI_CLICK.get(), volume, 1.0f);
    }

    @SubscribeEvent
    public static void onClientTickHover(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null) {
            lastHoveredWidget = null;
            return;
        }

        AbstractWidget hovered = null;
        for (var child : mc.screen.children()) {
            if (child instanceof AbstractWidget widget && widget.active && widget.isHovered()) {
                hovered = widget;
                break;
            }
        }

        if (hovered != null && hovered != lastHoveredWidget) {
            float volume = 1.5f;
            try {
                volume = Config.UI_CLICK_VOLUME.get().floatValue();
            } catch (IllegalStateException ignored) {
            }
            playUiSound(ModSounds.UI_HOVER.get(), volume, 1.0f);
        }
        lastHoveredWidget = hovered;
    }
}

