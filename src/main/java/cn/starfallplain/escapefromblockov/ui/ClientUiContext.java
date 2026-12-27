package cn.starfallplain.escapefromblockov.ui;

import net.minecraft.client.Minecraft;

/**
 * Shared client-side visibility checks for mod UI.
 *
 * <p>Gameplay UI is only meaningful while the client owns an active world/player session.
 * Menu screens, disconnect transitions and loading screens have no such session and must never
 * receive gameplay HUDs, inventory interception or debug controls.</p>
 */
public final class ClientUiContext {
    private ClientUiContext() {}

    /** True while an active in-game session exists, even when an in-game screen is open. */
    public static boolean isGameplaySession(Minecraft minecraft) {
        return minecraft != null
                && minecraft.player != null
                && minecraft.level != null
                && minecraft.getConnection() != null
                && minecraft.player.connection != null;
    }

    /** True when an unobstructed gameplay viewport is accepting world interaction. */
    public static boolean isUnobstructedGameplay(Minecraft minecraft) {
        return isGameplaySession(minecraft) && minecraft.screen == null;
    }

    /**
     * True when HUD layers may draw. Pause menus and any other open screen deliberately hide
     * gameplay HUD layers so they cannot leak over modal UI.
     */
    public static boolean canRenderGameplayHud(Minecraft minecraft) {
        return isUnobstructedGameplay(minecraft)
                && !minecraft.options.hideGui
                && !minecraft.player.isSpectator();
    }

    /**
     * True outside an active gameplay session: title, world loading, multiplayer and mod
     * configuration menus. No custom gameplay UI belongs in this context.
     */
    public static boolean isMainMenu(Minecraft minecraft) {
        return !isGameplaySession(minecraft);
    }
}
