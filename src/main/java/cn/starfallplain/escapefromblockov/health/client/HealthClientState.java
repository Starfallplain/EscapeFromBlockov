package cn.starfallplain.escapefromblockov.health.client;

/**
 * 客户端 HUD 的会话内状态。
 */
public final class HealthClientState {
    private static boolean hudVisible = true;

    private HealthClientState() {}

    public static boolean isHudVisible() {
        return hudVisible;
    }

    public static void toggleHud() {
        hudVisible = !hudVisible;
    }
}
