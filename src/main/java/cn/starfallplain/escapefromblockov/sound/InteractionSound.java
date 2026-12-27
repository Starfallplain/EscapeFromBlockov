package cn.starfallplain.escapefromblockov.sound;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;

/**
 * Server-side item interaction sound helper.
 *
 * <p>Reuses vanilla {@link SoundEvent}s with a small random pitch variation so repeated actions
 * sound slightly different without shipping new audio assets.</p>
 */
public final class InteractionSound {
    private InteractionSound() {}

    public static void play(Player player, SoundEvent sound) {
        play(player, sound, 1.0F);
    }

    public static void play(Player player, SoundEvent sound, float basePitch) {
        float pitch = basePitch * (0.9F + player.getRandom().nextFloat() * 0.2F);
        player.playSound(sound, 1.0F, pitch);
    }
}
