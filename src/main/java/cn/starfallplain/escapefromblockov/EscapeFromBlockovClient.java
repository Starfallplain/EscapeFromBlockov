package cn.starfallplain.escapefromblockov;

import cn.starfallplain.escapefromblockov.ModMusic.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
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
}

